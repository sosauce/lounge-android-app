package com.sosauce.lounge.features.preview

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacException
import com.sosauce.lounge.core.mac.MacFile
import kotlinx.coroutines.runBlocking
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException

private const val READ_AHEAD_BYTES = 512 * 1024

fun macUri(path: String): Uri = Uri.Builder().scheme("smb").appendPath(path).build()

@OptIn(UnstableApi::class)
class MacDataSource(private val mac: MacClient) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var file: MacFile? = null
    private var input: InputStream? = null
    private var remainingBytes = 0L
    private var isStarted = false

    override fun open(dataSpec: DataSpec): Long = translatingToIo {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        val path = checkNotNull(dataSpec.uri.lastPathSegment)
        val opened = runBlocking { mac.open(path) }
        file = opened
        val available = opened.size - dataSpec.position
        if (available < 0) {
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        }
        remainingBytes = if (dataSpec.length == C.LENGTH_UNSET.toLong()) available else minOf(dataSpec.length, available)
        input = BufferedInputStream(opened.inputStream(dataSpec.position), READ_AHEAD_BYTES)
        isStarted = true
        transferStarted(dataSpec)
        remainingBytes
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = translatingToIo {
        if (length == 0) return 0
        if (remainingBytes == 0L) return C.RESULT_END_OF_INPUT
        val count = checkNotNull(input).read(buffer, offset, minOf(length.toLong(), remainingBytes).toInt())
        if (count == -1) return C.RESULT_END_OF_INPUT
        remainingBytes -= count
        bytesTransferred(count)
        count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val opened = file
        uri = null
        input = null
        file = null
        try {
            translatingToIo { opened?.close() }
        } finally {
            if (isStarted) transferEnded()
            isStarted = false
        }
    }

    private inline fun <T> translatingToIo(block: () -> T): T = try {
        block()
    } catch (exception: MacException) {
        throw IOException(exception)
    } catch (_: InterruptedException) {
        throw InterruptedIOException()
    }
}
