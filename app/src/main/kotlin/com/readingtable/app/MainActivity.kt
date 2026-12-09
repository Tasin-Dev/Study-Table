
package com.readingtable.app

import android.app.Activity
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Forest = Color(0xFF286B49)
private val DeepForest = Color(0xFF1B4D35)
private val Emerald = Color(0xFF3C8B62)
private val Sage = Color(0xFFB8D9BE)
private val Bronze = Color(0xFFB28A53)
private val Ivory = Color(0xFFF7F3E9)
private val Ink = Color(0xFF26332C)
private val Muted = Color(0xFF858A83)
private val DarkBackground = Color(0xFF111A15)
private val DarkSurface = Color(0xFF1B2820)
private val DarkText = Color(0xFFEDEAE0)

private val GreenHeader = Brush.verticalGradient(
    listOf(Color(0xFF22603F), Color(0xFF15412C))
)
private val BronzeHeader = Brush.verticalGradient(
    listOf(Color(0xFFC48F44), Color(0xFF94662A))
)

private const val PREFS_NAME = "reading_table_prefs"
private const val KEY_DARK_MODE = "dark_mode"
private val LocalDark = compositionLocalOf { false }

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        setContent { ReadingTableApp() }
    }
}

@Composable
fun ReadingTableApp() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    val subjectViewModel: SubjectViewModel = viewModel()
    val subjects by subjectViewModel.subjects.collectAsState()

    var showCreateSubject by rememberSaveable { mutableStateOf(false) }
    var selectedPage by rememberSaveable { mutableStateOf(0) }
    var openedSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var darkMode by remember {
        mutableStateOf(prefs.getBoolean(KEY_DARK_MODE, false))
    }

    val view = LocalView.current
    SideEffect {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        (ctx as? Activity)?.let {
            val controller = WindowCompat.getInsetsController(it.window, view)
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
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val openedSubject = subjects?.firstOrNull {
                    it.id == openedSubjectId
                }

                if (openedSubjectId != null && openedSubject != null) {
                    SubjectDetailsScreen(
                        subject = openedSubject,
                        viewModel = subjectViewModel,
                        onBack = { openedSubjectId = null }
                    )
                } else {
                    openedSubjectId = null

                    when (selectedPage) {
                        0 -> HomePage(
                            subjects = subjects,
                            onNavigate = { selectedPage = it },
                            onCreateSubject = { showCreateSubject = true },
                            onSubjectClick = { openedSubjectId = it }
                        )
                        1 -> LibraryPage(
                            subjects = subjects,
                            onCreateSubject = { showCreateSubject = true },
                            onSubjectClick = { openedSubjectId = it }
                        )
                        2 -> SavedPage(
                            onNavigate = { selectedPage = it }
                        )
                        else -> SettingsPage(
                            darkMode = darkMode,
                            onDarkModeChange = {
                                darkMode = it
                                prefs.edit().putBoolean(KEY_DARK_MODE, it).apply()
                            }
                        )
                    }

                    BottomNavigation(
                        selected = selectedPage,
                        onSelect = { selectedPage = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                if (showCreateSubject) {
                    CreateSubjectDialog(
                        onDismiss = { showCreateSubject = false },
                        onCreate = { name, colorIndex ->
                            subjectViewModel.createSubject(name, colorIndex)
                            showCreateSubject = false
                        }
                    )
                }
            }
        }
    }
}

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
            listOf(
                Color.White.copy(alpha = top * 0.17f),
                Color.White.copy(alpha = bottom * 0.08f)
            )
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
        Brush.linearGradient(listOf(Color.White, Sage.copy(alpha = 0.55f)))
    }
    return this
        .shadow(
            elevation.dp,
            shape,
            ambientColor = Forest.copy(alpha = 0.25f),
            spotColor = Forest.copy(alpha = 0.25f)
        )
        .clip(shape)
        .background(fill)
        .border(1.dp, edge, shape)
}

