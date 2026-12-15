package com.readingtable.app

import android.app.Application
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Data. Coordinates are fractions (0..1) of the page, so they survive zoom.
// ---------------------------------------------------------------------------
@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = Resource::class,
            parentColumns = ["id"],
            childColumns = ["resourceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("resourceId")]
)
data class Highlight(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val resourceId: Long,
    val pageIndex: Int,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val colorIndex: Int,
    val note: String = "",
    val createdAt: Long
)

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights WHERE resourceId = :resourceId ORDER BY pageIndex ASC, y0 ASC, id ASC")
    fun observe(resourceId: Long): Flow<List<Highlight>>

    @Insert
    suspend fun insert(highlight: Highlight): Long

    @Query("UPDATE highlights SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    @Query("UPDATE highlights SET colorIndex = :colorIndex WHERE id = :id")
    suspend fun setColor(id: Long, colorIndex: Int)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun delete(id: Long)
}

class HighlightViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.get(application).highlightDao()

    fun highlights(resourceId: Long): Flow<List<Highlight>> = dao.observe(resourceId)

    fun add(resourceId: Long, page: Int, x0: Float, y0: Float, x1: Float, y1: Float, colorIndex: Int) {
        viewModelScope.launch {
            dao.insert(
                Highlight(
                    resourceId = resourceId,
                    pageIndex = page,
                    x0 = x0,
                    y0 = y0,
                    x1 = x1,
                    y1 = y1,
                    colorIndex = colorIndex,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun setNote(id: Long, note: String) {
        viewModelScope.launch { dao.setNote(id, note.trim()) }
    }

    fun setColor(id: Long, colorIndex: Int) {
        viewModelScope.launch { dao.setColor(id, colorIndex) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { dao.delete(id) }
    }
}

// ---------------------------------------------------------------------------
// Shared state for the reader (pages read it through a CompositionLocal)
// ---------------------------------------------------------------------------
val highlightColors = listOf(
    Color(0xFFFFD84D), Color(0xFF7ED99B), Color(0xFF7FC4F2), Color(0xFFF59BBB)
)

class HighlightUi(
    val items: List<Highlight>,
    val editMode: Boolean,
    val colorIndex: Int,
    val onAdd: (Int, Float, Float, Float, Float) -> Unit,
    val onOpen: (Highlight) -> Unit
)

val LocalHighlights = compositionLocalOf<HighlightUi?> { null }

@Composable
fun HighlightHost(resourceId: Long, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val hvm: HighlightViewModel = viewModel()
    val flow = remember(resourceId) { hvm.highlights(resourceId) }
    val items by flow.collectAsState(initial = emptyList())
    var editMode by remember { mutableStateOf(false) }
    var colorIndex by remember { mutableStateOf(0) }
    var opened by remember { mutableStateOf<Highlight?>(null) }

    val ui = HighlightUi(
        items = items,
        editMode = editMode,
        colorIndex = colorIndex,
        onAdd = { page, x0, y0, x1, y1 -> hvm.add(resourceId, page, x0, y0, x1, y1, colorIndex) },
        onOpen = { opened = it }
    )
    val shown = opened?.let { o -> items.firstOrNull { it.id == o.id } }

    Box(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalHighlights provides ui) { content() }

        EditorPanel(
            editMode = editMode,
            colorIndex = colorIndex,
            onToggle = {
                editMode = !editMode
                if (editMode) {
                    Toast.makeText(
                        context,
                        "Drag to highlight. Scroll with two fingers.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onColor = { colorIndex = it },
            modifier = Modifier.align(Alignment.CenterEnd)
        )

        if (shown != null) {
            HighlightDialog(
                h = shown,
                onDismiss = { opened = null },
                onSave = { note ->
                    hvm.setNote(shown.id, note)
                    opened = null
                },
                onColor = { hvm.setColor(shown.id, it) },
                onDelete = {
                    hvm.delete(shown.id)
                    opened = null
                }
            )
        }
    }
}

@Composable
private fun ColorDot(index: Int, selected: Boolean, onClick: () -> Unit) {
    val dotSize by animateDpAsState(if (selected) 28.dp else 22.dp)
    Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(highlightColors[index])
                .border(2.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                .clickable(onClick = onClick)
        )
    }
}

@Composable
private fun EditorPanel(
    editMode: Boolean,
    colorIndex: Int,
    onToggle: () -> Unit,
    onColor: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC102018))
            .animateContentSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(visible = editMode) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                highlightColors.indices.forEach { i ->
                    ColorDot(i, i == colorIndex) { onColor(i) }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        Text(
            if (editMode) "Done" else "Mark",
            color = Ivory,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun HighlightDialog(
    h: Highlight,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onColor: (Int) -> Unit,
    onDelete: () -> Unit
) {
    var note by remember(h.id) { mutableStateOf(h.note) }
    DialogFrame(
        title = "Highlight",
        subtitle = "Page ${h.pageIndex + 1}",
        confirmText = "Save",
        confirmEnabled = true,
        destructive = false,
        onDismiss = onDismiss,
        onConfirm = { onSave(note) }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Sage.copy(alpha = 0.25f))
                    .border(1.dp, Sage.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(Forest),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (note.isEmpty()) {
                                Text("Add a note...", color = Muted, fontSize = 15.sp)
                            }
                            inner()
                        }
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                highlightColors.indices.forEach { i ->
                    ColorDot(i, i == h.colorIndex) { onColor(i) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Delete highlight",
                color = if (LocalDark.current) DangerColorDark else DangerColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onDelete)
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Overlay drawn on top of one page. Put it inside the page's Box.
// ---------------------------------------------------------------------------
@Composable
fun PageAnnotations(page: Int) {
    val ui = LocalHighlights.current ?: return
    val latest by rememberUpdatedState(ui)
    val mine = ui.items.filter { it.pageIndex == page }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragNow by remember { mutableStateOf<Offset?>(null) }
    val activeColor = highlightColors[ui.colorIndex.mod(highlightColors.size)]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(page) {
                // Tap on a highlight opens it. Taps elsewhere are left alone.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val hgt = size.height.toFloat()
                    val hit = latest.items.lastOrNull {
                        it.pageIndex == page &&
                            down.position.x >= it.x0 * w && down.position.x <= it.x1 * w &&
                            down.position.y >= it.y0 * hgt && down.position.y <= it.y1 * hgt
                    }
                    if (hit != null) {
                        val up = waitForUpOrCancellation()
                        if (up != null &&
                            (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        ) {
                            up.consume()
                            latest.onOpen(hit)
                        }
                    }
                }
            }
            .then(
                if (ui.editMode) {
                    Modifier.pointerInput(page) {
                        detectDragGestures(
                            onDragStart = {
                                dragStart = it
                                dragNow = it
                            },
                            onDragEnd = {
                                val s = dragStart
                                val e = dragNow
                                dragStart = null
                                dragNow = null
                                val w = size.width.toFloat()
                                val hgt = size.height.toFloat()
                                if (s != null && e != null && w > 0f && hgt > 0f) {
                                    val x0 = (minOf(s.x, e.x) / w).coerceIn(0f, 1f)
                                    val x1 = (maxOf(s.x, e.x) / w).coerceIn(0f, 1f)
                                    val y0 = (minOf(s.y, e.y) / hgt).coerceIn(0f, 1f)
                                    val y1 = (maxOf(s.y, e.y) / hgt).coerceIn(0f, 1f)
                                    if (x1 - x0 > 0.02f && y1 - y0 > 0.004f) {
                                        latest.onAdd(page, x0, y0, x1, y1)
                                    }
                                }
                            },
                            onDragCancel = {
                                dragStart = null
                                dragNow = null
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragNow = change.position
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            mine.forEach { hl ->
                val c = highlightColors[hl.colorIndex.mod(highlightColors.size)]
                drawRect(
                    c.copy(alpha = 0.38f),
                    Offset(hl.x0 * size.width, hl.y0 * size.height),
                    Size((hl.x1 - hl.x0) * size.width, (hl.y1 - hl.y0) * size.height)
                )
                if (hl.note.isNotBlank()) {
                    val center = Offset(hl.x1 * size.width, hl.y0 * size.height)
                    drawCircle(Color.White, radius = 7.dp.toPx(), center = center)
                    drawCircle(DeepForest, radius = 5.dp.toPx(), center = center)
                }
            }
            val s = dragStart
            val e = dragNow
            if (s != null && e != null) {
                drawRect(
                    activeColor.copy(alpha = 0.38f),
                    Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                    Size(abs(e.x - s.x), abs(e.y - s.y))
                )
            }
        }
    }
}