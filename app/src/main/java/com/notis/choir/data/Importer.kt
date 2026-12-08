package com.notis.choir.data

import android.content.ContentResolver
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class ImportResult(val added: List<Song>, val failed: List<String>)

/**
 * Copies shared or picked files into a concert. Each PDF becomes one song; all images in one
 * import become one song with a page per image (several WhatsApp photos of one piece, for example).
 */
class Importer(private val resolver: ContentResolver, private val library: Library) {

    suspend fun import(concert: Concert, uris: List<Uri>, name: String? = null): ImportResult =
        withContext(Dispatchers.IO) {
            val added = mutableListOf<Song>()
            val failed = mutableListOf<String>()
            val (images, others) = uris.partition { resolver.getType(it)?.startsWith("image/") == true }

            for (uri in others) {
                val fileName = displayName(uri) ?: "Sheet music"
                val song = runCatching {
                    library.addSong(concert, name ?: fileName) { out ->
                        resolver.openInputStream(uri)!!.use { it.copyTo(out) }
                    }
                }.getOrNull()
                if (song != null && PdfPages.isValid(song.file)) {
                    added += song
                } else {
                    song?.let { library.deleteSong(concert, it) }
                    failed += fileName
                }
            }

            if (images.isNotEmpty()) {
                val songName = name ?: displayName(images.first())?.substringBeforeLast('.') ?: "Photos ${timestamp()}"
                val song = runCatching {
                    library.addSong(concert, songName) { out -> imagesToPdf(images, out) }
                }.getOrNull()
                if (song != null && PdfPages.isValid(song.file)) added += song else {
                    song?.let { library.deleteSong(concert, it) }
                    failed += songName
                }
            }
            ImportResult(added, failed)
        }

    private fun imagesToPdf(uris: List<Uri>, out: OutputStream) {
        val doc = PdfDocument()
        try {
            uris.forEachIndexed { index, uri ->
                // ImageDecoder applies the camera's EXIF rotation, so photos come out upright.
                val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                    val longSide = max(info.size.width, info.size.height)
                    if (longSide > MAX_IMAGE_PX) {
                        val scale = MAX_IMAGE_PX.toFloat() / longSide
                        decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                // A4-wide page with the photo's proportions; the bitmap keeps its full resolution inside.
                val pageW = A4_WIDTH_PT
                val pageH = (pageW * bitmap.height.toFloat() / bitmap.width).toInt()
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create())
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(bitmap, null, Rect(0, 0, pageW, pageH), Paint(Paint.FILTER_BITMAP_FLAG))
                doc.finishPage(page)
                bitmap.recycle()
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun displayName(uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    companion object {
        private const val MAX_IMAGE_PX = 3000
        private const val A4_WIDTH_PT = 595

        fun timestamp(): String = SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.getDefault()).format(Date())
    }
}
