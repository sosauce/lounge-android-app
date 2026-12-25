package com.sosauce.lounge.features.preview

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacException
import com.sosauce.lounge.core.mac.MacUnreachableException
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.session.Session
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.utils.ItemKind
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.kind
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.MacTransfers
import com.sosauce.lounge.features.transfers.TransferManager
import com.sosauce.lounge.features.transfers.safeFileName
import io.ktor.utils.io.jvm.javaio.copyTo
import java.io.FileOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface PreviewState {
    data object Loading : PreviewState
    data class Image(val source: Any) : PreviewState
    data class Media(val player: Player, val isVideo: Boolean) : PreviewState
    data class Pdf(val document: PdfDocument) : PreviewState
    data class Unavailable(val reason: UiText) : PreviewState
}

class PreviewViewModel(
    screen: Screen.Preview,
    private val context: Context,
    private val api: LoungeApi,
    private val mac: MacClient,
    private val macTransfers: MacTransfers,
    private val sessionStore: SessionStore,
    private val transfers: TransferManager,
    private val appScope: CoroutineScope
) : ViewModel() {
    val item = screen.item
    val isOnMac = screen.isOnMac

    private val noPreview = UiText.Resource(
        if (isOnMac) R.string.mac_preview_failed_description else R.string.preview_failed_description
    )

    private val _state = MutableStateFlow<PreviewState>(PreviewState.Loading)
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val _filesToOpen = Channel<Uri>(Channel.BUFFERED)
    val filesToOpen = _filesToOpen.receiveAsFlow()

    init {
        viewModelScope.launch {
            suspendRunCatching { load() }.onFailure { showFailure(it.toUiText()) }
        }
    }

    fun download() {
        viewModelScope.launch {
            suspendRunCatching { transfers.download(listOf(item), isOnMac) }
                .onSuccess { _messages.send(UiText.Plural(R.plurals.downloading, 1)) }
                .onFailure { _messages.send(it.toUiText()) }
        }
    }

    fun openInAnotherApp() {
        _state.value = PreviewState.Loading
        viewModelScope.launch {
            suspendRunCatching { FileProvider.getUriForFile(context, "${context.packageName}.files", macFile()) }
                .onSuccess {
                    _filesToOpen.send(it)
                    showFailure(noPreview)
                }
                .onFailure { showFailure(it.toUiText()) }
        }
    }

    fun showImageFailure() = showFailure(noPreview)

    override fun onCleared() {
        when (val current = _state.value) {
            is PreviewState.Media -> current.player.release()
            is PreviewState.Pdf -> appScope.launch { current.document.close() }
            else -> Unit
        }
    }

    private fun showFailure(reason: UiText) {
        (_state.value as? PreviewState.Media)?.player?.release()
        _state.value = PreviewState.Unavailable(reason)
    }

    private suspend fun load() {
        _state.value = when (item.kind) {
            ItemKind.Image -> PreviewState.Image(if (isOnMac) macFile() else session().contentUrl(item.id))
            ItemKind.Video -> PreviewState.Media(createPlayer(), isVideo = true)
            ItemKind.Audio -> PreviewState.Media(createPlayer(), isVideo = false)
            ItemKind.Pdf -> PreviewState.Pdf(openPdf())
            else -> PreviewState.Unavailable(noPreview)
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun createPlayer(): Player {
        val session = session()
        val dataSource = if (isOnMac) {
            DataSource.Factory { MacDataSource(mac) }
        } else {
            DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(mapOf("Authorization" to "Bearer ${session.token}"))
        }
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        viewModelScope.launch {
                            showFailure(error.macFailure()?.toUiText() ?: noPreview)
                        }
                    }
                })
                setMediaItem(
                    if (isOnMac) MediaItem.fromUri(macUri(item.id)) else MediaItem.fromUri(session.contentUrl(item.id))
                )
                prepare()
                play()
            }
    }

    private suspend fun session(): Session = checkNotNull(sessionStore.session.first())

    private fun PlaybackException.macFailure(): Throwable? =
        generateSequence<Throwable>(this) { it.cause }.find { it is MacException || it is MacUnreachableException }

    private suspend fun macFile(): File = withContext(Dispatchers.IO) {
        val root = context.macCacheFolder()
        val folder = File(root, "${item.id.hashCode()}-${item.updatedAt.toEpochMilliseconds()}")
        val file = File(folder, safeFileName(item.name))
        if (!file.exists()) {
            root.deleteRecursively()
            folder.mkdirs()
            val partialFile = File(folder, ".part")
            FileOutputStream(partialFile).channel.use { macTransfers.download(item.id, item.size, it) {} }
            partialFile.renameTo(file)
        }
        file
    }

    private suspend fun openPdf(): PdfDocument = withContext(Dispatchers.IO) {
        if (isOnMac) return@withContext PdfDocument(macFile())
        val folder = context.pdfCacheFolder()
        val fileName = "${item.id.hashCode()}-${item.updatedAt.toEpochMilliseconds()}.pdf"
        val file = File(folder, fileName)
        if (!file.exists()) {
            folder.deleteRecursively()
            folder.mkdirs()
            val partialFile = File(folder, "$fileName.part")
            api.content(item.id) { _, body -> partialFile.outputStream().use { body.copyTo(it) } }
            partialFile.renameTo(file)
        }
        PdfDocument(file)
    }
}
