package com.readingtable.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.view.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

// Documents the reader can show (PDF via PdfRenderer, images via BitmapFactory).
interface ReaderDoc {
    // height / width of every page
    val aspects: FloatArray
    suspend fun render(index: Int, widthPx: Int): Bitmap?
    fun close()
}

class PdfReaderDoc private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    override val aspects: FloatArray
) : ReaderDoc {
    private val mutex = Mutex()

    @Volatile
    private var closed = false

    override suspend fun render(index: Int, widthPx: Int): Bitmap? {
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed || index < 0 || index >= aspects.size) {
                    null
                } else {
                    try {
                        val page = renderer.openPage(index)
                        try {
                            val width = widthPx.coerceAtLeast(1)
                            val height = (width * page.height / page.width.toFloat()).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        } finally {
                            page.close()
                        }
                    } catch (e: Throwable) {
                        null
                    }
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                try { renderer.close() } catch (e: Throwable) { }
                try { descriptor.close() } catch (e: Throwable) { }
            }
        }
    }

    companion object {
        suspend fun open(file: File): ReaderDoc? {
            return withContext(Dispatchers.IO) {
                var descriptor: ParcelFileDescriptor? = null
                var renderer: PdfRenderer? = null
                try {
                    val opened = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    descriptor = opened
                    val pdf = PdfRenderer(opened)
                    renderer = pdf
                    val count = pdf.pageCount
                    val aspects = FloatArray(count)
                    for (i in 0 until count) {
                        val page = pdf.openPage(i)
                        aspects[i] = page.height.toFloat() / page.width.toFloat()
                        page.close()
                    }
                    PdfReaderDoc(opened, pdf, aspects)
                } catch (e: Throwable) {
                    try { renderer?.close() } catch (x: Throwable) { }
                    try { descriptor?.close() } catch (x: Throwable) { }
                    null
                }
            }
        }
    }
}

class ImageReaderDoc private constructor(
    private val file: File,
    private val rotation: Int,
    override val aspects: FloatArray
) : ReaderDoc {

    override suspend fun render(index: Int, widthPx: Int): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val sourceWidth = if (rotation == 90 || rotation == 270) bounds.outHeight else bounds.outWidth
                var sample = 1
                while (sourceWidth / (sample * 2) >= widthPx) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = BitmapFactory.decodeFile(file.absolutePath, options)
                if (decoded == null) {
                    null
                } else if (rotation == 0) {
                    decoded
                } else {
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                }
            } catch (e: Throwable) {
                null
            }
        }
    }

    override fun close() {}

    companion object {
        suspend fun open(file: File): ReaderDoc? {
            return withContext(Dispatchers.IO) {
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        null
                    } else {
                        val orientation = ExifInterface(file.absolutePath).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                        val rotation = when (orientation) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270
                            else -> 0
                        }
                        val width = if (rotation == 90 || rotation == 270) bounds.outHeight else bounds.outWidth
                        val height = if (rotation == 90 || rotation == 270) bounds.outWidth else bounds.outHeight
                        ImageReaderDoc(file, rotation, floatArrayOf(height.toFloat() / width.toFloat()))
                    }
                } catch (e: Throwable) {
                    null
                }
            }
        }
    }
}

suspend fun openReaderDoc(file: File, kind: String): ReaderDoc? {
    return if (kind == "pdf") PdfReaderDoc.open(file) else ImageReaderDoc.open(file)
}

// Reader themes
enum class ReaderTheme(val label: String, val background: Color, val filter: ColorFilter?) {
    Paper("Paper", Color(0xFFE6E3DA), null),
    Sepia(
        "Sepia",
        Color(0xFFD8C8A4),
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    ),
    Night(
        "Night",
        Color(0xFF0C0F0D),
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    )
}

private const val READER_PREFS = "reading_table_prefs"
private const val KEY_READER_THEME = "reader_theme"

// If the page turn looks wrong (the page swells toward you instead of folding away), change this to -1f.
private const val FLIP_SIGN = 1f

private fun findActivity(context: Context): Activity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

