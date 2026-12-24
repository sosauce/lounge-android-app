package com.sosauce.lounge.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
enum class ItemType {
    @SerialName("file")
    File,

    @SerialName("folder")
    Folder
}

@Serializable
data class Item(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val type: ItemType,
    val size: Long,
    val mimeType: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val trashedAt: Instant? = null
) {
    val isFolder: Boolean
        get() = type == ItemType.Folder
}

enum class SortField(val apiName: String) {
    Name("name"),
    UpdatedAt("updatedAt"),
    Size("size")
}

@Serializable
data class StorageUsage(val usedBytes: Long, val freeBytes: Long, val totalBytes: Long)

@Serializable
data class UploadSession(val uploadId: String, val chunkSize: Int)

@Serializable
internal data class ItemsResponse(val items: List<Item>)

@Serializable
internal data class LoginRequest(val password: String)

@Serializable
internal data class LoginResponse(val token: String, val expiresAt: Instant)

@Serializable
internal data class CreateFolderRequest(val name: String, val parentId: String?)

@Serializable
internal data class CreateUploadRequest(
    val name: String,
    val parentId: String?,
    val size: Long,
    val mimeType: String
)

@Serializable
internal data class UploadOffset(val offset: Long)

@Serializable
internal data class ErrorResponse(val error: ErrorDetails)

@Serializable
internal data class ErrorDetails(val code: String, val message: String)
