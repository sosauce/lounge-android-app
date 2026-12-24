package com.sosauce.lounge.features.transfers

import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.ApiException
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.UploadSession
import java.io.Closeable
import java.io.EOFException
import java.io.InputStream

class Uploader(private val api: LoungeApi) {

    suspend fun upload(
        session: UploadSession,
        startOffset: Long,
        size: Long,
        openSource: () -> InputStream,
        onProgress: suspend (Long) -> Unit
    ) {
        if (size > 0 && startOffset == size) return
        SourceReader(size, openSource).use { reader ->
            var offset = startOffset
            do {
                val chunk = reader.read(offset, minOf(session.chunkSize.toLong(), size - offset).toInt())
                offset = send(session.uploadId, offset, chunk, size, onProgress)
                onProgress(offset)
            } while (offset < size)
        }
    }

    private suspend fun send(
        uploadId: String,
        offset: Long,
        chunk: ByteArray,
        size: Long,
        onProgress: suspend (Long) -> Unit
    ): Long = try {
        api.uploadChunk(uploadId, offset, chunk) { onProgress(offset + it) }
    } catch (exception: ApiException) {
        if (exception.status != ApiException.CONFLICT) throw exception
        val serverOffset = api.uploadOffset(uploadId)
        if (serverOffset == offset && offset < size) throw exception
        serverOffset
    }
}

private class SourceReader(
    private val size: Long,
    private val openSource: () -> InputStream
) : Closeable {
    private var input = open()
    private var position = 0L

    fun read(offset: Long, length: Int): ByteArray = failingWith(R.string.transfer_file_unreadable) {
        if (offset < position) {
            input.close()
            input = open()
            position = 0
        }
        skipTo(offset)
        val bytes = ByteArray(length)
        var filled = 0
        while (filled < length) {
            val count = input.read(bytes, filled, length - filled)
            if (count == -1) throw TransferFailure(R.string.transfer_file_changed)
            filled += count
        }
        position = offset + length
        if (position == size && input.read() != -1) throw TransferFailure(R.string.transfer_file_changed)
        bytes
    }

    override fun close() = input.close()

    private fun open() = failingWith(R.string.transfer_file_unreadable, openSource)

    private fun skipTo(offset: Long) {
        while (position < offset) {
            val skipped = input.skip(offset - position)
            if (skipped > 0) {
                position += skipped
            } else {
                if (input.read() == -1) throw EOFException()
                position++
            }
        }
    }
}
