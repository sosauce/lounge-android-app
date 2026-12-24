package com.sosauce.lounge.core.network

import com.sosauce.lounge.core.session.API_PATH
import com.sosauce.lounge.core.session.Session
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class LoungeApi(
    private val client: HttpClient,
    private val session: Flow<Session?>
) {
    private val _changes = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val changes = _changes.asSharedFlow()

    suspend fun login(baseUrl: String, password: String): String =
        client.post("$baseUrl$API_PATH/auth/login") { jsonBody(LoginRequest(password)) }
            .body<LoginResponse>()
            .token

    suspend fun logout() {
        client.post(url("auth", "logout"))
    }

    suspend fun items(parentId: String?, sort: SortField, descending: Boolean): List<Item> =
        client.get(url("items")) {
            parameter("parentId", parentId)
            parameter("sort", sort.apiName)
            parameter("order", if (descending) "desc" else "asc")
        }.body<ItemsResponse>().items

    suspend fun item(id: String): Item = client.get(url("items", id)).body()

    suspend fun search(query: String): List<Item> =
        client.get(url("search")) { parameter("q", query) }.body<ItemsResponse>().items

    suspend fun createFolder(name: String, parentId: String?): Item =
        client.post(url("folders")) { jsonBody(CreateFolderRequest(name, parentId)) }
            .body<Item>()
            .also { notifyChanged() }

    suspend fun rename(id: String, name: String): Item =
        updateItem(id, buildJsonObject { put("name", name) })

    suspend fun move(id: String, parentId: String?): Item =
        updateItem(id, buildJsonObject { put("parentId", parentId) })

    suspend fun moveToTrash(id: String) {
        client.delete(url("items", id))
        notifyChanged()
    }

    suspend fun trash(): List<Item> = client.get(url("trash")).body<ItemsResponse>().items

    suspend fun restore(id: String): Item =
        client.post(url("trash", id, "restore")).body<Item>().also { notifyChanged() }

    suspend fun deleteForever(id: String) {
        client.delete(url("trash", id))
        notifyChanged()
    }

    suspend fun emptyTrash() {
        client.delete(url("trash"))
        notifyChanged()
    }

    suspend fun storage(): StorageUsage = client.get(url("storage")).body()

    suspend fun createUpload(
        name: String,
        parentId: String?,
        size: Long,
        mimeType: String
    ): UploadSession = client.post(url("uploads")) {
        jsonBody(CreateUploadRequest(name, parentId, size, mimeType))
    }.body()

    suspend fun uploadOffset(uploadId: String): Long =
        client.get(url("uploads", uploadId)).body<UploadOffset>().offset

    suspend fun uploadChunk(
        uploadId: String,
        offset: Long,
        chunk: ByteArray,
        onProgress: suspend (sentBytes: Long) -> Unit
    ): Long = client.patch(url("uploads", uploadId)) {
        header("Upload-Offset", offset)
        setBody(ByteArrayContent(chunk, ContentType.Application.OctetStream))
        onUpload { sentBytes, _ -> onProgress(sentBytes) }
    }.body<UploadOffset>().offset

    suspend fun cancelUpload(uploadId: String) {
        client.delete(url("uploads", uploadId))
    }

    suspend fun content(
        id: String,
        offset: Long = 0,
        onContent: suspend (isPartial: Boolean, body: ByteReadChannel) -> Unit
    ) {
        client.prepareGet(url("items", id, "content")) {
            if (offset > 0) header(HttpHeaders.Range, "bytes=$offset-")
        }.execute { response ->
            onContent(response.status == HttpStatusCode.PartialContent, response.bodyAsChannel())
        }
    }

    fun notifyChanged() {
        _changes.tryEmit(Unit)
    }

    private suspend fun updateItem(id: String, changes: JsonObject): Item =
        client.patch(url("items", id)) { jsonBody(changes) }
            .body<Item>()
            .also { notifyChanged() }

    private suspend fun url(vararg segments: String): String {
        val baseUrl = session.first()?.baseUrl ?: throw ApiException(ApiException.UNAUTHORIZED)
        return segments.joinToString(separator = "/", prefix = "$baseUrl$API_PATH/") {
            it.encodeURLPathPart()
        }
    }

    private inline fun <reified T> HttpRequestBuilder.jsonBody(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }
}
