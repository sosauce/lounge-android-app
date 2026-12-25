package com.sosauce.lounge.features.transfers

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacException
import com.sosauce.lounge.core.network.ApiException
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.UploadSession
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val PROGRESS_INTERVAL_MS = 500L

private val transferSlots = Semaphore(3)

class TransferWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters), KoinComponent {
    private val api by inject<LoungeApi>()
    private val store by inject<TransferStore>()
    private val manager by inject<TransferManager>()
    private val downloadsFolder by inject<DownloadsFolder>()
    private val uploader by inject<Uploader>()
    private val downloader by inject<Downloader>()
    private val mac by inject<MacClient>()
    private val macTransfers by inject<MacTransfers>()
    private val notifications by inject<TransferNotifications>()

    private var isForeground = false
    private var lastProgressAt = 0L

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val id = inputData.getString(TRANSFER_ID)
        val transfer = id?.let { store.find(it) }
        if (transfer == null || transfer.isDone) return@withContext Result.success()

        try {
            transferSlots.withPermit {
                enterForeground(transfer)
                when (val task = transfer.task) {
                    is TransferTask.Upload -> upload(transfer, task)
                    is TransferTask.Download -> download(transfer, task)
                }
            }
            Result.success()
        } catch (exception: CancellationException) {
            throw exception
        } catch (failure: TransferFailure) {
            fail(id, applicationContext.getString(failure.messageId))
        } catch (exception: ApiException) {
            if (exception.isTransient) {
                Result.retry()
            } else {
                val message = exception.serverMessage
                    ?: applicationContext.getString(R.string.error_http, exception.status)
                fail(id, message)
            }
        } catch (exception: MacException) {
            fail(id, exception.text.resolve(applicationContext.resources))
        } catch (_: IOException) {
            Result.retry()
        } catch (_: Exception) {
            fail(id, applicationContext.getString(R.string.error_unexpected))
        }
    }

    private suspend fun fail(id: String, message: String): Result {
        store.update(id) { it.copy(error = message) }
        return Result.failure()
    }

    private suspend fun upload(transfer: Transfer, task: TransferTask.Upload) {
        if (transfer.isOnMac) {
            macTransfers.upload(
                transfer = transfer,
                folder = task.parentId.orEmpty(),
                openSource = { openSource(task) },
                onProgress = { reportProgress(transfer, it) }
            )
        } else {
            uploadToServer(transfer, task)
        }
        manager.releaseSource(task)
        store.update(transfer.id) { it.copy(isDone = true) }
        if (!transfer.isOnMac) api.notifyChanged()
    }

    private suspend fun uploadToServer(transfer: Transfer, task: TransferTask.Upload) {
        val knownOffset = task.uploadId?.let { existingOffset(it) }
        val session = if (task.uploadId != null && knownOffset != null) {
            UploadSession(task.uploadId, task.chunkSize)
        } else {
            startUpload(transfer, task)
        }
        uploader.upload(
            session = session,
            startOffset = knownOffset ?: 0,
            size = transfer.size,
            openSource = { openSource(task) },
            onProgress = { reportProgress(transfer, it) }
        )
    }

    private fun openSource(task: TransferTask.Upload): InputStream =
        applicationContext.contentResolver.openInputStream(task.sourceUri.toUri())
            ?: throw FileNotFoundException(task.sourceUri)

    private suspend fun existingOffset(uploadId: String): Long? = try {
        api.uploadOffset(uploadId)
    } catch (exception: ApiException) {
        if (exception.status != ApiException.NOT_FOUND) throw exception
        null
    }

    private suspend fun startUpload(transfer: Transfer, task: TransferTask.Upload): UploadSession {
        val session = api.createUpload(transfer.name, task.parentId, transfer.size, transfer.mimeType)
        store.update(transfer.id) {
            it.copy(task = task.copy(uploadId = session.uploadId, chunkSize = session.chunkSize))
        }
        return session
    }

    private suspend fun download(transfer: Transfer, task: TransferTask.Download) {
        val item = if (transfer.isOnMac) mac.item(task.itemId) else api.item(task.itemId)
        val isUnchanged = item.updatedAt == task.updatedAt && item.size == transfer.size
        val existing = task.destinationUri?.toUri()
        if (existing != null && !isUnchanged) downloadsFolder.discard(existing)

        val resumable = existing?.takeIf { isUnchanged }?.let { uri -> downloadsFolder.open(uri)?.let { uri to it } }
        val (destination, descriptor) = resumable ?: createDestination(transfer.id, item.name, transfer.mimeType)

        store.update(transfer.id) {
            it.copy(
                name = item.name,
                size = item.size,
                task = TransferTask.Download(item.id, item.updatedAt, destination.toString())
            )
        }
        val current = transfer.copy(name = item.name, size = item.size)
        descriptor.use {
            FileOutputStream(it.fileDescriptor).channel.use { channel ->
                if (transfer.isOnMac) {
                    macTransfers.download(item.id, item.size, channel) { bytes -> reportProgress(current, bytes) }
                } else {
                    downloader.download(item.id, item.size, channel) { bytes -> reportProgress(current, bytes) }
                }
            }
        }
        val published = failingWith(R.string.transfer_cannot_save) {
            downloadsFolder.publish(destination, item.name)
        }
        store.update(transfer.id) {
            it.copy(
                isDone = true,
                task = TransferTask.Download(item.id, item.updatedAt, published.toString())
            )
        }
    }

    private fun createDestination(id: String, name: String, mimeType: String) =
        failingWith(R.string.transfer_cannot_save) {
            val uri: Uri = downloadsFolder.create(id, name, mimeType)
            uri to (downloadsFolder.open(uri) ?: throw FileNotFoundException("$uri"))
        }

    private suspend fun enterForeground(transfer: Transfer) {
        try {
            setForeground(notifications.foregroundInfo(this.id, transfer, 0))
            isForeground = true
        } catch (_: IllegalStateException) {
            isForeground = false
        }
    }

    private suspend fun reportProgress(transfer: Transfer, bytes: Long) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastProgressAt < PROGRESS_INTERVAL_MS && bytes < transfer.size) return
        lastProgressAt = now
        setProgress(workDataOf(PROGRESS_BYTES to bytes))
        if (isForeground) setForeground(notifications.foregroundInfo(id, transfer, bytes))
    }

    companion object {
        const val TRANSFER_ID = "transfer_id"
        const val PROGRESS_BYTES = "progress_bytes"
    }
}
