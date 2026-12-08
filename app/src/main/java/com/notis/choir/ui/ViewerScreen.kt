package com.notis.choir.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notis.choir.audio.PianoSynth
import com.notis.choir.data.PdfPages
import com.notis.choir.data.Song
import com.notis.choir.data.Stroke
import kotlinx.coroutines.launch

enum class Tool { PEN, HIGHLIGHTER, ERASER }

private val PenColors = listOf(Color(0xFF111111), Color(0xFFD32F2F), Color(0xFF1565C0), Color(0xFF2E7D32))
private val HighlighterColor = Color(0x66FFEB3B)
private const val PEN_WIDTH = 0.0028f // fraction of page width
private const val HIGHLIGHTER_WIDTH = 0.022f
private val EraserRadius = 14.dp

/** Pen settings shared by every page of the open song. */
class PenState {
    var editing by mutableStateOf(false)
    var tool by mutableStateOf(Tool.PEN)
    var color by mutableStateOf(PenColors[0])
    var fingerDraws by mutableStateOf(false)
}

@Composable
fun ViewerScreen(
    songs: List<Song>,
    songIndex: Int,
    notes: SongNotes,
    piano: PianoSynth,
    onSelectSong: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val song = songs[songIndex]
    val pen = remember { PenState() }
    var pianoOpen by rememberSaveable { mutableStateOf(false) }

    val pages = remember(song.file) { runCatching { PdfPages(song.file) }.getOrNull() }
    DisposableEffect(pages) { onDispose { pages?.close() } }
    val pagerState = rememberPagerState(pageCount = { pages?.pageCount ?: 0 })
    // Each song starts on its first page.
    LaunchedEffect(song.file) { pagerState.scrollToPage(0) }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFE9E9E9)).windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ViewerToolbar(
            songs = songs,
            songIndex = songIndex,
            pageLabel = pages?.let { "${pagerState.currentPage + 1} / ${it.pageCount}" } ?: "",
            pen = pen,
            pianoOpen = pianoOpen,
            onBack = onBack,
            onSelectSong = onSelectSong,
            onTogglePiano = { pianoOpen = !pianoOpen },
        )
        if (pen.editing) {
            PenToolbar(
                pen = pen,
                canUndo = notes.canUndo,
                onUndo = notes::undo,
                onClearPage = { notes.clear(pagerState.currentPage) },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (pages == null) {
                Text("This file cannot be opened as a PDF.", Modifier.align(Alignment.Center))
            } else {
                SheetPager(pages, pagerState, notes, pen)
            }
            PianoPopup(pianoOpen, piano, onClose = { pianoOpen = false })
        }
    }
}

/** Slides the piano down from the toolbar over the top of the sheet. */
@Composable
private fun PianoPopup(open: Boolean, piano: PianoSynth, onClose: () -> Unit) {
    AnimatedVisibility(
        visible = open,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
    ) {
        PianoPanel(onKey = piano::play, onClose = onClose)
    }
}

