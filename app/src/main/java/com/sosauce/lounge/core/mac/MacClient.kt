package com.sosauce.lounge.core.mac

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mserref.NtStatus
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.msfscc.fileinformation.FileBasicInformation
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.common.SMBRuntimeException
import com.hierynomus.smbj.share.DiskEntry
import com.hierynomus.smbj.share.DiskShare
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.ItemType
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.numberedNames
import java.io.Closeable
import java.util.EnumSet
import java.util.concurrent.TimeUnit
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runInterruptible

private const val REQUEST_TIMEOUT_SECONDS = 10L
private const val INVALID_NAME_CHARACTERS = "/\\:*?\"<>|"

class MacClient(private val connection: Flow<MacConnection?>) {
    private val config by lazy {
        SmbConfig.builder()
            .withSigningRequired(true)
            .withEncryptData(true)
            .withDirectoryLeasingEnabled(false)
            .withTransactTimeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
    private var active: ActiveShare? = null

    private val _changes = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val changes = _changes.asSharedFlow()

    suspend fun verify(candidate: MacConnection) = runInterruptible(Dispatchers.IO) {
        translatingMacErrors { connect(candidate).use { it.share.list("") } }
        Unit
    }

    suspend fun items(folder: String): List<Item> = onShare { share ->
        share.children(folder).filterNot { it.isHidden }.map { it.toItem(folder) }
    }

    suspend fun item(path: String): Item = onShare { share ->
        val information = share.getFileInformation(path)
        fileItem(
            path = path,
            size = information.standardInformation.endOfFile,
            createdAt = information.basicInformation.creationTime.toEpochMillis(),
            updatedAt = information.basicInformation.lastWriteTime.toEpochMillis()
        )
    }

    suspend fun createFolder(parent: String, name: String) {
        checkName(name)
        onShare { it.mkdir(macPath(parent, name)) }
        notifyChanged()
    }

    suspend fun rename(path: String, name: String) {
        checkName(name)
        onShare { it.rename(path, macPath(path.parentPath(), name)) }
        notifyChanged()
    }

    suspend fun publish(partPath: String, name: String) {
        onShare { share ->
            numberedNames(name).first { candidate ->
                try {
                    share.rename(partPath, macPath(partPath.parentPath(), candidate))
                    true
                } catch (exception: SMBApiException) {
                    if (exception.status != NtStatus.STATUS_OBJECT_NAME_COLLISION) throw exception
                    false
                }
            }
        }
        notifyChanged()
    }

    suspend fun delete(path: String) {
        try {
            onShare { it.deleteFileOrEmptyFolder(path) }
        } finally {
            notifyChanged()
        }
    }

    suspend fun open(path: String, isForWriting: Boolean = false): MacFile = onShare { share ->
        MacFile(
            share.openFile(
                path,
                if (isForWriting) {
                    EnumSet.of(AccessMask.GENERIC_READ, AccessMask.GENERIC_WRITE)
                } else {
                    EnumSet.of(AccessMask.GENERIC_READ)
                },
                null,
                SMB2ShareAccess.ALL,
                if (isForWriting) SMB2CreateDisposition.FILE_OPEN_IF else SMB2CreateDisposition.FILE_OPEN,
                null
            )
        )
    }

    suspend fun disconnect() = runInterruptible(Dispatchers.IO) { closeActive() }

    private fun notifyChanged() {
        _changes.tryEmit(Unit)
    }

    private suspend fun <T> onShare(block: (DiskShare) -> T): T {
        val current = connection.first() ?: throw MacException(UiText.Resource(R.string.mac_not_set_up))
        return runInterruptible(Dispatchers.IO) {
            translatingMacErrors { block(shareFor(current)) }
        }
    }

    @Synchronized
    private fun shareFor(current: MacConnection): DiskShare {
        active?.takeIf { it.connection === current && it.isAlive() }?.let { return it.share }
        closeActive()
        return connect(current).also { active = it }.share
    }

    @Synchronized
    private fun closeActive() {
        active?.close()
        active = null
    }

    private fun connect(connection: MacConnection): ActiveShare {
        val client = SMBClient(config)
        try {
            val session = client.connect(connection.host).authenticate(
                AuthenticationContext(connection.username, connection.password.toCharArray(), "")
            )
            if (session.isGuest || session.isAnonymous) {
                throw MacException(UiText.Resource(R.string.mac_sign_in_failed))
            }
            session.sessionContext.isSigningRequired = true
            val share = session.connectShare(connection.share) as? DiskShare
                ?: throw MacException(UiText.Resource(R.string.mac_share_not_found))
            return ActiveShare(connection, client, share)
        } catch (exception: Exception) {
            client.close()
            throw exception
        }
    }
}

private class ActiveShare(
    val connection: MacConnection,
    private val client: SMBClient,
    val share: DiskShare
) : Closeable {
    fun isAlive(): Boolean = try {
        share.isConnected && share.folderExists("")
    } catch (exception: SMBRuntimeException) {
        if (Thread.currentThread().isInterrupted) throw exception
        false
    }

    override fun close() = client.close()
}

fun macPath(folder: String, name: String): String = if (folder.isEmpty()) name else "$folder\\$name"

fun macFileName(name: String): String = name.map { if (it in INVALID_NAME_CHARACTERS) '_' else it }.joinToString("")

private fun String.parentPath(): String = substringBeforeLast('\\', "")

private fun checkName(name: String) {
    if (name == "." || name == ".." || name.any { it in INVALID_NAME_CHARACTERS }) {
        throw MacException(UiText.Resource(R.string.mac_invalid_name))
    }
}

private fun DiskShare.children(folder: String): List<FileIdBothDirectoryInformation> =
    list(folder).filterNot { it.fileName == "." || it.fileName == ".." || '\\' in it.fileName || '/' in it.fileName }

private fun DiskShare.isRealFolder(path: String): Boolean {
    val attributes = openEntry(path).use {
        it.getFileInformation(FileBasicInformation::class.java).fileAttributes
    }
    return attributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value != 0L &&
            attributes and FileAttributes.FILE_ATTRIBUTE_REPARSE_POINT.value == 0L
}

private fun DiskShare.deleteFileOrEmptyFolder(path: String) {
    if (isRealFolder(path)) {
        val (finderFiles, contents) = children(path).partition { it.isFinderMetadata }
        if (contents.isNotEmpty()) throw MacException(UiText.Resource(R.string.mac_folder_not_empty))
        finderFiles.forEach { deleteEntry(macPath(path, it.fileName)) }
    }
    deleteEntry(path)
}

private fun DiskShare.deleteEntry(path: String) = openEntry(path).use { it.deleteOnClose() }

private fun DiskShare.rename(path: String, newPath: String) = openEntry(path).use { it.rename(newPath, false) }

private fun DiskShare.openEntry(path: String): DiskEntry = open(
    path,
    EnumSet.of(AccessMask.DELETE, AccessMask.FILE_READ_ATTRIBUTES),
    null,
    SMB2ShareAccess.ALL,
    SMB2CreateDisposition.FILE_OPEN,
    EnumSet.of(SMB2CreateOptions.FILE_OPEN_REPARSE_POINT)
)

private val FileIdBothDirectoryInformation.isFolder: Boolean
    get() = has(FileAttributes.FILE_ATTRIBUTE_DIRECTORY)

private val FileIdBothDirectoryInformation.isFinderMetadata: Boolean
    get() = !isFolder && (fileName == ".DS_Store" || fileName.startsWith("._"))

private val FileIdBothDirectoryInformation.isHidden: Boolean
    get() = fileName.startsWith('.') || has(FileAttributes.FILE_ATTRIBUTE_HIDDEN)

private fun FileIdBothDirectoryInformation.has(attribute: FileAttributes): Boolean =
    fileAttributes and attribute.value != 0L

private fun FileIdBothDirectoryInformation.toItem(folder: String): Item = fileItem(
    path = macPath(folder, fileName),
    size = endOfFile,
    createdAt = creationTime.toEpochMillis(),
    updatedAt = lastWriteTime.toEpochMillis()
).copy(type = if (isFolder) ItemType.Folder else ItemType.File)

private fun fileItem(path: String, size: Long, createdAt: Long, updatedAt: Long) = Item(
    id = path,
    name = path.substringAfterLast('\\'),
    type = ItemType.File,
    size = size,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt)
)