private val WaveShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height * 0.8f)
    cubicTo(
        size.width * 0.72f, size.height,
        size.width * 0.36f, size.height * 0.64f,
        0f, size.height * 0.88f
    )
    close()
}

private fun DrawScope.leaf(
    cx: Float, cy: Float, len: Float, deg: Float, color: Color
) {
    rotate(deg, Offset(cx, cy)) {
        val path = Path().apply {
            moveTo(cx, cy)
            cubicTo(
                cx + len * 0.3f, cy - len * 0.22f,
                cx + len * 0.7f, cy - len * 0.2f,
                cx + len, cy
            )
            cubicTo(
                cx + len * 0.7f, cy + len * 0.2f,
                cx + len * 0.3f, cy + len * 0.22f,
                cx, cy
            )
            close()
        }
        drawPath(path, color)
    }
}

@Composable
fun WaveHeader(brush: Brush, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(WaveShape)
            .background(brush)
    ) {
        Canvas(
            Modifier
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
            Modifier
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
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, Ivory, Modifier.size(42.dp), true)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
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
fun HeaderButton(kind: AppIconKind, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(kind, Ivory, Modifier.size(20.dp))
    }
}

private val subjectTints = listOf(
    Color(0xFFC4E3C8),
    Color(0xFFF6D9A8),
    Color(0xFFE3DCEB),
    Color(0xFFF8DFA0),
    Color(0xFFCFE3F0),
    Color(0xFFF2CFCB)
)

private fun tintFor(index: Int) =
    subjectTints[index.mod(subjectTints.size)]

