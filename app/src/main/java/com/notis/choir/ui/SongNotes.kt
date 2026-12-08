package com.notis.choir.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.notis.choir.data.AnnotationStore
import com.notis.choir.data.Stroke
import com.notis.choir.data.eraserHits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** The stylus marks of one song, saved to [file] after every change. */
class SongNotes(private val file: File, private val scope: CoroutineScope) {
    private val pages = mutableStateMapOf<Int, List<Stroke>>().apply {
        putAll(runCatching { AnnotationStore.load(file) }.getOrDefault(emptyMap()))
    }
    private val undoStack = ArrayDeque<Pair<Int, List<Stroke>>>()

    var canUndo by mutableStateOf(false)
        private set

    fun strokes(page: Int): List<Stroke> = pages[page].orEmpty()

    fun add(page: Int, stroke: Stroke) = change(page, strokes(page) + stroke)

    fun erase(page: Int, px: Float, py: Float, radiusPx: Float, pageW: Float, pageH: Float) {
        val before = strokes(page)
        val after = before.filterNot { eraserHits(it, px, py, radiusPx, pageW, pageH) }
        if (after.size != before.size) change(page, after)
    }

    fun clear(page: Int) {
        if (strokes(page).isNotEmpty()) change(page, emptyList())
    }

    fun undo() {
        val (page, previous) = undoStack.removeLastOrNull() ?: return
        pages[page] = previous
        canUndo = undoStack.isNotEmpty()
        save()
    }

    private fun change(page: Int, strokes: List<Stroke>) {
        undoStack.addLast(page to strokes(page))
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        pages[page] = strokes
        canUndo = true
        save()
    }

    private fun save() {
        val snapshot = pages.toMap()
        scope.launch(saveDispatcher) { AnnotationStore.save(file, snapshot) }
    }

    private companion object {
        const val MAX_UNDO = 100

        // One writer at a time, so saves land in order.
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        val saveDispatcher = Dispatchers.IO.limitedParallelism(1)
    }
}
