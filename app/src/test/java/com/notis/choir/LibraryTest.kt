package com.notis.choir

import com.notis.choir.data.AnnotationStore
import com.notis.choir.data.Library
import com.notis.choir.data.Stroke
import com.notis.choir.data.eraserHits
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun library() = Library(tmp.newFolder("concerts"))

    @Test
    fun songsKeepProgramOrderThroughMovesRenamesAndDeletes() {
        val lib = library()
        val concert = lib.createConcert("Christmas 2026")
        // Added in non-alphabetical order: the program order must win over file names.
        listOf("Zvaigznes", "Ave Maria", "Mazs bij' tēvu novadiņš").forEach { name ->
            lib.addSong(concert, "$name.pdf") { it.write(byteArrayOf(1)) }
        }
        assertEquals(listOf("Zvaigznes", "Ave Maria", "Mazs bij' tēvu novadiņš"), lib.songs(concert).map { it.name })

        lib.moveSong(concert, lib.songs(concert)[2], -2)
        assertEquals(listOf("Mazs bij' tēvu novadiņš", "Zvaigznes", "Ave Maria"), lib.songs(concert).map { it.name })

        val renamed = lib.renameSong(concert, lib.songs(concert)[1], "Zvaigznes (sopr.)")
        assertEquals(listOf("Mazs bij' tēvu novadiņš", "Zvaigznes (sopr.)", "Ave Maria"), lib.songs(concert).map { it.name })

        lib.deleteSong(concert, renamed)
        assertEquals(listOf("Mazs bij' tēvu novadiņš", "Ave Maria"), lib.songs(concert).map { it.name })
        assertEquals(2, lib.concerts().single().songCount)
    }

    @Test
    fun duplicateNamesGetNumberedAndUnsafeCharactersAreReplaced() {
        val lib = library()
        val concert = lib.createConcert("Spring/Summer")
        assertEquals("Spring_Summer", concert.name)
        val a = lib.addSong(concert, "Ave Maria.pdf") { it.write(byteArrayOf(1)) }
        val b = lib.addSong(concert, "Ave Maria.pdf") { it.write(byteArrayOf(2)) }
        assertEquals("Ave Maria", a.name)
        assertEquals("Ave Maria (2)", b.name)
        assertEquals(1, a.file.readBytes().single().toInt())
    }

    @Test
    fun renamingASongKeepsItsNotes() {
        val lib = library()
        val concert = lib.createConcert("Rehearsal")
        val song = lib.addSong(concert, "Old") { it.write(byteArrayOf(1)) }
        AnnotationStore.save(lib.notesFile(song), mapOf(0 to listOf(Stroke(1, 0.01f, floatArrayOf(0.5f, 0.5f)))))
        val renamed = lib.renameSong(concert, song, "New")
        assertEquals(1, AnnotationStore.load(lib.notesFile(renamed))[0]!!.size)
    }

    @Test
    fun notesRoundTripPerPage() {
        val file = tmp.root.resolve("notes/song.pdf.json")
        val red = 0xFFD32F2F.toInt()
        AnnotationStore.save(
            file,
            mapOf(
                0 to listOf(Stroke(red, 0.0028f, floatArrayOf(0.1f, 0.2f, 0.3f, 0.4f))),
                3 to listOf(Stroke(0x66FFEB3B, 0.022f, floatArrayOf(0.9f, 0.95f))),
                5 to emptyList(),
            ),
        )
        val loaded = AnnotationStore.load(file)
        assertEquals(setOf(0, 3), loaded.keys)
        val s = loaded[0]!!.single()
        assertEquals(red, s.color)
        assertEquals(0.0028f, s.width, 1e-6f)
        assertArrayEquals(floatArrayOf(0.1f, 0.2f, 0.3f, 0.4f), s.points, 1e-4f)
        assertEquals(0x66FFEB3B, loaded[3]!!.single().color)
    }

    @Test
    fun eraserTouchesStrokeSegmentsInPagePixels() {
        // Horizontal line across the middle of a 1000 x 2000 px page, 4 px thick.
        val line = Stroke(0, 0.004f, floatArrayOf(0.2f, 0.5f, 0.8f, 0.5f))
        // Between the two points, not near either end: needs segment distance, not point distance.
        assertTrue(eraserHits(line, 500f, 1010f, 10f, 1000f, 2000f))
        assertFalse(eraserHits(line, 500f, 1015f, 10f, 1000f, 2000f))
        // Past the end of the segment.
        assertFalse(eraserHits(line, 815f, 1000f, 10f, 1000f, 2000f))
        // y is scaled by page height (0.5 * 2000 = 1000), not width.
        assertFalse(eraserHits(line, 500f, 500f, 10f, 1000f, 2000f))
    }
}
