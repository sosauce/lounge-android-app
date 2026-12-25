package com.sosauce.lounge.features.transfers

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class Transfer(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val task: TransferTask,
    val isOnMac: Boolean = false,
    val isDone: Boolean = false,
    val error: String? = null
)

@Serializable
sealed interface TransferTask {

    @Serializable
    data class Upload(
        val sourceUri: String,
        val parentId: String?,
        val uploadId: String? = null,
        val chunkSize: Int = 0
    ) : TransferTask

    @Serializable
    data class Download(
        val itemId: String,
        val updatedAt: Instant,
        val destinationUri: String? = null
    ) : TransferTask
}

enum class TransferStatus { Waiting, Running, Done, Failed }

data class TransferProgress(
    val transfer: Transfer,
    val status: TransferStatus,
    val transferredBytes: Long
) {
    val fraction: Float
        get() = if (transfer.size == 0L) 0f else transferredBytes / transfer.size.toFloat()
}
