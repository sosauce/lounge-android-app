package com.sosauce.lounge.features.preview

import android.content.Context
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.utils.ItemKind
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.kind
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.TransferManager
import io.ktor.utils.io.jvm.javaio.copyTo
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
    data object Image : PreviewState
    data class Media(val player: Player, val isVideo: Boolean) : PreviewState
    data class Pdf(val document: PdfDocument) : PreviewState
    data class Unavailable(val reason: UiText) : PreviewState
}

class PreviewViewModel(
    screen: Screen.Preview,
    private val context: Context,
    private val api: LoungeApi,
    private val sessionStore: SessionStore,
    private val transfers: TransferManager,
    private val appScope: CoroutineScope
) : ViewModel() {
    val item = screen.item

    private val _state = MutableStateFlow<PreviewState>(PreviewState.Loading)
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            suspendRunCatching { load() }.onFailure { showFailure(it.toUiText()) }
        }
    }

    fun download() {
        viewModelScope.launch {
            suspendRunCatching { transfers.download(listOf(item)) }
                .onSuccess { _messages.send(UiText.Plural(R.plurals.downloading, 1)) }
                .onFailure { _messages.send(it.toUiText()) }
        }
    }

    fun showImageFailure() = showFailure(UiText.Resource(R.string.preview_failed_description))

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
            ItemKind.Image -> PreviewState.Image
            ItemKind.Video -> PreviewState.Media(createPlayer(), isVideo = true)
            ItemKind.Audio -> PreviewState.Media(createPlayer(), isVideo = false)
            ItemKind.Pdf -> PreviewState.Pdf(openPdf())
            else -> PreviewState.Unavailable(UiText.Resource(R.string.preview_failed_description))
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun createPlayer(): Player {
        val session = checkNotNull(sessionStore.session.first())
        val dataSource = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("Authorization" to "Bearer ${session.token}"))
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
                            showFailure(UiText.Resource(R.string.preview_failed_description))
                        }
                    }
                })
                setMediaItem(MediaItem.fromUri(session.contentUrl(item.id)))
                prepare()
                play()
            }
    }

    private suspend fun openPdf(): PdfDocument = withContext(Dispatchers.IO) {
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
