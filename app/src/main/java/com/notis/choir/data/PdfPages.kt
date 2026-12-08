package com.notis.choir.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/** Renders pages of one PDF. PdfRenderer allows one open page at a time, so every call takes [lock]. */
class PdfPages(file: File) : Closeable {
    private val lock = Any()
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = try {
        PdfRenderer(fd)
    } catch (e: Exception) {
        fd.close()
        throw e
    }
    private var closed = false

    val pageCount: Int = renderer.pageCount

    /** Width divided by height of each page. */
    val aspectRatios: List<Float> = List(pageCount) { i ->
        renderer.openPage(i).use { it.width.toFloat() / it.height }
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (closed) return@withContext null
            renderer.openPage(index).use { page ->
                val w = widthPx.coerceIn(1, MAX_WIDTH_PX)
                val h = (w * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.WHITE)
                    page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            renderer.close()
            fd.close()
        }
    }

    companion object {
        private const val MAX_WIDTH_PX = 2400

        /** True when [file] opens as a PDF with at least one page. */
        fun isValid(file: File): Boolean =
            runCatching { PdfPages(file).use { it.pageCount > 0 } }.getOrDefault(false)
    }
}
