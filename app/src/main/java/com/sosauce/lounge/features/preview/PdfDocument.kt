package com.sosauce.lounge.features.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_BITMAP_SIDE = 4096f

fun Context.pdfCacheFolder(): File = File(cacheDir, "pdf")

fun Context.macCacheFolder(): File = File(cacheDir, "mac")

class PdfDocument(file: File) {
    private val renderer = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
    private val mutex = Mutex()
    private var isClosed = false

    val pageCount: Int = renderer.pageCount

    suspend fun render(pageIndex: Int, targetWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (isClosed) return@withLock null
            renderer.openPage(pageIndex).use { page ->
                val scale = minOf(
                    targetWidth / page.width.toFloat(),
                    MAX_BITMAP_SIDE / page.width,
                    MAX_BITMAP_SIDE / page.height
                )
                val bitmap = createBitmap(
                    width = (page.width * scale).toInt().coerceAtLeast(1),
                    height = (page.height * scale).toInt().coerceAtLeast(1)
                )
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }

    suspend fun close() = mutex.withLock {
        isClosed = true
        renderer.close()
    }
}
