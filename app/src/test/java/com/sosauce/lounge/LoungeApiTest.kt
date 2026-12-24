package com.sosauce.lounge

import com.sosauce.lounge.core.network.ApiException
import com.sosauce.lounge.core.network.ItemType
import com.sosauce.lounge.core.network.SortField
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

private const val ITEM = """{"id":"1","parentId":null,"name":"Kind of Blue","type":"folder","size":0,"mimeType":null,
    "createdAt":"2026-01-01T10:00:00Z","updatedAt":"2026-01-02T10:00:00.123Z","trashedAt":null}"""

class LoungeApiTest {

    @Test
    fun `lists the root without parentId and sends the token`() = runTest {
        val server = FakeServer { request ->
            assertEquals("$SERVER/api/v1/items?sort=updatedAt&order=desc", request.url.toString())
            assertEquals("Bearer token", request.headers[HttpHeaders.Authorization])
            json("""{"items":[$ITEM]}""")
        }
        val item = server.api.items(null, SortField.UpdatedAt, descending = true).single()
        assertEquals(ItemType.Folder, item.type)
    }

    @Test
    fun `moving to root sends an explicit null and renaming omits parentId`() = runTest {
        val bodies = mutableListOf<String>()
        val server = FakeServer { request ->
            bodies += request.body.toByteArray().decodeToString()
            json(ITEM)
        }
        server.api.move("1", null)
        server.api.rename("1", "Blue Train")
        assertEquals(listOf("""{"parentId":null}""", """{"name":"Blue Train"}"""), bodies)
    }

    @Test
    fun `surfaces server errors and expires rejected tokens`() = runTest {
        val server = FakeServer {
            json("""{"error":{"code":"unauthorized","message":"Token expired"}}""", HttpStatusCode.Unauthorized)
        }
        try {
            server.api.storage()
            fail()
        } catch (exception: ApiException) {
            assertEquals(401, exception.status)
            assertEquals("Token expired", exception.serverMessage)
        }
        assertEquals(listOf("token"), server.expiredTokens)
    }

    @Test
    fun `never sends the token to another server`() = runTest {
        val server = FakeServer { request ->
            assertNull(request.headers[HttpHeaders.Authorization])
            respond("")
        }
        server.client.get("https://elsewhere.example/api/v1/items")
        server.client.get("https://box.ts.net:8443/api/v1/items")
    }
}