// Reader screen
@Composable
fun ReaderScreen(vm: LibraryViewModel, resourceId: Long, startPageOverride: Int?, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(READER_PREFS, Context.MODE_PRIVATE) }
    var theme by remember {
        val saved = prefs.getString(KEY_READER_THEME, null)
        mutableStateOf(ReaderTheme.entries.firstOrNull { it.name == saved } ?: ReaderTheme.Paper)
    }
    val resource by produceState<Resource?>(null, resourceId) { value = vm.getResource(resourceId) }
    val res = resource
    var failed by remember(resourceId) { mutableStateOf(false) }
    val doc by produceState<ReaderDoc?>(null, res?.storedName) {
        val r = res
        if (r != null) {
            val opened = openReaderDoc(vm.fileFor(r), r.kind)
            if (opened == null) failed = true
            value = opened
        }
    }
    val openDoc = doc
    DisposableEffect(openDoc) { onDispose { openDoc?.close() } }
    LaunchedEffect(resourceId) { vm.markOpened(resourceId) }

    Box(modifier = Modifier.fillMaxSize().background(theme.background)) {
        if (res != null && openDoc != null) {
            HighlightHost(resourceId = res.id) {
                ReaderContent(
                    vm = vm,
                    resource = res,
                    doc = openDoc,
                    startPage = startPageOverride ?: res.lastPage,
                    theme = theme,
                    onThemeChange = { next ->
                        theme = next
                        prefs.edit().putString(KEY_READER_THEME, next.name).apply()
                    },
                    onBack = onBack
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (failed) {
                    Text("This file could not be opened.", color = if (theme == ReaderTheme.Night) Ivory else Ink, fontSize = 16.sp)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton("Go back", null, Modifier.padding(horizontal = 60.dp)) { onBack() }
                } else {
                    CircularProgressIndicator(color = Forest)
                }
            }
        }
    }
}

