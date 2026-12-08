package com.notis.choir

import com.notis.choir.data.Crop
import com.notis.choir.data.findContentCrop
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentCropTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    @Test
    fun trimsMarginsButIgnoresSpecksAndFaintScanShadows() {
        val w = 400
        val h = 600
        val px = IntArray(w * h) { white }
        // Staff lines from x=60 to x=339, every 10 rows from y=80 to y=520.
        for (y in 80..520 step 10) for (x in 60..339) px[y * w + x] = black
        // A single dust speck in the top-left margin must not stop the crop.
        px[5 * w + 5] = black
        // A light grey scanner edge down the right side (luminance 200) is not ink.
        for (y in 0 until h) px[y * w + 395] = 0xFFC8C8C8.toInt()

        val crop = findContentCrop(px, w, h)

        val pad = 0.015f * w // padding is a fraction of the page width on every side
        assertEquals((60 - pad) / w, crop.left, 1e-4f)
        assertEquals((340 + pad) / w, crop.right, 1e-4f)
        assertEquals((80 - pad) / h, crop.top, 1e-4f)
        assertEquals((521 + pad) / h, crop.bottom, 1e-4f)
    }

    @Test
    fun blankOrNearlyBlankPagesStayWhole() {
        val w = 200
        val h = 300
        val blank = IntArray(w * h) { white }
        assertEquals(Crop.FULL, findContentCrop(blank, w, h))

        // Only a page number in the corner: cropping to it would blow it up to full screen.
        val pageNumber = IntArray(w * h) { white }
        for (y in 280..290) for (x in 180..190) pageNumber[y * w + x] = black
        assertEquals(Crop.FULL, findContentCrop(pageNumber, w, h))
    }
}
