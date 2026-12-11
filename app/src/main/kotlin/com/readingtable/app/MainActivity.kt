package com.readingtable.app

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.delay
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Palette (declared exactly once)
// ---------------------------------------------------------------------------
val Forest = Color(0xFF286B49)
val DeepForest = Color(0xFF1B4D35)
val Emerald = Color(0xFF3C8B62)
val Sage = Color(0xFFB8D9BE)
val Bronze = Color(0xFFB28A53)
val Ivory = Color(0xFFF7F3E9)
val Ink = Color(0xFF26332C)
val Muted = Color(0xFF858A83)

val DarkBackground = Color(0xFF111A15)
val DarkSurface = Color(0xFF1B2820)
val DarkText = Color(0xFFEDEAE0)

val GreenHeader = Brush.verticalGradient(listOf(Color(0xFF22603F), Color(0xFF15412C)))
val BronzeHeader = Brush.verticalGradient(listOf(Color(0xFFC48F44), Color(0xFF94662A)))

private const val PREFS_NAME = "reading_table_prefs"
private const val KEY_DARK_MODE = "dark_mode"

val LocalDark = compositionLocalOf { false }

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: the app draws behind the status and navigation bars.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        setContent {
            ReadingTableApp()
        }
    }
}

// ---------------------------------------------------------------------------
// Root
// ---------------------------------------------------------------------------
@Composable
fun ReadingTableApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    val vm: LibraryViewModel = viewModel()
    val subjects by vm.subjects.collectAsState()
    val recent by vm.recent.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()

    var showCreateSubject by rememberSaveable { mutableStateOf(false) }
    var selectedPage by rememberSaveable { mutableStateOf(0) }
    // Screens opened on top of the tabs, e.g. "subject:3|collection:7|reader:12:4"
    var routeStack by rememberSaveable { mutableStateOf("") }
    var darkMode by remember { mutableStateOf(prefs.getBoolean(KEY_DARK_MODE, false)) }

    val routes = routeStack.split("|").filter { it.isNotEmpty() }
    val topRoute = routes.lastOrNull()
    val inReader = topRoute != null && topRoute.startsWith("reader")

    fun push(route: String) {
        routeStack = if (routeStack.isEmpty()) route else "$routeStack|$route"
    }

    fun pop() {
        routeStack = routes.dropLast(1).joinToString("|")
    }

    fun hint(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    BackHandler(enabled = routes.isNotEmpty()) { pop() }

    val view = LocalView.current
    SideEffect {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        val activity = ctx as? Activity
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, view)
            // Headers are dark green, so status bar icons stay light.
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = !darkMode
        }
    }

    val colors = if (darkMode) {
        darkColorScheme(
            primary = Emerald,
            onPrimary = Color.White,
            secondary = Bronze,
            background = DarkBackground,
            onBackground = DarkText,
            surface = DarkSurface,
            onSurface = DarkText
        )
    } else {
        lightColorScheme(
            primary = Forest,
            onPrimary = Color.White,
            secondary = Bronze,
            background = Ivory,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink
        )
    }

    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalDark provides darkMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (topRoute == null) {
                    when (selectedPage) {
                        0 -> HomePage(
                            subjects = subjects,
                            recent = recent,
                            onNavigate = { selectedPage = it },
                            onCreateSubject = { showCreateSubject = true },
                            onOpenSubject = { push("subject:$it") },
                            onOpenReader = { push("reader:$it") },
                            onImportHint = {
                                hint("Open a collection in your Library, then tap Import files.")
                                selectedPage = 1
                            },
                            onScanHint = { hint("Scanning is planned for a later version.") }
                        )
                        1 -> LibraryPage(
                            vm = vm,
                            subjects = subjects,
                            onCreateSubject = { showCreateSubject = true },
                            onOpenSubject = { push("subject:$it") },
                            onOpenCollection = { push("collection:$it") },
                            onOpenReader = { id, page -> push("reader:$id:$page") }
                        )
                        2 -> SavedPage(
                            bookmarks = bookmarks,
                            onNavigate = { selectedPage = it },
                            onOpenBookmark = { push("reader:${it.resourceId}:${it.pageIndex}") }
                        )
                        else -> SettingsPage(
                            darkMode = darkMode,
                            onDarkModeChange = { enabled ->
                                darkMode = enabled
                                prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
                            },
                            onOpenTrash = { push("trash") }
                        )
                    }
                } else {
                    key(topRoute) {
                        val parts = topRoute.split(":")
                        val id = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                        when (parts[0]) {
                            "subject" -> SubjectScreen(
                                vm = vm,
                                subjectId = id,
                                onBack = { pop() },
                                onOpenCollection = { push("collection:$it") }
                            )
                            "collection" -> CollectionScreen(
                                vm = vm,
                                collectionId = id,
                                onBack = { pop() },
                                onOpenReader = { push("reader:$it") }
                            )
                            "reader" -> ReaderScreen(
                                vm = vm,
                                resourceId = id,
                                startPageOverride = parts.getOrNull(2)?.toIntOrNull(),
                                onBack = { pop() }
                            )
                            "trash" -> TrashScreen(vm = vm, onBack = { pop() })
                        }
                    }
                }

                if (!inReader) {
                    BottomNavigation(
                        selected = selectedPage,
                        onSelect = {
                            routeStack = ""
                            selectedPage = it
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                if (showCreateSubject) {
                    CreateSubjectDialog(
                        existingNames = (subjects ?: emptyList()).map { it.name },
                        onDismiss = { showCreateSubject = false },
                        onCreate = { name, colorIndex ->
                            vm.createSubject(name, colorIndex)
                            showCreateSubject = false
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Glass surface (translucent fill + light edge + soft shadow).
// This is NOT true backdrop blur.
// ---------------------------------------------------------------------------
@Composable
fun Modifier.glass(
    shape: Shape,
    top: Float = 0.92f,
    bottom: Float = 0.66f,
    elevation: Int = 6
): Modifier {
    val dark = LocalDark.current
    val fill = if (dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = top * 0.17f), Color.White.copy(alpha = bottom * 0.08f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = top), Color.White.copy(alpha = bottom))
        )
    }
    val edge = if (dark) {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.05f))
        )
    } else {
        Brush.linearGradient(
            listOf(Color.White, Sage.copy(alpha = 0.55f))
        )
    }
    return this
        .shadow(
            elevation = elevation.dp,
            shape = shape,
            ambientColor = Forest.copy(alpha = 0.25f),
            spotColor = Forest.copy(alpha = 0.25f)
        )
        .clip(shape)
        .background(fill)
        .border(1.dp, edge, shape)
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------
private val WaveShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height * 0.80f)
    cubicTo(
        size.width * 0.72f, size.height * 1.0f,
        size.width * 0.36f, size.height * 0.64f,
        0f, size.height * 0.88f
    )
    close()
}