@Composable
private fun ReaderContent(
    vm: LibraryViewModel,
    resource: Resource,
    doc: ReaderDoc,
    startPage: Int,
    theme: ReaderTheme,
    onThemeChange: (ReaderTheme) -> Unit,
    onBack: () -> Unit
) {
    val pageCount = doc.aspects.size
    val initialPage = startPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    var showControls by remember { mutableStateOf(true) }
    var showContents by remember { mutableStateOf(false) }
    var bookMode by remember { mutableStateOf(false) }

    // Zoom state (scroll mode): screen = layout * zoom + (tx, ty).
    // settledZoom changes only when a gesture ends, so pages re-render sharply once.
    var zoom by remember { mutableStateOf(1f) }
    var settledZoom by remember { mutableStateOf(1f) }
    var tx by remember { mutableStateOf(0f) }
    var ty by remember { mutableStateOf(0f) }

    val bookmarkFlow = remember(resource.id) { vm.bookmarksFor(resource.id) }
    val chapterFlow = remember(resource.id) { vm.chaptersFor(resource.id) }
    val bookmarks by bookmarkFlow.collectAsState(initial = emptyList())
    val chapters by chapterFlow.collectAsState(initial = emptyList())
    val current by remember { derivedStateOf { if (bookMode) pagerState.currentPage else listState.firstVisibleItemIndex } }
    val isBookmarked = bookmarks.any { it.pageIndex == current }

    fun goToPage(page: Int) {
        val p = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        scope.launch { if (bookMode) pagerState.scrollToPage(p) else listState.scrollToItem(p) }
    }

    // Remember where the reader stopped.
    LaunchedEffect(resource.id) {
        snapshotFlow { current }.distinctUntilChanged().collect { page -> vm.saveLastPage(resource.id, page) }
    }

    // Full-screen reading: hide the system bars while the controls are hidden.
    val view = LocalView.current
    DisposableEffect(showControls) {
        val window = findActivity(view.context)?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (showControls) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = findActivity(view.context)?.window
            if (window != null) WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val bucket = ceil(settledZoom.toDouble()).toInt().coerceIn(1, 4)
        val renderWidth = (screenWidthPx * bucket).toInt().coerceIn(300, 2000)
        val bookRenderWidth = (screenWidthPx * 1.5f).toInt().coerceIn(300, 2000)

        // Zoom to newZoom, keeping the content under `focus` where it is.
        fun zoomTo(newZoom: Float, focus: Offset) {
            val z1 = newZoom.coerceIn(1f, 4f)
            if (z1 < 1.02f) {
                zoom = 1f
                tx = 0f
                ty = 0f
            } else {
                val ratio = z1 / zoom
                tx = (focus.x - (focus.x - tx) * ratio).coerceIn(-(z1 - 1f) * screenWidthPx, 0f)
                ty = (focus.y - (focus.y - ty) * ratio).coerceIn(-(z1 - 1f) * heightPx, 0f)
                zoom = z1
            }
        }

        // Move the zoomed view. Vertical movement past the edge scrolls the pages.
        fun panBy(dx: Float, dy: Float) {
            tx = (tx + dx).coerceIn(-(zoom - 1f) * screenWidthPx, 0f)
            val rawY = ty + dy
            val clampedY = rawY.coerceIn(-(zoom - 1f) * heightPx, 0f)
            ty = clampedY
            val overflow = rawY - clampedY
            if (overflow != 0f) listState.dispatchRawDelta(-overflow / zoom)
        }

        fun toggleBookMode() {
            val target = if (bookMode) pagerState.currentPage else listState.firstVisibleItemIndex
            zoomTo(1f, Offset.Zero)
            settledZoom = 1f
            bookMode = !bookMode
            scope.launch { if (bookMode) pagerState.scrollToPage(target) else listState.scrollToItem(target) }
        }

        if (bookMode) {
            // Book mode: one page at a time, folding like a leaf
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(screenWidthPx) {
                        detectTapGestures(
                            onTap = { offset ->
                                when {
                                    offset.x < screenWidthPx * 0.25f -> {
                                        val target = pagerState.currentPage - 1
                                        if (target >= 0) scope.launch { pagerState.animateScrollToPage(target) }
                                    }
                                    offset.x > screenWidthPx * 0.75f -> {
                                        val target = pagerState.currentPage + 1
                                        if (target < pageCount) scope.launch { pagerState.animateScrollToPage(target) }
                                    }
                                    else -> showControls = !showControls
                                }
                            }
                        )
                    }
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    // > 0: this page is leaving to the left (it folds over its left edge).
                    // < 0: this page is arriving from the right (it waits underneath).
                    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val folded = pageOffset.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (pageOffset > 0f) 1f else 0f)
                            .graphicsLayer {
                                if (pageOffset > 0f) {
                                    cameraDistance = 14f * density.density
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    translationX = pageOffset * size.width
                                    rotationY = FLIP_SIGN * folded * 90f
                                }
                            }
                    ) {
                        BookPage(
                            doc = doc,
                            index = page,
                            renderWidth = bookRenderWidth,
                            aspect = doc.aspects[page],
                            theme = theme,
                            shade = folded * 0.35f,
                            topPad = topInset + 56.dp,
                            bottomPad = bottomInset + 96.dp
                        )
                    }
                }
            }
        } else {
            // Scroll mode: continuous pages with focal-point zoom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(screenWidthPx, heightPx) {
                        // Pinch with two fingers; drag with one finger only while zoomed.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.count { it.pressed }
                                if (pressed >= 2 || (pressed == 1 && zoom > 1.01f)) {
                                    val zoomChange = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (pressed >= 2 && zoomChange != 1f) zoomTo(zoom * zoomChange, centroid)
                                    if (pan != Offset.Zero) panBy(pan.x, pan.y)
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                            settledZoom = zoom
                        }
                    }
                    .pointerInput(screenWidthPx, heightPx) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                if (zoom > 1.01f) zoomTo(1f, offset) else zoomTo(2.5f, offset)
                                settledZoom = zoom
                            },
                            onTap = { showControls = !showControls }
                        )
                    }
            ) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = zoom <= 1.01f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = zoom
                            scaleY = zoom
                            translationX = tx
                            translationY = ty
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = topInset + 64.dp, bottom = bottomInset + 112.dp)
                ) {
                    items(pageCount) { index ->
                        ReaderPage(doc = doc, index = index, renderWidth = renderWidth, aspect = doc.aspects[index], theme = theme)
                    }
                }
            }
        }

        if (showControls) {
            // Top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xE6102018), Color(0x00102018))))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderButton(AppIconKind.Back) { onBack() }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        resource.name,
                        color = Ivory,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Page ${current + 1} of $pageCount", color = Ivory.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                HeaderButton(AppIconKind.Books, filled = bookMode) { toggleBookMode() }
                Spacer(Modifier.width(8.dp))
                HeaderButton(AppIconKind.Bookmark, filled = isBookmarked) { vm.toggleBookmark(resource.id, current) }
                Spacer(Modifier.width(8.dp))
                HeaderButton(AppIconKind.List) { showContents = true }
                Spacer(Modifier.width(8.dp))
                HeaderButton(AppIconKind.Moon) {
                    val all = ReaderTheme.entries
                    onThemeChange(all[(theme.ordinal + 1) % all.size])
                }
            }

            // Bottom bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0x00102018), Color(0xE6102018))))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (pageCount > 1) {
                    Slider(
                        value = current.toFloat().coerceIn(0f, (pageCount - 1).toFloat()),
                        onValueChange = { value -> goToPage(value.roundToInt()) },
                        valueRange = 0f..(pageCount - 1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Sage,
                            activeTrackColor = Sage,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (bookMode) {
                        Text("Swipe or tap the edges to turn pages", color = Ivory.copy(alpha = 0.8f), fontSize = 13.sp)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HeaderButton(AppIconKind.Minus) {
                                zoomTo(zoom - 0.5f, Offset(screenWidthPx / 2f, heightPx / 2f))
                                settledZoom = zoom
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("${(zoom * 100).roundToInt()}%", color = Ivory, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(10.dp))
                            HeaderButton(AppIconKind.Add) {
                                zoomTo(zoom + 0.5f, Offset(screenWidthPx / 2f, heightPx / 2f))
                                settledZoom = zoom
                            }
                        }
                    }
                    Text(theme.label, color = Ivory.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
        }
    }

    if (showContents) {
        ContentsDialog(
            pageCount = pageCount,
            currentPage = current,
            chapters = chapters,
            bookmarks = bookmarks,
            onJump = { page ->
                goToPage(page)
                showContents = false
            },
            onAddChapter = { title, page -> vm.addChapter(resource.id, title, page) },
            onDeleteChapter = { vm.deleteChapter(it) },
            onDeleteBookmark = { vm.deleteBookmark(it) },
            onDismiss = { showContents = false }
        )
    }
}

