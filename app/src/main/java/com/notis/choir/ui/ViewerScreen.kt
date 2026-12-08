package com.notis.choir.ui

import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.material.icons.filled.DoNotDisturbOff
import androidx.compose.material.icons.filled.DoNotDisturbOn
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import com.notis.choir.data.Crop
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
private const val MAX_ZOOM = 4f
private const val MAX_RENDER_ZOOM = 2f // sharper beyond this would need too much memory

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
    concertModeOn: Boolean,
    onToggleConcertMode: () -> Unit,
    onSelectSong: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val song = songs[songIndex]
    val pen = remember { PenState() }
    var pianoOpen by rememberSaveable { mutableStateOf(false) }
    var pianoOctave by rememberSaveable { mutableStateOf(0) }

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
            concertModeOn = concertModeOn,
            onToggleConcertMode = onToggleConcertMode,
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
            PianoPopup(pianoOpen, piano, pianoOctave, { pianoOctave = it }, onClose = { pianoOpen = false })
        }
    }
}

/** Slides the piano down from the toolbar over the top of the sheet. */
@Composable
private fun PianoPopup(open: Boolean, piano: PianoSynth, octave: Int, onOctaveChange: (Int) -> Unit, onClose: () -> Unit) {
    AnimatedVisibility(
        visible = open,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
    ) {
        PianoPanel(piano, octave, onOctaveChange, onClose)
    }
}

@Composable
private fun ViewerToolbar(
    songs: List<Song>,
    songIndex: Int,
    pageLabel: String,
    pen: PenState,
    pianoOpen: Boolean,
    concertModeOn: Boolean,
    onToggleConcertMode: () -> Unit,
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
            IconToggleButton(checked = concertModeOn, onCheckedChange = { onToggleConcertMode() }) {
                Icon(
                    if (concertModeOn) Icons.Default.DoNotDisturbOn else Icons.Default.DoNotDisturbOff,
                    if (concertModeOn) "Concert mode on" else "Concert mode",
                    tint = if (concertModeOn) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurface,
                )
            }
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
    var zoomed by remember { mutableStateOf(false) }
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        // While zoomed in, one finger pans the page instead of turning it.
        userScrollEnabled = !drawing && !zoomed,
        modifier = Modifier.fillMaxSize(),
    ) { index ->
        SheetPage(
            pages = pages,
            index = index,
            notes = notes,
            pen = pen,
            isCurrent = pagerState.currentPage == index,
            onDrawingChange = { drawing = it },
            onZoomedChange = { zoomed = it },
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
    isCurrent: Boolean,
    onDrawingChange: (Boolean) -> Unit,
    onZoomedChange: (Boolean) -> Unit,
    onTapEdge: (forward: Boolean) -> Unit,
) {
    // The page's printed area without its blank margins.
    val crop by produceState<Crop?>(null, pages, index) { value = pages.contentCrop(index) }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val c = crop ?: return@BoxWithConstraints
        val view = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        // Portrait shows the whole page; landscape fills the width and scrolls down the page.
        val aspect = pages.aspectRatios[index] * c.width / c.height
        val fitWidth = view.width > view.height || view.width / view.height < aspect
        val page = if (fitWidth) Size(view.width, view.width / aspect) else Size(view.height * aspect, view.height)
        // Where the page sits before zooming: centred where it is smaller than the screen, else at the top or left.
        val base = Offset(maxOf(0f, (view.width - page.width) / 2), maxOf(0f, (view.height - page.height) / 2))

        // Zoom and scroll position, both reset when the page or the screen size changes.
        var scale by remember(pages, index, view) { mutableFloatStateOf(1f) }
        var offset by remember(pages, index, view) { mutableStateOf(Offset.Zero) }
        // Zoom level the page bitmap is rendered at, updated when a pinch ends so text stays sharp.
        var renderZoom by remember(pages, index, view) { mutableFloatStateOf(1f) }
        // Leaving a page resets it, so every page starts whole and at the top.
        LaunchedEffect(isCurrent) {
            if (!isCurrent) {
                scale = 1f
                offset = Offset.Zero
                renderZoom = 1f
            }
        }
        LaunchedEffect(isCurrent, scale > 1f) { if (isCurrent) onZoomedChange(scale > 1f) }

        // Keeps the page on screen: centred along an axis where it fits, otherwise no empty space past its edges.
        fun clampAxis(o: Float, view: Float, base: Float, length: Float, s: Float): Float =
            if (length * s <= view) (view - length * s) / 2 - base * s
            else o.coerceIn(view - (base + length) * s, -base * s)
        fun clamp(o: Offset, s: Float) = Offset(
            clampAxis(o.x, view.width, base.x, page.width, s),
            clampAxis(o.y, view.height, base.y, page.height, s),
        )

        Box(
            Modifier.fillMaxSize()
                .pointerInput(pages) {
                    detectTapGestures { pos ->
                        when {
                            pos.x < size.width * 0.25f -> onTapEdge(false)
                            pos.x > size.width * 0.75f -> onTapEdge(true)
                        }
                    }
                }
                .pointerInput(pages, index, view, page) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var moved = Offset.Zero
                        var scrolling: Boolean? = null // decided once a single finger passes the touch slop
                        while (true) {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.filter { it.pressed }
                            if (fingers.isEmpty()) break
                            // Stylus marks and page swipes consume their events first.
                            if (fingers.any { it.isConsumed }) continue
                            if (fingers.size >= 2) {
                                val newScale = (scale * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                                val centroid = event.calculateCentroid()
                                offset = clamp((offset - centroid) * (newScale / scale) + centroid + event.calculatePan(), newScale)
                                scale = newScale
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            val move = fingers[0].positionChange()
                            if (move == Offset.Zero) continue
                            if (scale > 1f) {
                                // Zoomed in: one finger moves around the page in any direction.
                                offset = clamp(offset + move, scale)
                                fingers[0].consume()
                            } else if (page.height > view.height) {
                                // A page taller than the screen: mostly-vertical drags scroll it,
                                // sideways drags are left to the pager to turn the page.
                                if (scrolling == null) {
                                    moved += move
                                    if (moved.getDistance() > viewConfiguration.touchSlop) {
                                        scrolling = abs(moved.y) > abs(moved.x)
                                    }
                                }
                                if (scrolling == true) {
                                    offset = clamp(offset + Offset(0f, move.y), scale)
                                    fingers[0].consume()
                                }
                            }
                        }
                        renderZoom = scale.coerceAtMost(MAX_RENDER_ZOOM)
                    }
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            PageContent(
                pages, index, c, notes, pen, renderZoom, onDrawingChange,
                // Exact page size, even when taller than the screen, placed at [base].
                Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        Constraints.fixed(page.width.roundToInt(), page.height.roundToInt())
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(base.x.roundToInt(), base.y.roundToInt())
                    }
                },
            )
        }
    }
}