private fun DrawScope.leaf(cx: Float, cy: Float, len: Float, deg: Float, color: Color) {
    rotate(deg, Offset(cx, cy)) {
        val p = Path().apply {
            moveTo(cx, cy)
            cubicTo(cx + len * 0.3f, cy - len * 0.22f, cx + len * 0.7f, cy - len * 0.2f, cx + len, cy)
            cubicTo(cx + len * 0.7f, cy + len * 0.2f, cx + len * 0.3f, cy + len * 0.22f, cx, cy)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
fun WaveHeader(brush: Brush, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WaveShape)
            .background(brush)
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 26.dp)
                .size(110.dp)
        ) {
            val c = Color.White.copy(alpha = 0.14f)
            leaf(size.width * 0.35f, size.height * 0.95f, size.width * 0.8f, -70f, c)
            leaf(size.width * 0.35f, size.height * 0.95f, size.width * 0.65f, -20f, c)
            leaf(size.width * 0.35f, size.height * 0.95f, size.width * 0.5f, -115f, c)
        }
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 46.dp)
        ) {
            content()
        }
    }
}

@Composable
fun HeaderTitle(
    icon: AppIconKind,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, Ivory, Modifier.size(42.dp), filled = true)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Ivory,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp
            )
            Text(subtitle, color = Ivory.copy(alpha = 0.8f), fontSize = 13.sp)
        }
        trailing()
    }
}

@Composable
fun HeaderButton(kind: AppIconKind, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(kind, Ivory, Modifier.size(20.dp), filled = filled)
    }
}

