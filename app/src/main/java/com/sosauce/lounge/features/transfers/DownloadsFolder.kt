package com.sosauce.lounge.features.transfers

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toFile
import androidx.core.net.toUri
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.coroutines.resume

private const val FOLDER_NAME = "Lounge"

class DownloadsFolder(private val context: Context) {
    private val resolver = context.contentResolver

    fun create(transferId: String, name: String, mimeType: String): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            createPending(name, mimeType)
        } else {
            val folder = publicFolder()
            if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Can't create $folder")
            File(folder, "$transferId.part").toUri()
        }

    fun open(destination: Uri): ParcelFileDescriptor? = try {
        resolver.openFileDescriptor(destination, "rw")
    } catch (_: FileNotFoundException) {
        null
    }

    suspend fun publish(destination: Uri, name: String): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(destination, values, null, null)
            return destination
        }
        val target = availableFile(publicFolder(), safeFileName(name))
        if (!destination.toFile().renameTo(target)) throw IOException("Can't create $target")
        return scan(target)
    }

    fun discard(destination: Uri) {
        if (destination.scheme == "file") destination.toFile().delete() else resolver.delete(destination, null, null)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createPending(name: String, mimeType: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeFileName(name))
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Can't create $name")
    }

    @Suppress("DEPRECATION")
    private fun publicFolder(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER_NAME)

    private suspend fun scan(file: File): Uri = suspendCancellableCoroutine { continuation ->
        MediaScannerConnection.scanFile(context, arrayOf(file.path), null) { _, uri ->
            continuation.resume(uri ?: file.toUri())
        }
    }
}

fun safeFileName(name: String): String =
    name.replace(Regex("[/\\\\\\p{Cntrl}]"), "_").trim('.', ' ').ifEmpty { "file" }

fun availableFile(folder: File, name: String): File {
    val stem = name.substringBeforeLast('.')
    val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    return generateSequence(1) { it + 1 }
        .map { File(folder, "$stem ($it)$extension") }
        .let { sequenceOf(File(folder, name)) + it }
        .first { !it.exists() }
}
