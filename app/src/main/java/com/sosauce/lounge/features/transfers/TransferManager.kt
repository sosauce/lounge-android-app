package com.sosauce.lounge.features.transfers

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toFile
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.workDataOf
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.utils.mimeTypeFromName
import com.sosauce.lounge.core.utils.suspendRunCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val WORK_TAG = "transfer"
private const val ID_TAG_PREFIX = "transfer:"
private const val REMOTE_CLEANUP_TIMEOUT_MS = 5_000L

class TransferManager(
    private val context: Context,
    private val api: LoungeApi,
    private val macTransfers: MacTransfers,
    private val store: TransferStore,
    private val downloadsFolder: DownloadsFolder,
    private val scope: CoroutineScope
) {
    private val workManager = WorkManager.getInstance(context)
    private val resolver = context.contentResolver
    private val stagingFolder = File(context.noBackupFilesDir, "uploads")

    val transfers: Flow<List<TransferProgress>> = combine(
        store.transfers,
        workManager.getWorkInfosByTagFlow(WORK_TAG)
    ) { transfers, workInfos ->
        val workById = workInfos.associateBy { info ->
            info.tags.firstNotNullOfOrNull { tag ->
                tag.removePrefix(ID_TAG_PREFIX).takeIf { tag.startsWith(ID_TAG_PREFIX) }
            }
        }
        transfers.asReversed().map { transfer ->
            val work = workById[transfer.id]
            TransferProgress(
                transfer = transfer,
                status = transfer.statusWith(work),
                transferredBytes = work?.progress?.getLong(TransferWorker.PROGRESS_BYTES, 0) ?: 0
            )
        }
    }

    fun deleteOrphanedStagedFiles() {
        val stagedFiles = stagingFolder.listFiles().orEmpty()
        if (stagedFiles.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val knownIds = store.all().map { it.id }.toSet()
            stagedFiles.filterNot { it.name in knownIds }.forEach { it.delete() }
        }
    }

    suspend fun upload(uris: List<Uri>, parentId: String?, isOnMac: Boolean = false) = withContext(Dispatchers.IO) {
        val uploads = mutableListOf<Transfer>()
        try {
            uris.forEach { uploads += prepareUpload(it, parentId).copy(isOnMac = isOnMac) }
            store.add(uploads)
        } catch (exception: Exception) {
            uploads.forEach { releaseSource(it.task as TransferTask.Upload) }
            throw exception
        }
        uploads.forEach { enqueue(it.id) }
    }

    suspend fun download(items: List<Item>, isOnMac: Boolean = false) {
        val downloads = items.filterNot { it.isFolder }.map { item ->
            Transfer(
                id = UUID.randomUUID().toString(),
                name = item.name,
                mimeType = item.mimeType ?: mimeTypeFromName(item.name),
                size = item.size,
                task = TransferTask.Download(item.id, item.updatedAt),
                isOnMac = isOnMac
            )
        }
        store.add(downloads)
        downloads.forEach { enqueue(it.id) }
    }

    suspend fun retry(id: String) {
        store.update(id) { it.copy(error = null) }
        enqueue(id)
    }

    suspend fun resumeUnfinished() {
        store.all().filter { !it.isDone && it.error == null }.forEach { enqueue(it.id) }
    }

    suspend fun cancel(transfer: Transfer) {
        workManager.cancelUniqueWork(transfer.id).await()
        discard(listOf(transfer))
    }

    suspend fun clearFinished() {
        store.remove(store.all().filter { it.isDone }.map { it.id }.toSet())
    }

    suspend fun cancelAll() {
        workManager.cancelAllWorkByTag(WORK_TAG).await()
        discard(store.all())
    }

    suspend fun cancelUnfinishedOnMac() {
        store.all().filter { it.isOnMac && !it.isDone }.forEach { cancel(it) }
    }

    suspend fun releaseSource(upload: TransferTask.Upload) = withContext(Dispatchers.IO) {
        val source = upload.sourceUri.toUri()
        if (source.scheme == "file") {
            source.toFile().delete()
            return@withContext
        }
        val isStillNeeded = store.all().count { other ->
            !other.isDone && (other.task as? TransferTask.Upload)?.sourceUri == upload.sourceUri
        } > 1
        if (!isStillNeeded) {
            try {
                resolver.releasePersistableUriPermission(source, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                return@withContext
            }
        }
    }

    private suspend fun discard(transfers: List<Transfer>) {
        val unfinished = transfers.filterNot { it.isDone }
        unfinished.forEach { transfer ->
            when (val task = transfer.task) {
                is TransferTask.Upload -> releaseSource(task)
                is TransferTask.Download -> withContext(Dispatchers.IO) {
                    task.destinationUri?.let { downloadsFolder.discard(it.toUri()) }
                }
            }
        }
        store.remove(transfers.map { it.id }.toSet())
        withTimeoutOrNull(REMOTE_CLEANUP_TIMEOUT_MS) {
            unfinished.forEach { transfer ->
                val upload = transfer.task as? TransferTask.Upload ?: return@forEach
                suspendRunCatching { discardRemoteUpload(transfer, upload) }
            }
        }
    }

    private suspend fun discardRemoteUpload(transfer: Transfer, upload: TransferTask.Upload) {
        if (transfer.isOnMac) {
            macTransfers.discardUpload(transfer.id, upload.parentId.orEmpty())
        } else {
            upload.uploadId?.let { api.cancelUpload(it) }
        }
    }

    private fun enqueue(id: String) {
        val request = OneTimeWorkRequestBuilder<TransferWorker>()
            .setInputData(workDataOf(TransferWorker.TRANSFER_ID to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(WORK_TAG)
            .addTag(ID_TAG_PREFIX + id)
            .build()
        workManager.enqueueUniqueWork(id, ExistingWorkPolicy.REPLACE, request)
    }

    private fun prepareUpload(uri: Uri, parentId: String?): Transfer {
        if (uri.scheme != "content") throw FileNotFoundException("Unsupported source")
        val id = UUID.randomUUID().toString()
        val name = displayName(uri)
        val length = if (keepAccess(uri)) lengthOf(uri) else null
        val stagedFile = if (length == null) stage(uri, id) else null
        return Transfer(
            id = id,
            name = name,
            mimeType = resolver.getType(uri) ?: mimeTypeFromName(name),
            size = length ?: stagedFile!!.length(),
            task = TransferTask.Upload(
                sourceUri = (stagedFile?.toUri() ?: uri).toString(),
                parentId = parentId
            )
        )
    }

    private fun keepAccess(uri: Uri): Boolean = try {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (_: SecurityException) {
        false
    }

    private fun lengthOf(uri: Uri): Long? =
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }?.takeIf { it >= 0 }

    private fun stage(uri: Uri, id: String): File {
        stagingFolder.mkdirs()
        val file = File(stagingFolder, id)
        try {
            val input = resolver.openInputStream(uri) ?: throw FileNotFoundException("$uri")
            input.use { source -> file.outputStream().use(source::copyTo) }
        } catch (exception: IOException) {
            file.delete()
            throw exception
        }
        return file
    }

    private fun displayName(uri: Uri): String =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: uri.lastPathSegment
            ?: "file"

    private fun Transfer.statusWith(work: WorkInfo?): TransferStatus = when {
        isDone -> TransferStatus.Done
        error != null || work?.state == WorkInfo.State.CANCELLED || work?.state == WorkInfo.State.FAILED ->
            TransferStatus.Failed

        work?.state == WorkInfo.State.RUNNING -> TransferStatus.Running
        else -> TransferStatus.Waiting
    }
}
