package com.sosauce.lounge

import com.sosauce.lounge.features.transfers.Downloader
import com.sosauce.lounge.features.transfers.availableFile
import com.sosauce.lounge.features.transfers.safeFileName
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.EOFException
import java.io.File
import java.io.RandomAccessFile

class DownloaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val content = ByteArray(200_000) { (it % 251).toByte() }

    private suspend fun download(server: FakeServer, target: File) =
        RandomAccessFile(target, "rw").channel.use { channel ->
            Downloader(server.api).download("1", content.size.toLong(), channel) {}
        }

    @Test
    fun `resumes with a range request`() = runTest {
        val target = folder.newFile().apply { writeBytes(content.copyOf(70_000)) }
        val server = FakeServer { request ->
            assertEquals("bytes=70000-", request.headers[HttpHeaders.Range])
            respond(content.copyOfRange(70_000, content.size), HttpStatusCode.PartialContent)
        }
        download(server, target)
        assertArrayEquals(content, target.readBytes())
    }

    @Test
    fun `starts over when the server ignores the range`() = runTest {
        val target = folder.newFile().apply { writeBytes(ByteArray(70_000)) }
        download(FakeServer { respond(content) }, target)
        assertArrayEquals(content, target.readBytes())
    }

    @Test
    fun `reports a truncated response as retryable`() {
        val target = folder.newFile()
        assertThrows(EOFException::class.java) {
            runTest { download(FakeServer { respond(content.copyOf(100)) }, target) }
        }
    }

    @Test
    fun `keeps server names inside the downloads folder`() {
        assertEquals("_.._etc_passwd", safeFileName("/../etc/passwd"))
        assertEquals("file", safeFileName(".."))
        folder.newFile("solo.mp3")
        assertEquals("solo (1).mp3", availableFile(folder.root, "solo.mp3").name)
    }
}