@Composable
private fun ViewerToolbar(
    songs: List<Song>,
    songIndex: Int,
    pageLabel: String,
    pen: PenState,
    pianoOpen: Boolean,
    onBack: () -> Unit,
    onSelectSong: (Int) -> Unit,
    onTogglePiano: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(songIndex) { listState.animateScrollToItem(songIndex) }
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to song list") }
            LazyRow(
                state = listState,
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                itemsIndexed(songs, key = { _, s -> s.file.path }) { index, s ->
                    FilterChip(
                        selected = index == songIndex,
                        onClick = { onSelectSong(index) },
                        label = {
                            Text(
                                "${index + 1}. ${s.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 10.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                    )
                }
            }
            Text(pageLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
            IconToggleButton(checked = pen.editing, onCheckedChange = { pen.editing = it }) {
                Icon(if (pen.editing) Icons.Default.Edit else Icons.Default.Create, "Notes with stylus",
                    tint = if (pen.editing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            IconToggleButton(checked = pianoOpen, onCheckedChange = { onTogglePiano() }) {
                Icon(Icons.Default.Piano, "Piano",
                    tint = if (pianoOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
private fun PenToolbar(pen: PenState, canUndo: Boolean, onUndo: () -> Unit, onClearPage: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Row(
                Modifier.fillMaxWidth().height(56.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PenColors.forEach { c ->
                    val selected = pen.tool == Tool.PEN && pen.color == c
                    Box(
                        Modifier.size(40.dp)
                            .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(6.dp)
                            .background(c, CircleShape)
                            .pointerInput(c) { detectTapGestures { pen.tool = Tool.PEN; pen.color = c } }
                    )
                }
                ToolChip("Highlighter", Icons.Default.Brush, pen.tool == Tool.HIGHLIGHTER) { pen.tool = Tool.HIGHLIGHTER }
                ToolChip("Eraser", Icons.Default.DeleteSweep, pen.tool == Tool.ERASER) { pen.tool = Tool.ERASER }
                ToolChip("Draw with finger", Icons.Default.TouchApp, pen.fingerDraws) { pen.fingerDraws = !pen.fingerDraws }
                Spacer(Modifier.width(16.dp))
                IconButton(onClick = onUndo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo") }
                IconButton(onClick = onClearPage) { Icon(Icons.Default.LayersClear, "Clear page") }
                TextButton(onClick = { pen.editing = false }) {
                    Icon(Icons.Default.Check, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Done")
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun ToolChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, Modifier.size(FilterChipDefaults.IconSize)) },
    )
}

@Composable
private fun SheetPager(pages: PdfPages, pagerState: PagerState, notes: SongNotes, pen: PenState) {
    val scope = rememberCoroutineScope()
    var drawing by remember { mutableStateOf(false) }
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        userScrollEnabled = !drawing,
        modifier = Modifier.fillMaxSize(),
    ) { index ->
        SheetPage(
            pages = pages,
            index = index,
            notes = notes,
            pen = pen,
            onDrawingChange = { drawing = it },
            // Tapping the outer quarter of a page also turns it, for when a swipe is awkward.
            onTapEdge = { forward ->
                val target = (pagerState.currentPage + if (forward) 1 else -1).coerceIn(0, pages.pageCount - 1)
                scope.launch { pagerState.animateScrollToPage(target) }
            },
        )
    }
}

@Composable
private fun SheetPage(
    pages: PdfPages,
    index: Int,
    notes: SongNotes,
    pen: PenState,
    onDrawingChange: (Boolean) -> Unit,
    onTapEdge: (forward: Boolean) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(pages) {
            detectTapGestures { pos ->
                when {
                    pos.x < size.width * 0.25f -> onTapEdge(false)
                    pos.x > size.width * 0.75f -> onTapEdge(true)
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        // Fit the whole page on screen, keeping its proportions.
        val aspect = pages.aspectRatios[index]
        val boxAspect = maxWidth / maxHeight
        val w = if (boxAspect > aspect) maxHeight * aspect else maxWidth
        val h = if (boxAspect > aspect) maxHeight else maxWidth / aspect
        val widthPx = with(LocalDensity.current) { w.roundToPx() }

        var bitmap by remember(pages, index) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(pages, index, widthPx) {
            bitmap = pages.render(index, widthPx)?.asImageBitmap()
        }
        Box(Modifier.size(w, h).background(Color.White)) {
            bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            AnnotationLayer(notes, index, pen, onDrawingChange)
        }
    }
}

@Composable
private fun AnnotationLayer(notes: SongNotes, page: Int, pen: PenState, onDrawingChange: (Boolean) -> Unit) {
    val live = remember { mutableStateListOf<Offset>() }
    var liveStyle by remember { mutableStateOf(Tool.PEN to Color.Black) }
    val eraserPx = with(LocalDensity.current) { EraserRadius.toPx() }
    Box(
        Modifier.fillMaxSize()
            .drawWithCache {
                // Reading the strokes here rebuilds the cached paths only when they change.
                val paths = notes.strokes(page).map { it to it.toPath(size) }
                onDrawBehind { paths.forEach { (s, p) -> drawMark(p, Color(s.color), s.width * size.width) } }
            }
            .drawWithCache {
                onDrawBehind {
                    val (tool, color) = liveStyle
                    if (live.isNotEmpty() && tool != Tool.ERASER) {
                        val path = Path().apply {
                            moveTo(live[0].x, live[0].y)
                            live.forEach { lineTo(it.x, it.y) }
                            if (live.size == 1) lineTo(live[0].x + 0.1f, live[0].y)
                        }
                        val width = if (tool == Tool.HIGHLIGHTER) HIGHLIGHTER_WIDTH else PEN_WIDTH
                        drawMark(path, color, width * size.width)
                    }
                }
            }
            .pointerInput(notes, page, pen.editing, pen.fingerDraws) {
                if (!pen.editing) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val stylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                    // Fingers keep turning pages unless "Draw with finger" is on.
                    if (!stylus && !pen.fingerDraws) return@awaitEachGesture
                    val tool = if (down.type == PointerType.Eraser) Tool.ERASER else pen.tool
                    val color = if (tool == Tool.HIGHLIGHTER) HighlighterColor else pen.color
                    liveStyle = tool to color
                    onDrawingChange(true)
                    down.consume()
                    live.clear()
                    live.add(down.position)
                    if (tool == Tool.ERASER) notes.erase(page, down.position.x, down.position.y, eraserPx, size.width.toFloat(), size.height.toFloat())
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.historical.forEach { live.add(it.position) }
                        live.add(change.position)
                        change.consume()
                        if (tool == Tool.ERASER) {
                            notes.erase(page, change.position.x, change.position.y, eraserPx, size.width.toFloat(), size.height.toFloat())
                        }
                    }
                    if (tool != Tool.ERASER) {
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val points = FloatArray(live.size * 2).also { arr ->
                            live.forEachIndexed { i, p ->
                                arr[2 * i] = (p.x / w).coerceIn(0f, 1f)
                                arr[2 * i + 1] = (p.y / h).coerceIn(0f, 1f)
                            }
                        }
                        val width = if (tool == Tool.HIGHLIGHTER) HIGHLIGHTER_WIDTH else PEN_WIDTH
                        notes.add(page, Stroke(color.toArgb(), width, points))
                    }
                    live.clear()
                    onDrawingChange(false)
                }
            }
    )
}

private fun Stroke.toPath(size: Size) = Path().apply {
    moveTo(x(0) * size.width, y(0) * size.height)
    for (i in 1 until pointCount) lineTo(x(i) * size.width, y(i) * size.height)
    if (pointCount == 1) lineTo(x(0) * size.width + 0.1f, y(0) * size.height)
}

private fun DrawScope.drawMark(path: Path, color: Color, widthPx: Float) {
    drawPath(path, color, style = DrawStroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
