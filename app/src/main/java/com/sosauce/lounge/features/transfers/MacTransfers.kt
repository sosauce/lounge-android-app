package com.sosauce.lounge.features.transfers

import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.macFileName
import com.sosauce.lounge.core.mac.macPath
import kotlinx.coroutines.runInterruptible
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

private const val CHUNK_BYTES = 1024 * 1024

class MacTransfers(private val mac: MacClient) {

    suspend fun download(
        path: String,
        size: Long,
        destination: FileChannel,
        onProgress: suspend (Long) -> Unit
    ) {
        var offset = saving { destination.size() }
        if (offset > size) {
            saving { destination.truncate(0) }
            offset = 0
        }
        saving { destination.position(offset) }
        mac.open(path).use { file ->
            val buffer = ByteArray(CHUNK_BYTES)
            while (true) {
                val count = runInterruptible { file.read(buffer, offset) }
                if (count <= 0) break
                val bytes = ByteBuffer.wrap(buffer, 0, count)
                saving { while (bytes.hasRemaining()) destination.write(bytes) }
                offset += count
                onProgress(offset)
            }
        }
        if (offset != size) throw TransferFailure(R.string.transfer_file_changed)
    }

    suspend fun upload(
        transfer: Transfer,
        folder: String,
        openSource: () -> InputStream,
        onProgress: suspend (Long) -> Unit
    ) {
        val partPath = partPath(transfer.id, folder)
        mac.open(partPath, isForWriting = true).use { file ->
            var offset = runInterruptible { file.size }
            SourceReader(transfer.size, openSource).use { source ->
                while (offset < transfer.size) {
                    val chunk = source.read(offset, minOf(CHUNK_BYTES.toLong(), transfer.size - offset).toInt())
                    runInterruptible { file.write(chunk, offset) }
                    offset += chunk.size
                    onProgress(offset)
                }
            }
        }
        mac.publish(partPath, macFileName(safeFileName(transfer.name)))
    }

    suspend fun discardUpload(id: String, folder: String) = mac.delete(partPath(id, folder))

    private fun partPath(id: String, folder: String): String = macPath(folder, ".lounge-$id.part")

    private inline fun <T> saving(block: () -> T): T = failingWith(R.string.transfer_cannot_save, block)
}
