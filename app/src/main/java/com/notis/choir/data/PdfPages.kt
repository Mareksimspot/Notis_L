package com.notis.choir.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/** Part of a page, as fractions of its width and height (0..1). */
data class Crop(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top

    companion object {
        val FULL = Crop(0f, 0f, 1f, 1f)
    }
}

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

    private val crops = arrayOfNulls<Crop>(pageCount)

    /** The printed area of a page without its blank margins, found from a small preview render. */
    suspend fun contentCrop(index: Int): Crop = crops[index] ?: withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (closed) return@withContext Crop.FULL
            renderer.openPage(index).use { page ->
                val w = PREVIEW_WIDTH_PX
                val h = (w * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val pixels = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
                bmp.recycle()
                findContentCrop(pixels, w, h)
            }
        }.also { crops[index] = it }
    }

    /** Renders the [crop] part of a page, scaled to [widthPx] wide. */
    suspend fun render(index: Int, widthPx: Int, crop: Crop = Crop.FULL): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (closed) return@withContext null
            renderer.openPage(index).use { page ->
                val w = widthPx.coerceIn(1, MAX_WIDTH_PX)
                val cropW = crop.width * page.width
                val cropH = crop.height * page.height
                val h = (w * cropH / cropW).toInt().coerceAtLeast(1)
                val scale = w / cropW
                val matrix = Matrix().apply {
                    setTranslate(-crop.left * page.width, -crop.top * page.height)
                    postScale(scale, scale)
                }
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.WHITE)
                    page.render(it, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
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
        private const val MAX_WIDTH_PX = 3600
        private const val PREVIEW_WIDTH_PX = 400

        /** True when [file] opens as a PDF with at least one page. */
        fun isValid(file: File): Boolean =
            runCatching { PdfPages(file).use { it.pageCount > 0 } }.getOrDefault(false)
    }
}

/**
 * Finds the printed area of a page from its ARGB [pixels], leaving a small white border.
 * A row or column counts as printed when enough of its pixels are dark, so specks and the
 * faint grey of a scanned page do not stop the crop. Returns [Crop.FULL] for blank pages.
 */
fun findContentCrop(pixels: IntArray, width: Int, height: Int): Crop {
    val colDark = IntArray(width)
    val rowDark = IntArray(height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val p = pixels[y * width + x]
            val luminance = (299 * ((p shr 16) and 0xFF) + 587 * ((p shr 8) and 0xFF) + 114 * (p and 0xFF)) / 1000
            if (luminance < DARK_LUMINANCE) {
                colDark[x]++
                rowDark[y]++
            }
        }
    }
    val colMin = maxOf(2, height / 500)
    val rowMin = maxOf(2, width / 500)
    val left = colDark.indexOfFirst { it >= colMin }
    val right = colDark.indexOfLast { it >= colMin }
    val top = rowDark.indexOfFirst { it >= rowMin }
    val bottom = rowDark.indexOfLast { it >= rowMin }
    if (left < 0 || top < 0 || right - left < width / 5 || bottom - top < height / 5) return Crop.FULL

    val pad = CROP_PADDING * width
    return Crop(
        left = ((left - pad) / width).coerceAtLeast(0f),
        top = ((top - pad) / height).coerceAtLeast(0f),
        right = ((right + 1 + pad) / width).coerceAtMost(1f),
        bottom = ((bottom + 1 + pad) / height).coerceAtMost(1f),
    )
}

private const val DARK_LUMINANCE = 160
private const val CROP_PADDING = 0.015f // of the page width, on every side