@Composable
private fun ReaderPage(doc: ReaderDoc, index: Int, renderWidth: Int, aspect: Float, theme: ReaderTheme) {
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(index, renderWidth) {
        val rendered = doc.render(index, renderWidth)
        if (rendered != null) bitmap = rendered
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f / aspect.coerceAtLeast(0.1f))
            .background(Color.White.copy(alpha = 0.06f))
    ) {
        val shown = bitmap
        if (shown != null) {
            Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = "Page ${index + 1}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                colorFilter = theme.filter
            )
        }
        PageAnnotations(index)
    }
}

// One whole page, fitted inside the screen (book mode).
@Composable
private fun BookPage(
    doc: ReaderDoc,
    index: Int,
    renderWidth: Int,
    aspect: Float,
    theme: ReaderTheme,
    shade: Float,
    topPad: Dp,
    bottomPad: Dp
) {
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(index, renderWidth) {
        val rendered = doc.render(index, renderWidth)
        if (rendered != null) bitmap = rendered
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = topPad, bottom = bottomPad),
        contentAlignment = Alignment.Center
    ) {
        val ratio = aspect.coerceAtLeast(0.1f)
        val pageWidth: Dp = if (maxWidth * ratio <= maxHeight) maxWidth else maxHeight / ratio
        Box(modifier = Modifier.width(pageWidth).height(pageWidth * ratio).background(Color.White.copy(alpha = 0.06f))) {
            val shown = bitmap
            if (shown != null) {
                Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = "Page ${index + 1}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = theme.filter
                )
            }
            PageAnnotations(index)
            if (shade > 0f) Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade)))
        }
    }
}

// Chapters (page-range metadata) and bookmarks
@Composable
private fun ContentsDialog(
    pageCount: Int,
    currentPage: Int,
    chapters: List<Chapter>,
    bookmarks: List<Bookmark>,
    onJump: (Int) -> Unit,
    onAddChapter: (String, Int) -> Unit,
    onDeleteChapter: (Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var pageText by remember { mutableStateOf((currentPage + 1).toString()) }
    val pageNumber = pageText.toIntOrNull()
    val canAdd = title.trim().isNotEmpty() && pageNumber != null && pageNumber in 1..pageCount

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {
            Text("Contents", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            SectionLabel("CHAPTERS")
            if (chapters.isEmpty()) {
                Text("No chapters yet. Chapters are labels for page ranges; the file is never split.", color = Muted, fontSize = 13.sp)
            }
            chapters.forEach { chapter ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onJump(chapter.startPage) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chapter.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("Starts on page ${chapter.startPage + 1}", color = Muted, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).clickable { onDeleteChapter(chapter.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(AppIconKind.Close, Muted, Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldBox(title, { if (it.length <= 60) title = it }, "New chapter title")
            Spacer(Modifier.height(8.dp))
            FieldBox(
                value = pageText,
                onValueChange = { if (it.length <= 5) pageText = it.filter { c -> c.isDigit() } },
                placeholder = "Start page (1 to $pageCount)",
                keyboardType = KeyboardType.Number
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Add chapter", AppIconKind.Add) {
                if (canAdd && pageNumber != null) {
                    onAddChapter(title.trim(), pageNumber - 1)
                    title = ""
                }
            }
            Spacer(Modifier.height(20.dp))
            SectionLabel("BOOKMARKS")
            if (bookmarks.isEmpty()) {
                Text("No bookmarks yet. Tap the bookmark button while reading.", color = Muted, fontSize = 13.sp)
            }
            bookmarks.forEach { bookmark ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onJump(bookmark.pageIndex) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Page ${bookmark.pageIndex + 1}", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    Box(
                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).clickable { onDeleteBookmark(bookmark.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(AppIconKind.Close, Muted, Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}