/** The rendered page with its marks on top, filling [modifier]'s size. */
@Composable
private fun PageContent(
    pages: PdfPages,
    index: Int,
    crop: Crop,
    notes: SongNotes,
    pen: PenState,
    renderZoom: Float,
    onDrawingChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    var bitmap by remember(pages, index) { mutableStateOf<ImageBitmap?>(null) }
    BoxWithConstraints(modifier.clipToBounds().background(Color.White)) {
        val widthPx = constraints.maxWidth
        LaunchedEffect(pages, index, widthPx, crop, renderZoom) {
            bitmap = pages.render(index, (widthPx * renderZoom).toInt(), crop)?.asImageBitmap()
        }
        bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        AnnotationLayer(notes, index, crop, pen, onDrawingChange)
    }
}

/**
 * Draws and edits the marks of one page. Marks are stored relative to the whole page, while
 * this layer shows only the [crop] part of it, so they stay put if the trimming ever changes.
 */
@Composable
private fun AnnotationLayer(notes: SongNotes, page: Int, crop: Crop, pen: PenState, onDrawingChange: (Boolean) -> Unit) {
    val live = remember { mutableStateListOf<Offset>() }
    var liveStyle by remember { mutableStateOf(Tool.PEN to Color.Black) }
    val eraserPx = with(LocalDensity.current) { EraserRadius.toPx() }
    // Size of the whole page in this layer's pixels, and where the visible part starts on it.
    fun pageSize(size: Size) = Size(size.width / crop.width, size.height / crop.height)
    fun origin(full: Size) = Offset(crop.left * full.width, crop.top * full.height)
    Box(
        Modifier.fillMaxSize()
            .drawWithCache {
                val full = pageSize(size)
                val origin = origin(full)
                // Reading the strokes here rebuilds the cached paths only when they change.
                val paths = notes.strokes(page).map { it to it.toPath(full, origin) }
                onDrawBehind { paths.forEach { (s, p) -> drawMark(p, Color(s.color), s.width * full.width) } }
            }
            .drawWithCache {
                val full = pageSize(size)
                onDrawBehind {
                    val (tool, color) = liveStyle
                    if (live.isNotEmpty() && tool != Tool.ERASER) {
                        val path = Path().apply {
                            moveTo(live[0].x, live[0].y)
                            live.forEach { lineTo(it.x, it.y) }
                            if (live.size == 1) lineTo(live[0].x + 0.1f, live[0].y)
                        }
                        val width = if (tool == Tool.HIGHLIGHTER) HIGHLIGHTER_WIDTH else PEN_WIDTH
                        drawMark(path, color, width * full.width)
                    }
                }
            }
            .pointerInput(notes, page, crop, pen.editing, pen.fingerDraws) {
                if (!pen.editing) return@pointerInput
                val full = pageSize(Size(size.width.toFloat(), size.height.toFloat()))
                val origin = origin(full)
                fun erase(at: Offset) = notes.erase(page, at.x + origin.x, at.y + origin.y, eraserPx, full.width, full.height)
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
                    if (tool == Tool.ERASER) erase(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.historical.forEach { live.add(it.position) }
                        live.add(change.position)
                        change.consume()
                        if (tool == Tool.ERASER) erase(change.position)
                    }
                    if (tool != Tool.ERASER) {
                        val points = FloatArray(live.size * 2).also { arr ->
                            live.forEachIndexed { i, p ->
                                arr[2 * i] = ((p.x + origin.x) / full.width).coerceIn(0f, 1f)
                                arr[2 * i + 1] = ((p.y + origin.y) / full.height).coerceIn(0f, 1f)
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

private fun Stroke.toPath(page: Size, origin: Offset) = Path().apply {
    moveTo(x(0) * page.width - origin.x, y(0) * page.height - origin.y)
    for (i in 1 until pointCount) lineTo(x(i) * page.width - origin.x, y(i) * page.height - origin.y)
    if (pointCount == 1) lineTo(x(0) * page.width - origin.x + 0.1f, y(0) * page.height - origin.y)
}

private fun DrawScope.drawMark(path: Path, color: Color, widthPx: Float) {
    drawPath(path, color, style = DrawStroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
