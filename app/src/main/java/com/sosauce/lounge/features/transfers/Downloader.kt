package com.sosauce.lounge.features.transfers

import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.LoungeApi
import io.ktor.utils.io.readAvailable
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

private const val BUFFER_BYTES = 64 * 1024

class Downloader(private val api: LoungeApi) {

    suspend fun download(
        itemId: String,
        size: Long,
        destination: FileChannel,
        onProgress: suspend (Long) -> Unit
    ) {
        var offset = saving { destination.size() }
        if (offset > size) {
            saving { destination.truncate(0) }
            offset = 0
        }
        if (offset == size) return

        api.content(itemId, offset) { isPartial, body ->
            if (!isPartial) {
                saving { destination.truncate(0) }
                offset = 0
            }
            saving { destination.position(offset) }
            val buffer = ByteBuffer.allocate(BUFFER_BYTES)
            while (true) {
                buffer.clear()
                val count = body.readAvailable(buffer)
                if (count == -1) break
                buffer.flip()
                saving { while (buffer.hasRemaining()) destination.write(buffer) }
                offset += count
                onProgress(offset)
            }
        }
        if (offset < size) throw EOFException()
        if (offset > size) throw TransferFailure(R.string.transfer_file_changed)
    }

    private inline fun <T> saving(block: () -> T): T = failingWith(R.string.transfer_cannot_save, block)
}
