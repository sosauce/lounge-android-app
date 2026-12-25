package com.sosauce.lounge.core.mac

import com.hierynomus.msfscc.fileinformation.FileStandardInformation
import com.hierynomus.smbj.share.File
import java.io.Closeable
import java.io.InputStream

class MacFile(private val file: File) : Closeable {

    val size: Long
        get() = translatingMacErrors {
            file.getFileInformation(FileStandardInformation::class.java).endOfFile
        }

    fun read(buffer: ByteArray, position: Long, offset: Int = 0, length: Int = buffer.size): Int =
        translatingMacErrors { file.read(buffer, position, offset, length) }

    fun write(bytes: ByteArray, position: Long) {
        translatingMacErrors { file.write(bytes, position) }
    }

    fun inputStream(startPosition: Long): InputStream = object : InputStream() {
        private var position = startPosition

        override fun read(): Int {
            val single = ByteArray(1)
            return if (read(single, 0, 1) == -1) -1 else single[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            this@MacFile.read(buffer, position, offset, length).also { if (it > 0) position += it }
    }

    override fun close() = translatingMacErrors { file.close() }
}