// ---------------------------------------------------------------------------
// Subject colours (the database stores only an index)
// ---------------------------------------------------------------------------
val subjectTints = listOf(
    Color(0xFFC4E3C8), Color(0xFFF6D9A8), Color(0xFFE3DCEB),
    Color(0xFFF8DFA0), Color(0xFFCFE3F0), Color(0xFFF2CFCB)
)

fun tintFor(index: Int): Color = subjectTints[index.mod(subjectTints.size)]

// ---------------------------------------------------------------------------
// Pages
// ---------------------------------------------------------------------------
@Composable
fun HomePage(
    subjects: List<SubjectSummary>?,
    recent: RecentResource?,
    onNavigate: (Int) -> Unit,
    onCreateSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenReader: (Long) -> Unit,
    onImportHint: () -> Unit,
    onScanHint: () -> Unit
) {
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 12 -> "Good morning!"
        hour < 18 -> "Good afternoon!"
        else -> "Good evening!"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(
                icon = AppIconKind.Library,
                title = "Reading Table",
                subtitle = "Learn  \u2022  Read  \u2022  Grow",
                trailing = {
                    HeaderButton(AppIconKind.Search) { onNavigate(1) }
                    Spacer(Modifier.width(8.dp))
                    HeaderButton(AppIconKind.Settings) { onNavigate(3) }
                }
            )
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                greeting,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text("Ready to continue your journey?", color = Muted, fontSize = 15.sp)

            Spacer(Modifier.height(18.dp))
            ContinueCard(recent = recent, onOpen = onOpenReader)

            Spacer(Modifier.height(24.dp))
            SectionLabel("QUICK ACTIONS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAction("New\nSubject", AppIconKind.Add, Modifier.weight(1f), onCreateSubject)
                QuickAction("Scan\nNotes", AppIconKind.Scan, Modifier.weight(1f), onScanHint)
                QuickAction("Import\nPDF", AppIconKind.Cloud, Modifier.weight(1f), onImportHint)
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("MY SUBJECTS")
            when {
                subjects == null -> Unit
                subjects.isEmpty() -> EmptyCard(
                    title = "No subjects yet",
                    text = "Tap New Subject to create your first one."
                )
                else -> subjects.take(3).forEach { subject ->
                    SubjectRow(subject, onClick = { onOpenSubject(subject.id) })
                    Spacer(Modifier.height(10.dp))
                }
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
fun EmptyCard(title: String, text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Text(
            title,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(text, color = Muted, fontSize = 14.sp)
    }
}

@Composable
fun ContinueCard(recent: RecentResource?, onOpen: (Long) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(22.dp))
            .then(if (recent != null) Modifier.clickable { onOpen(recent.id) } else Modifier)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Forest)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                "CONTINUE READING",
                color = Ivory,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        if (recent == null) {
            Text(
                "Nothing opened yet",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Import a PDF or image into a collection and open it. It will appear here.",
                color = Muted,
                fontSize = 14.sp
            )
        } else {
            val fraction = ((recent.lastPage + 1).toFloat() / recent.pageCount.coerceAtLeast(1))
                .coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(60.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepForest),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(AppIconKind.Library, Sage, Modifier.size(30.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        recent.name,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "${recent.subjectName}  \u2022  ${recent.collectionName}",
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Muted
                    )
                    Text(
                        "Page ${recent.lastPage + 1} of ${recent.pageCount}",
                        fontSize = 12.sp,
                        color = Muted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Sage.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(AppIconKind.Chevron, DeepForest, Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Sage.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Forest)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "${(fraction * 100).toInt()}%",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun QuickAction(
    label: String,
    icon: AppIconKind,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .glass(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(icon, if (LocalDark.current) Emerald else DeepForest, Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SubjectRow(
    subject: SubjectSummary,
    onClick: () -> Unit,
    menu: List<MenuAction> = emptyList()
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(tintFor(subject.colorIndex)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                subject.name.take(1).uppercase(),
                color = DeepForest,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                subject.name,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "${countText(subject.collectionCount, "collection")}  \u2022  ${countText(subject.resourceCount, "resource")}",
                color = Muted,
                fontSize = 12.sp
            )
        }
        if (menu.isNotEmpty()) {
            RowMenu(menu)
        } else {
            AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
        }
    }
}

@Composable
fun LibraryPage(
    vm: LibraryViewModel,
    subjects: List<SubjectSummary>?,
    onCreateSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenCollection: (Long) -> Unit,
    onOpenReader: (Long, Int) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var renaming by remember { mutableStateOf<SubjectSummary?>(null) }
    var deleting by remember { mutableStateOf<SubjectSummary?>(null) }
    var hits by remember { mutableStateOf<SearchResults?>(null) }

    val all = subjects ?: emptyList()
    val q = query.trim()

    LaunchedEffect(q) {
        if (q.isEmpty()) {
            hits = null
        } else {
            delay(200)
            hits = vm.search(q)
        }
    }

    val matchingSubjects = if (q.isEmpty()) all else all.filter { it.name.contains(q, ignoreCase = true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(AppIconKind.Books, "My Library", "Your knowledge hub")
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .glass(RoundedCornerShape(26.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(AppIconKind.Search, Muted, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(Forest),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text("Search subjects, collections, files...", color = Muted, fontSize = 15.sp)
                                }
                                inner()
                            }
                        }
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .glass(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(AppIconKind.Filter, MaterialTheme.colorScheme.onSurface, Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(20.dp))

            if (q.isEmpty()) {
                Text(
                    "All Subjects",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                when {
                    subjects == null -> Unit
                    all.isEmpty() -> EmptyCard(
                        title = "Your library is empty",
                        text = "Create your first subject to start organising your material."
                    )
                    else -> all.forEach { subject ->
                        SubjectRow(
                            subject = subject,
                            onClick = { onOpenSubject(subject.id) },
                            menu = listOf(
                                MenuAction("Rename") { renaming = subject },
                                MenuAction("Move up") { vm.moveSubject(subject.id, -1) },
                                MenuAction("Move down") { vm.moveSubject(subject.id, 1) },
                                MenuAction("Move to Trash") { deleting = subject }
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Create a subject", AppIconKind.Add) { onCreateSubject() }
            } else {
                val found = hits
                if (matchingSubjects.isNotEmpty()) {
                    SectionLabel("SUBJECTS")
                    matchingSubjects.forEach { subject ->
                        SubjectRow(subject, onClick = { onOpenSubject(subject.id) })
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (found != null) {
                    if (found.collections.isNotEmpty()) {
                        SectionLabel("COLLECTIONS")
                        found.collections.forEach { hit ->
                            ListRow(hit.title, hit.subtitle, AppIconKind.Books, tintFor(0), { onOpenCollection(hit.id) })
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (found.resources.isNotEmpty()) {
                        SectionLabel("FILES")
                        found.resources.forEach { hit ->
                            ListRow(hit.title, hit.subtitle, AppIconKind.Document, tintFor(1), { onOpenReader(hit.id, 0) })
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (found.chapters.isNotEmpty()) {
                        SectionLabel("CHAPTERS")
                        found.chapters.forEach { hit ->
                            ListRow(
                                hit.title,
                                hit.subtitle + "  \u2022  page " + (hit.page + 1),
                                AppIconKind.List,
                                tintFor(2),
                                { onOpenReader(hit.id, hit.page) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (matchingSubjects.isEmpty() && found.isEmpty) {
                        Text("Nothing matches your search.", color = Muted, fontSize = 14.sp)
                    }
                }
            }
            Spacer(Modifier.height(130.dp))
        }
    }

    val renameTarget = renaming
    if (renameTarget != null) {
        TextInputDialog(
            title = "Rename subject",
            subtitle = null,
            initial = renameTarget.name,
            placeholder = "Subject name",
            confirmText = "Save",
            takenNames = all.filter { it.id != renameTarget.id }.map { it.name },
            onDismiss = { renaming = null },
            onConfirm = { name ->
                vm.renameSubject(renameTarget.id, name)
                renaming = null
            }
        )
    }
    val deleteTarget = deleting
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "Move to Trash?",
            message = "\"${deleteTarget.name}\" and everything inside it will move to the Trash. You can restore it from Settings.",
            confirmText = "Move to Trash",
            onDismiss = { deleting = null },
            onConfirm = {
                vm.trashSubject(deleteTarget.id)
                deleting = null
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Create subject dialog
// ---------------------------------------------------------------------------
@Composable
fun CreateSubjectDialog(
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String, Int) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var colorIndex by rememberSaveable { mutableStateOf(0) }
    val cleanName = name.trim()
    val isDuplicate = cleanName.isNotEmpty() &&
        existingNames.any { it.trim().equals(cleanName, ignoreCase = true) }
    val canCreate = cleanName.isNotEmpty() && !isDuplicate
    val selectedRing = if (LocalDark.current) Emerald else DeepForest

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(22.dp)
        ) {
            Text(
                "New subject",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text("Give it a name and a colour.", color = Muted, fontSize = 14.sp)

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Sage.copy(alpha = 0.25f))
                    .border(1.dp, Sage.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp
                    ),
                    cursorBrush = SolidColor(Forest),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (name.isEmpty()) {
                                Text("e.g. Physics", color = Muted, fontSize = 16.sp)
                            }
                            inner()
                        }
                    }
                )
            }

            if (isDuplicate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "A subject with this name already exists.",
                    color = if (LocalDark.current) Color(0xFFF2B8B5) else Color(0xFFB3261E),
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel("COLOUR")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                subjectTints.forEachIndexed { index, tint ->
                    val selected = index == colorIndex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tint)
                            .border(
                                if (selected) 3.dp else 1.dp,
                                if (selected) selectedRing else Color.Black.copy(alpha = 0.08f),
                                CircleShape
                            )
                            .clickable { colorIndex = index }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Cancel",
                    color = Muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (canCreate) Brush.verticalGradient(listOf(Forest, DeepForest))
                            else Brush.verticalGradient(listOf(Sage.copy(alpha = 0.5f), Sage.copy(alpha = 0.5f)))
                        )
                        .clickable(enabled = canCreate) { onCreate(name.trim(), colorIndex) }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text("Create", color = Ivory, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
fun SavedPage(
    bookmarks: List<BookmarkItem>?,
    onNavigate: (Int) -> Unit,
    onOpenBookmark: (BookmarkItem) -> Unit
) {
    val items = bookmarks ?: emptyList()
    if (items.isEmpty()) {
        SavedEmptyState(onNavigate)
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            WaveHeader(BronzeHeader) {
                HeaderTitle(AppIconKind.Bookmark, "Saved", "Your bookmarks and notes")
            }
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                items.forEach { item ->
                    ListRow(
                        title = item.resourceName,
                        subtitle = "Page ${item.pageIndex + 1}",
                        icon = AppIconKind.Bookmark,
                        tint = tintFor(3),
                        onClick = { onOpenBookmark(item) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(130.dp))
            }
        }
    }
}

@Composable
private fun SavedEmptyState(onNavigate: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        WaveHeader(BronzeHeader) {
            HeaderTitle(AppIconKind.Bookmark, "Saved", "Your bookmarks and notes")
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(width = 190.dp, height = 120.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    DeepForest,
                    topLeft = Offset(w * 0.04f, h * 0.22f),
                    size = Size(w * 0.92f, h * 0.74f),
                    cornerRadius = CornerRadius(w * 0.05f)
                )
                val left = Path().apply {
                    moveTo(w * 0.1f, h * 0.12f); lineTo(w * 0.5f, h * 0.26f)
                    lineTo(w * 0.5f, h * 0.86f); lineTo(w * 0.1f, h * 0.72f); close()
                }
                val right = Path().apply {
                    moveTo(w * 0.9f, h * 0.12f); lineTo(w * 0.5f, h * 0.26f)
                    lineTo(w * 0.5f, h * 0.86f); lineTo(w * 0.9f, h * 0.72f); close()
                }
                drawPath(left, Sage)
                drawPath(right, Color(0xFFD6EAD7))
                drawCircle(Bronze, radius = w * 0.018f, center = Offset(w * 0.06f, h * 0.1f))
                drawCircle(Bronze, radius = w * 0.025f, center = Offset(w * 0.94f, h * 0.02f))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Nothing saved yet",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Your bookmarked pages\nwill appear here.",
                color = Muted,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Forest, DeepForest)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                    .clickable { onNavigate(1) }
                    .padding(horizontal = 28.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Explore Library", color = Ivory, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                AppIcon(AppIconKind.Chevron, Ivory, Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun SettingsPage(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onOpenTrash: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(AppIconKind.Settings, "Settings", "Make Reading Table yours")
        }
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsRow(
                icon = AppIconKind.Moon,
                title = "Dark Theme",
                subtitle = "Switch between light and dark mode"
            ) {
                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Forest,
                        checkedThumbColor = Color.White
                    )
                )
            }
            SettingsRow(
                icon = AppIconKind.Trash,
                title = "Trash",
                subtitle = "Restore or permanently delete items",
                onClick = onOpenTrash
            ) {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            SettingsRow(AppIconKind.Bell, "Notifications", "Not available yet") {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            SettingsRow(AppIconKind.Cloud, "Backup & Sync", "Planned for a later version") {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            SettingsRow(AppIconKind.Info, "About App", "Version 0.1.0  \u2022  Reading Table") {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
fun SettingsRow(
    icon: AppIconKind,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, MaterialTheme.colorScheme.onSurface, Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        trailing()
    }
}

// ---------------------------------------------------------------------------
// Floating glass bottom navigation
// ---------------------------------------------------------------------------
@Composable
fun BottomNavigation(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val dark = LocalDark.current
    val items: List<Pair<String, AppIconKind>> = listOf(
        Pair("Home", AppIconKind.Home),
        Pair("Library", AppIconKind.Library),
        Pair("Saved", AppIconKind.Saved),
        Pair("Settings", AppIconKind.Settings)
    )
    val activeColor = if (dark) Emerald else DeepForest

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(30.dp), top = 0.78f, bottom = 0.5f, elevation = 14)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val tint = if (active) activeColor else Muted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (active) Forest.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(top = 8.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppIcon(item.second, tint, Modifier.size(24.dp), filled = active)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.first,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) tint else Color.Transparent)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Drawn icons (no icon library dependency needed)
// ---------------------------------------------------------------------------
enum class AppIconKind {
    Add, Scan, Cloud, Home, Library, Books, Saved, Bookmark, Settings,
    Search, Filter, Moon, Bell, Info, Chevron,
    Back, More, Trash, Up, Down, Minus, Close, List, Document, Photo
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        val line = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun seg(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, Offset(w * x1, h * y1), Offset(w * x2, h * y2), strokeWidth = sw, cap = StrokeCap.Round)
        }

        fun shape(p: Path) {
            if (filled) drawPath(p, tint.copy(alpha = 0.3f))
            drawPath(p, tint, style = line)
        }

        when (kind) {
            AppIconKind.Add -> {
                seg(0.2f, 0.5f, 0.8f, 0.5f)
                seg(0.5f, 0.2f, 0.5f, 0.8f)
            }
            AppIconKind.Scan -> {
                val p = Path().apply {
                    moveTo(w * 0.2f, h * 0.36f); lineTo(w * 0.2f, h * 0.2f); lineTo(w * 0.36f, h * 0.2f)
                    moveTo(w * 0.64f, h * 0.2f); lineTo(w * 0.8f, h * 0.2f); lineTo(w * 0.8f, h * 0.36f)
                    moveTo(w * 0.8f, h * 0.64f); lineTo(w * 0.8f, h * 0.8f); lineTo(w * 0.64f, h * 0.8f)
                    moveTo(w * 0.36f, h * 0.8f); lineTo(w * 0.2f, h * 0.8f); lineTo(w * 0.2f, h * 0.64f)
                }
                drawPath(p, tint, style = line)
                seg(0.32f, 0.5f, 0.68f, 0.5f)
            }
            AppIconKind.Cloud -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.76f)
                    cubicTo(w * 0.06f, h * 0.76f, w * 0.06f, h * 0.46f, w * 0.3f, h * 0.46f)
                    cubicTo(w * 0.32f, h * 0.2f, w * 0.7f, h * 0.2f, w * 0.72f, h * 0.46f)
                    cubicTo(w * 0.95f, h * 0.46f, w * 0.95f, h * 0.76f, w * 0.72f, h * 0.76f)
                    close()
                }
                drawPath(p, tint, style = line)
                seg(0.42f, 0.6f, 0.58f, 0.6f)
                seg(0.5f, 0.52f, 0.5f, 0.68f)
            }
            AppIconKind.Home -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.48f); lineTo(w * 0.5f, h * 0.15f); lineTo(w * 0.88f, h * 0.48f)
                    moveTo(w * 0.24f, h * 0.42f); lineTo(w * 0.24f, h * 0.85f)
                    lineTo(w * 0.76f, h * 0.85f); lineTo(w * 0.76f, h * 0.42f)
                }
                if (filled) {
                    val f = Path().apply {
                        moveTo(w * 0.24f, h * 0.42f); lineTo(w * 0.5f, h * 0.2f); lineTo(w * 0.76f, h * 0.42f)
                        lineTo(w * 0.76f, h * 0.85f); lineTo(w * 0.24f, h * 0.85f); close()
                    }
                    drawPath(f, tint.copy(alpha = 0.3f))
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.Library -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.3f); lineTo(w * 0.15f, h * 0.2f); lineTo(w * 0.15f, h * 0.74f)
                    lineTo(w * 0.5f, h * 0.84f); lineTo(w * 0.85f, h * 0.74f); lineTo(w * 0.85f, h * 0.2f)
                    close()
                }
                shape(p)
                seg(0.5f, 0.3f, 0.5f, 0.84f)
            }
            AppIconKind.Books -> {
                val r = CornerRadius(w * 0.03f)
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.2f), Size(w * 0.18f, h * 0.62f), r, style = line)
                drawRoundRect(tint, Offset(w * 0.4f, h * 0.14f), Size(w * 0.18f, h * 0.68f), r, style = line)
                seg(0.68f, 0.28f, 0.86f, 0.78f)
            }
            AppIconKind.Saved -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) w * 0.4f else w * 0.17f
                    val a = -PI / 2 + i * PI / 5
                    val x = w * 0.5f + (r * cos(a)).toFloat()
                    val y = h * 0.54f + (r * sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                shape(p)
            }
            AppIconKind.Bookmark -> {
                val p = Path().apply {
                    moveTo(w * 0.27f, h * 0.12f); lineTo(w * 0.73f, h * 0.12f); lineTo(w * 0.73f, h * 0.88f)
                    lineTo(w * 0.5f, h * 0.66f); lineTo(w * 0.27f, h * 0.88f); close()
                }
                shape(p)
            }
            AppIconKind.Settings -> {
                val c = Offset(w * 0.5f, h * 0.5f)
                drawCircle(tint, radius = w * 0.3f, center = c, style = line)
                drawCircle(tint, radius = w * 0.11f, center = c, style = line)
                for (i in 0 until 8) {
                    val a = i * PI / 4
                    drawLine(
                        tint,
                        Offset(c.x + (w * 0.3f * cos(a)).toFloat(), c.y + (w * 0.3f * sin(a)).toFloat()),
                        Offset(c.x + (w * 0.43f * cos(a)).toFloat(), c.y + (w * 0.43f * sin(a)).toFloat()),
                        strokeWidth = sw * 1.4f,
                        cap = StrokeCap.Round
                    )
                }
            }
            AppIconKind.Search -> {
                drawCircle(tint, radius = w * 0.25f, center = Offset(w * 0.44f, h * 0.44f), style = line)
                seg(0.63f, 0.63f, 0.85f, 0.85f)
            }
            AppIconKind.Filter -> {
                seg(0.18f, 0.3f, 0.82f, 0.3f)
                seg(0.3f, 0.5f, 0.7f, 0.5f)
                seg(0.42f, 0.7f, 0.58f, 0.7f)
            }
            AppIconKind.Moon -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.16f)
                    cubicTo(w * 0.28f, h * 0.2f, w * 0.18f, h * 0.56f, w * 0.4f, h * 0.78f)
                    cubicTo(w * 0.56f, h * 0.92f, w * 0.82f, h * 0.84f, w * 0.86f, h * 0.62f)
                    cubicTo(w * 0.6f, h * 0.72f, w * 0.44f, h * 0.42f, w * 0.62f, h * 0.16f)
                    close()
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.Bell -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.7f)
                    cubicTo(w * 0.32f, h * 0.62f, w * 0.32f, h * 0.52f, w * 0.32f, h * 0.42f)
                    cubicTo(w * 0.32f, h * 0.14f, w * 0.68f, h * 0.14f, w * 0.68f, h * 0.42f)
                    cubicTo(w * 0.68f, h * 0.52f, w * 0.68f, h * 0.62f, w * 0.78f, h * 0.7f)
                    close()
                }
                drawPath(p, tint, style = line)
                seg(0.42f, 0.82f, 0.58f, 0.82f)
            }
            AppIconKind.Info -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = line)
                seg(0.5f, 0.46f, 0.5f, 0.7f)
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.31f))
            }
            AppIconKind.Back -> {
                seg(0.22f, 0.5f, 0.8f, 0.5f)
                val p = Path().apply {
                    moveTo(w * 0.46f, h * 0.24f); lineTo(w * 0.22f, h * 0.5f); lineTo(w * 0.46f, h * 0.76f)
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.More -> {
                drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.5f, h * 0.2f))
                drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.5f, h * 0.5f))
                drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.5f, h * 0.8f))
            }
            AppIconKind.Trash -> {
                seg(0.2f, 0.28f, 0.8f, 0.28f)
                seg(0.4f, 0.17f, 0.6f, 0.17f)
                val p = Path().apply {
                    moveTo(w * 0.27f, h * 0.28f); lineTo(w * 0.32f, h * 0.84f)
                    lineTo(w * 0.68f, h * 0.84f); lineTo(w * 0.73f, h * 0.28f)
                }
                drawPath(p, tint, style = line)
                seg(0.43f, 0.42f, 0.44f, 0.7f)
                seg(0.57f, 0.42f, 0.56f, 0.7f)
            }
            AppIconKind.Up -> {
                val p = Path().apply {
                    moveTo(w * 0.25f, h * 0.62f); lineTo(w * 0.5f, h * 0.36f); lineTo(w * 0.75f, h * 0.62f)
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.Down -> {
                val p = Path().apply {
                    moveTo(w * 0.25f, h * 0.38f); lineTo(w * 0.5f, h * 0.64f); lineTo(w * 0.75f, h * 0.38f)
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.Minus -> seg(0.2f, 0.5f, 0.8f, 0.5f)
            AppIconKind.Close -> {
                seg(0.25f, 0.25f, 0.75f, 0.75f)
                seg(0.75f, 0.25f, 0.25f, 0.75f)
            }
            AppIconKind.List -> {
                seg(0.22f, 0.3f, 0.8f, 0.3f)
                seg(0.22f, 0.5f, 0.8f, 0.5f)
                seg(0.22f, 0.7f, 0.8f, 0.7f)
            }
            AppIconKind.Document -> {
                val p = Path().apply {
                    moveTo(w * 0.25f, h * 0.15f); lineTo(w * 0.6f, h * 0.15f); lineTo(w * 0.78f, h * 0.33f)
                    lineTo(w * 0.78f, h * 0.85f); lineTo(w * 0.25f, h * 0.85f); close()
                }
                drawPath(p, tint, style = line)
                seg(0.37f, 0.55f, 0.66f, 0.55f)
                seg(0.37f, 0.7f, 0.66f, 0.7f)
            }
            AppIconKind.Photo -> {
                drawRoundRect(
                    tint,
                    Offset(w * 0.14f, h * 0.2f),
                    Size(w * 0.72f, h * 0.6f),
                    CornerRadius(w * 0.06f),
                    style = line
                )
                val p = Path().apply {
                    moveTo(w * 0.2f, h * 0.72f); lineTo(w * 0.42f, h * 0.48f); lineTo(w * 0.58f, h * 0.65f)
                    lineTo(w * 0.68f, h * 0.55f); lineTo(w * 0.82f, h * 0.72f)
                }
                drawPath(p, tint, style = line)
                drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.66f, h * 0.36f))
            }
            AppIconKind.Chevron -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.2f); lineTo(w * 0.66f, h * 0.5f); lineTo(w * 0.38f, h * 0.8f)
                }
                drawPath(p, tint, style = line)
            }
        }
    }
}
