package com.sosauce.lounge

import com.sosauce.lounge.core.network.ApiException
import com.sosauce.lounge.core.network.UploadSession
import com.sosauce.lounge.features.transfers.TransferFailure
import com.sosauce.lounge.features.transfers.Uploader
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream

class UploaderTest {
    private val content = ByteArray(25) { it.toByte() }
    private val received = ByteArrayOutputStream()
    private val patchOffsets = mutableListOf<Long>()
    private var rejectedPatches = 0

    private val server = FakeServer { request ->
        if (request.method == HttpMethod.Get) return@FakeServer json("""{"offset":${received.size()}}""")
        val offset = request.headers["Upload-Offset"]!!.toLong()
        patchOffsets += offset
        if (offset != received.size().toLong()) {
            rejectedPatches++
            json("""{"error":{"code":"conflict","message":"Wrong offset"}}""", HttpStatusCode.Conflict)
        } else {
            received.write(request.body.toByteArray())
            json("""{"offset":${received.size()},"item":null}""")
        }
    }

    private suspend fun upload(startOffset: Long, size: Long = 25, source: ByteArray = content) =
        Uploader(server.api).upload(UploadSession("u", 10), startOffset, size, { source.inputStream() }) {}

    @Test
    fun `sends every chunk in order`() = runTest {
        upload(startOffset = 0)
        assertEquals(listOf(0L, 10L, 20L), patchOffsets)
        assertArrayEquals(content, received.toByteArray())
    }

    @Test
    fun `resumes from the server offset`() = runTest {
        received.write(content, 0, 13)
        upload(startOffset = 13)
        assertEquals(listOf(13L, 23L), patchOffsets)
        assertArrayEquals(content, received.toByteArray())
    }

    @Test
    fun `recovers from a conflict in both directions`() = runTest {
        received.write(content, 0, 5)
        upload(startOffset = 10)
        assertEquals(1, rejectedPatches)
        assertArrayEquals(content, received.toByteArray())
    }

    @Test
    fun `sends nothing when the server already has everything`() = runTest {
        received.write(content)
        upload(startOffset = 25)
        assertEquals(emptyList<Long>(), patchOffsets)
    }

    @Test
    fun `sends one empty chunk for an empty file`() = runTest {
        upload(startOffset = 0, size = 0, source = ByteArray(0))
        assertEquals(listOf(0L), patchOffsets)
    }

    @Test
    fun `fails when the file shrank or grew`() {
        assertThrows(TransferFailure::class.java) { runTest { upload(0, source = content.copyOf(20)) } }
        received.reset()
        assertThrows(TransferFailure::class.java) { runTest { upload(0, source = content.copyOf(30)) } }
    }

    @Test
    fun `gives up when the server rejects its own offset`() {
        val stubborn = FakeServer { request ->
            if (request.method == HttpMethod.Get) json("""{"offset":0}""") else json("{}", HttpStatusCode.Conflict)
        }
        assertThrows(ApiException::class.java) {
            runTest {
                Uploader(stubborn.api).upload(UploadSession("u", 10), 0, 25, { content.inputStream() }) {}
            }
        }
    }
}