@Composable
fun HomePage(
    subjects: List<Subject>?,
    onNavigate: (Int) -> Unit,
    onCreateSubject: () -> Unit,
    onSubjectClick: (Long) -> Unit
) {
    val hour = remember {
        java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    }
    val greeting = when {
        hour < 12 -> "Good morning!"
        hour < 18 -> "Good afternoon!"
        else -> "Good evening!"
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(
                AppIconKind.Library,
                "Reading Table",
                "Learn  •  Read  •  Grow"
            ) {
                HeaderButton(AppIconKind.Search) { onNavigate(1) }
                Spacer(Modifier.width(8.dp))
                HeaderButton(AppIconKind.Settings) { onNavigate(3) }
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                greeting,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text("Ready to continue your journey?", color = Muted, fontSize = 15.sp)

            Spacer(Modifier.height(18.dp))
            ContinueCard()

            Spacer(Modifier.height(24.dp))
            SectionLabel("QUICK ACTIONS")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAction("New\nSubject", AppIconKind.Add, Modifier.weight(1f), onCreateSubject)
                QuickAction("Scan\nNotes", AppIconKind.Scan, Modifier.weight(1f))
                QuickAction("Import\nPDF", AppIconKind.Cloud, Modifier.weight(1f))
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("MY SUBJECTS")
            when {
                subjects == null -> Unit
                subjects.isEmpty() -> EmptyCard(
                    "No subjects yet",
                    "Tap New Subject to create your first one."
                )
                else -> subjects.take(3).forEach {
                    SubjectRow(it) { onSubjectClick(it.id) }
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
        Modifier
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
fun ContinueCard() {
    Column(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Box(
            Modifier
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
        Text(
            "Nothing opened yet",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Documents you read will appear here once import and the reader are built.",
            color = Muted,
            fontSize = 14.sp
        )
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
        modifier
            .glass(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(
            icon,
            if (LocalDark.current) Emerald else DeepForest,
            Modifier.size(26.dp)
        )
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
fun SubjectRow(subject: Subject, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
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
        Column(Modifier.weight(1f)) {
            Text(
                subject.name,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text("Open subject", color = Muted, fontSize = 12.sp)
        }
        AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
    }
}

@Composable
fun LibraryPage(
    subjects: List<Subject>?,
    onCreateSubject: () -> Unit,
    onSubjectClick: (Long) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = subjects ?: emptyList()
    val results = all.filter {
        it.name.contains(query.trim(), ignoreCase = true)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(AppIconKind.Books, "My Library", "Your knowledge hub")
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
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
                                    Text("Search subjects...", color = Muted, fontSize = 15.sp)
                                }
                                inner()
                            }
                        }
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .size(50.dp)
                        .glass(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        AppIconKind.Filter,
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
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
                    "Your library is empty",
                    "Create your first subject to start organising your material."
                )
                results.isEmpty() -> Text(
                    "No subjects match your search.",
                    color = Muted,
                    fontSize = 14.sp
                )
                else -> results.forEach {
                    SubjectRow(it) { onSubjectClick(it.id) }
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(Brush.verticalGradient(listOf(Forest, DeepForest)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(27.dp))
                    .clickable(onClick = onCreateSubject),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(AppIconKind.Add, Ivory, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Create a subject",
                    color = Ivory,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }
            Spacer(Modifier.height(130.dp))
        }
    }
}

@Composable
fun CreateSubjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Int) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var colorIndex by rememberSaveable { mutableStateOf(0) }
    val canCreate = name.isNotBlank()
    val selectedRing = if (LocalDark.current) Emerald else DeepForest

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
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
                Modifier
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

            Spacer(Modifier.height(18.dp))
            SectionLabel("COLOUR")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                subjectTints.forEachIndexed { index, tint ->
                    val selected = index == colorIndex
                    Box(
                        Modifier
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
                Modifier.fillMaxWidth(),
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
                    Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (canCreate) Brush.verticalGradient(listOf(Forest, DeepForest))
                            else Brush.verticalGradient(
                                listOf(Sage.copy(alpha = 0.5f), Sage.copy(alpha = 0.5f))
                            )
                        )
                        .clickable(enabled = canCreate) {
                            onCreate(name.trim(), colorIndex)
                        }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        "Create",
                        color = Ivory,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SavedPage(onNavigate: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        WaveHeader(BronzeHeader) {
            HeaderTitle(AppIconKind.Bookmark, "Saved", "Your bookmarks and notes")
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(Modifier.size(width = 190.dp, height = 120.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    DeepForest,
                    Offset(w * 0.04f, h * 0.22f),
                    Size(w * 0.92f, h * 0.74f),
                    CornerRadius(w * 0.05f)
                )
                val left = Path().apply {
                    moveTo(w * 0.1f, h * 0.12f)
                    lineTo(w * 0.5f, h * 0.26f)
                    lineTo(w * 0.5f, h * 0.86f)
                    lineTo(w * 0.1f, h * 0.72f)
                    close()
                }
                val right = Path().apply {
                    moveTo(w * 0.9f, h * 0.12f)
                    lineTo(w * 0.5f, h * 0.26f)
                    lineTo(w * 0.5f, h * 0.86f)
                    lineTo(w * 0.9f, h * 0.72f)
                    close()
                }
                drawPath(left, Sage)
                drawPath(right, Color(0xFFD6EAD7))
                drawCircle(Bronze, w * 0.018f, Offset(w * 0.06f, h * 0.1f))
                drawCircle(Bronze, w * 0.025f, Offset(w * 0.94f, h * 0.02f))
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
                Modifier
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Forest, DeepForest)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                    .clickable { onNavigate(1) }
                    .padding(horizontal = 28.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Explore Library",
                    color = Ivory,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.width(8.dp))
                AppIcon(AppIconKind.Chevron, Ivory, Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun SettingsPage(darkMode: Boolean, onDarkModeChange: (Boolean) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        WaveHeader(GreenHeader) {
            HeaderTitle(AppIconKind.Settings, "Settings", "Make Reading Table yours")
        }
        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsRow(
                AppIconKind.Moon,
                "Dark Theme",
                "Switch between light and dark mode"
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
                AppIconKind.Bell,
                "Notifications",
                "Get notified about updates"
            ) {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            SettingsRow(
                AppIconKind.Cloud,
                "Backup & Sync",
                "Save your data securely"
            ) {
                AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
            }
            SettingsRow(
                AppIconKind.Info,
                "About App",
                "Version 0.1.0  •  Reading Table"
            ) {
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
    trailing: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, MaterialTheme.colorScheme.onSurface, Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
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

@Composable
fun BottomNavigation(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDark.current
    val items = listOf(
        "Home" to AppIconKind.Home,
        "Library" to AppIconKind.Library,
        "Saved" to AppIconKind.Saved,
        "Settings" to AppIconKind.Settings
    )
    val activeColor = if (dark) Emerald else DeepForest

    Box(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(30.dp), 0.78f, 0.5f, 14)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val tint = if (active) activeColor else Muted
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (active) Forest.copy(alpha = 0.12f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(index) }
                        .padding(top = 8.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppIcon(item.second, tint, Modifier.size(24.dp), active)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.first,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        Modifier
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

enum class AppIconKind {
    Add, Scan, Cloud, Home, Library, Books, Saved, Bookmark,
    Settings, Search, Filter, Moon, Bell, Info, Chevron
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        val line = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun seg(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                tint,
                Offset(w * x1, h * y1),
                Offset(w * x2, h * y2),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }

        fun shape(path: Path) {
            if (filled) drawPath(path, tint.copy(alpha = 0.3f))
            drawPath(path, tint, style = line)
        }

        when (kind) {
            AppIconKind.Add -> {
                seg(0.2f, 0.5f, 0.8f, 0.5f)
                seg(0.5f, 0.2f, 0.5f, 0.8f)
            }
            AppIconKind.Scan -> {
                val p = Path().apply {
                    moveTo(w*.2f,h*.36f); lineTo(w*.2f,h*.2f); lineTo(w*.36f,h*.2f)
                    moveTo(w*.64f,h*.2f); lineTo(w*.8f,h*.2f); lineTo(w*.8f,h*.36f)
                    moveTo(w*.8f,h*.64f); lineTo(w*.8f,h*.8f); lineTo(w*.64f,h*.8f)
                    moveTo(w*.36f,h*.8f); lineTo(w*.2f,h*.8f); lineTo(w*.2f,h*.64f)
                }
                drawPath(p, tint, style = line)
                seg(.32f,.5f,.68f,.5f)
            }
            AppIconKind.Cloud -> {
                val p = Path().apply {
                    moveTo(w*.28f,h*.76f)
                    cubicTo(w*.06f,h*.76f,w*.06f,h*.46f,w*.3f,h*.46f)
                    cubicTo(w*.32f,h*.2f,w*.7f,h*.2f,w*.72f,h*.46f)
                    cubicTo(w*.95f,h*.46f,w*.95f,h*.76f,w*.72f,h*.76f)
                    close()
                }
                drawPath(p, tint, style = line)
                seg(.42f,.6f,.58f,.6f)
                seg(.5f,.52f,.5f,.68f)
            }
            AppIconKind.Home -> {
                val p = Path().apply {
                    moveTo(w*.12f,h*.48f); lineTo(w*.5f,h*.15f); lineTo(w*.88f,h*.48f)
                    moveTo(w*.24f,h*.42f); lineTo(w*.24f,h*.85f)
                    lineTo(w*.76f,h*.85f); lineTo(w*.76f,h*.42f)
                }
                if (filled) {
                    val f = Path().apply {
                        moveTo(w*.24f,h*.42f); lineTo(w*.5f,h*.2f); lineTo(w*.76f,h*.42f)
                        lineTo(w*.76f,h*.85f); lineTo(w*.24f,h*.85f); close()
                    }
                    drawPath(f, tint.copy(alpha = 0.3f))
                }
                drawPath(p, tint, style = line)
            }
            AppIconKind.Library -> {
                val p = Path().apply {
                    moveTo(w*.5f,h*.3f); lineTo(w*.15f,h*.2f); lineTo(w*.15f,h*.74f)
                    lineTo(w*.5f,h*.84f); lineTo(w*.85f,h*.74f); lineTo(w*.85f,h*.2f)
                    close()
                }
                shape(p)
                seg(.5f,.3f,.5f,.84f)
            }
            AppIconKind.Books -> {
                val r = CornerRadius(w*.03f)
                drawRoundRect(tint, Offset(w*.14f,h*.2f), Size(w*.18f,h*.62f), r, style=line)
                drawRoundRect(tint, Offset(w*.4f,h*.14f), Size(w*.18f,h*.68f), r, style=line)
                seg(.68f,.28f,.86f,.78f)
            }
            AppIconKind.Saved -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) w*.4f else w*.17f
                    val a = -PI/2 + i*PI/5
                    val x = w*.5f + (r*cos(a)).toFloat()
                    val y = h*.54f + (r*sin(a)).toFloat()
                    if (i == 0) p.moveTo(x,y) else p.lineTo(x,y)
                }
                p.close()
                shape(p)
            }
            AppIconKind.Bookmark -> {
                val p = Path().apply {
                    moveTo(w*.27f,h*.12f); lineTo(w*.73f,h*.12f); lineTo(w*.73f,h*.88f)
                    lineTo(w*.5f,h*.66f); lineTo(w*.27f,h*.88f); close()
                }
                shape(p)
            }
            AppIconKind.Settings -> {
                val c = Offset(w*.5f,h*.5f)
                drawCircle(tint,w*.3f,c,style=line)
                drawCircle(tint,w*.11f,c,style=line)
                for (i in 0 until 8) {
                    val a = i*PI/4
                    drawLine(
                        tint,
                        Offset(c.x+(w*.3f*cos(a)).toFloat(),c.y+(w*.3f*sin(a)).toFloat()),
                        Offset(c.x+(w*.43f*cos(a)).toFloat(),c.y+(w*.43f*sin(a)).toFloat()),
                        sw*1.4f,
                        cap = StrokeCap.Round
                    )
                }
            }
            AppIconKind.Search -> {
                drawCircle(tint,w*.25f,Offset(w*.44f,h*.44f),style=line)
                seg(.63f,.63f,.85f,.85f)
            }
            AppIconKind.Filter -> {
                seg(.18f,.3f,.82f,.3f)
                seg(.3f,.5f,.7f,.5f)
                seg(.42f,.7f,.58f,.7f)
            }
            AppIconKind.Moon -> {
                val p = Path().apply {
                    moveTo(w*.62f,h*.16f)
                    cubicTo(w*.28f,h*.2f,w*.18f,h*.56f,w*.4f,h*.78f)
                    cubicTo(w*.56f,h*.92f,w*.82f,h*.84f,w*.86f,h*.62f)
                    cubicTo(w*.6f,h*.72f,w*.44f,h*.42f,w*.62f,h*.16f)
                    close()
                }
                drawPath(p,tint,style=line)
            }
            AppIconKind.Bell -> {
                val p = Path().apply {
                    moveTo(w*.22f,h*.7f)
                    cubicTo(w*.32f,h*.62f,w*.32f,h*.52f,w*.32f,h*.42f)
                    cubicTo(w*.32f,h*.14f,w*.68f,h*.14f,w*.68f,h*.42f)
                    cubicTo(w*.68f,h*.52f,w*.68f,h*.62f,w*.78f,h*.7f)
                    close()
                }
                drawPath(p,tint,style=line)
                seg(.42f,.82f,.58f,.82f)
            }
            AppIconKind.Info -> {
                drawCircle(tint,w*.38f,Offset(w*.5f,h*.5f),style=line)
                seg(.5f,.46f,.5f,.7f)
                drawCircle(tint,w*.045f,Offset(w*.5f,h*.31f))
            }
            AppIconKind.Chevron -> {
                val p = Path().apply {
                    moveTo(w*.38f,h*.2f); lineTo(w*.66f,h*.5f); lineTo(w*.38f,h*.8f)
                }
                drawPath(p,tint,style=line)
            }
        }
    }
}
