package com.readingtable.app

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

val DangerColor = Color(0xFFB3261E)
val DangerColorDark = Color(0xFFF2B8B5)

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

data class MenuAction(val label: String, val onClick: () -> Unit)

@Composable
fun RowMenu(actions: List<MenuAction>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable { open = true },
            contentAlignment = Alignment.Center
        ) {
            AppIcon(AppIconKind.More, Muted, Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    onClick = {
                        open = false
                        action.onClick()
                    }
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    icon: AppIconKind?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(27.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Forest, DeepForest)))
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            AppIcon(icon, Ivory, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Ivory, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun FieldBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Sage.copy(alpha = 0.25f))
            .border(1.dp, Sage.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp
            ),
            cursorBrush = SolidColor(Forest),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = Muted, fontSize = 16.sp)
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
fun DialogFrame(
    title: String,
    subtitle: String?,
    confirmText: String,
    confirmEnabled: Boolean,
    destructive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(22.dp)
        ) {
            Text(
                title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = Muted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            content()
            Spacer(Modifier.height(22.dp))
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
                val activeBrush = if (destructive) {
                    Brush.verticalGradient(listOf(DangerColor, DangerColor))
                } else {
                    Brush.verticalGradient(listOf(Forest, DeepForest))
                }
                val idleBrush = Brush.verticalGradient(
                    listOf(Sage.copy(alpha = 0.5f), Sage.copy(alpha = 0.5f))
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (confirmEnabled) activeBrush else idleBrush)
                        .clickable(enabled = confirmEnabled, onClick = onConfirm)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        confirmText,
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
fun TextInputDialog(
    title: String,
    subtitle: String?,
    initial: String,
    placeholder: String,
    confirmText: String,
    takenNames: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val clean = text.trim()
    val duplicate = clean.isNotEmpty() &&
        takenNames.any { it.trim().equals(clean, ignoreCase = true) }

    DialogFrame(
        title = title,
        subtitle = subtitle,
        confirmText = confirmText,
        confirmEnabled = clean.isNotEmpty() && !duplicate,
        destructive = false,
        onDismiss = onDismiss,
        onConfirm = { onConfirm(clean) }
    ) {
        Column {
            FieldBox(
                value = text,
                onValueChange = { if (it.length <= 60) text = it },
                placeholder = placeholder
            )
            if (duplicate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "This name is already used here.",
                    color = if (LocalDark.current) DangerColorDark else DangerColor,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    DialogFrame(
        title = title,
        subtitle = message,
        confirmText = confirmText,
        confirmEnabled = true,
        destructive = true,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    ) {}
}

@Composable
fun DetailHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    WaveHeader(GreenHeader) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderButton(AppIconKind.Back) { onBack() }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = Ivory,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(subtitle, color = Ivory.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            trailing()
        }
    }
}

@Composable
fun ListRow(
    title: String,
    subtitle: String,
    icon: AppIconKind,
    tint: Color,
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
                .clip(RoundedCornerShape(14.dp))
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(icon, DeepForest, Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (menu.isNotEmpty()) {
            RowMenu(menu)
        } else {
            AppIcon(AppIconKind.Chevron, Muted, Modifier.size(18.dp))
        }
    }
}

fun countText(n: Int, word: String): String = if (n == 1) "$n $word" else "$n ${word}s"

fun formatSize(bytes: Long): String {
    val kb = bytes / 1024.0
    return if (kb < 1024) {
        String.format("%.0f KB", kb)
    } else {
        String.format("%.1f MB", kb / 1024.0)
    }
}

// ---------------------------------------------------------------------------
// Subject screen: its collections
// ---------------------------------------------------------------------------
@Composable
fun SubjectScreen(
    vm: LibraryViewModel,
    subjectId: Long,
    onBack: () -> Unit,
    onOpenCollection: (Long) -> Unit
) {
    val subjectFlow = remember(subjectId) { vm.subject(subjectId) }
    val collectionFlow = remember(subjectId) { vm.collections(subjectId) }
    val subject by subjectFlow.collectAsState(initial = null)
    val collections by collectionFlow.collectAsState(initial = null)

    var showCreate by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<CollectionSummary?>(null) }
    var deleting by remember { mutableStateOf<CollectionSummary?>(null) }

    val list = collections ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        DetailHeader(
            title = subject?.name ?: "",
            subtitle = "Collections",
            onBack = onBack
        )
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            val current = collections
            if (current != null && current.isEmpty()) {
                EmptyCard(
                    title = "No collections yet",
                    text = "Collections group related material, such as lecture notes or past papers."
                )
                Spacer(Modifier.height(14.dp))
            }
            list.forEach { collection ->
                ListRow(
                    title = collection.name,
                    subtitle = countText(collection.resourceCount, "resource"),
                    icon = AppIconKind.Books,
                    tint = tintFor(0),
                    onClick = { onOpenCollection(collection.id) },
                    menu = listOf(
                        MenuAction("Rename") { renaming = collection },
                        MenuAction("Move to Trash") { deleting = collection }
                    )
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Create a collection", AppIconKind.Add) { showCreate = true }
            Spacer(Modifier.height(130.dp))
        }
    }

    if (showCreate) {
        TextInputDialog(
            title = "New collection",
            subtitle = "For example: Lecture notes",
            initial = "",
            placeholder = "Collection name",
            confirmText = "Create",
            takenNames = list.map { it.name },
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                vm.createCollection(subjectId, name)
                showCreate = false
            }
        )
    }
    val renameTarget = renaming
    if (renameTarget != null) {
        TextInputDialog(
            title = "Rename collection",
            subtitle = null,
            initial = renameTarget.name,
            placeholder = "Collection name",
            confirmText = "Save",
            takenNames = list.filter { it.id != renameTarget.id }.map { it.name },
            onDismiss = { renaming = null },
            onConfirm = { name ->
                vm.renameCollection(renameTarget.id, name)
                renaming = null
            }
        )
    }
    val deleteTarget = deleting
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "Move to Trash?",
            message = "\"${deleteTarget.name}\" and its files will move to the Trash. You can restore them from Settings.",
            confirmText = "Move to Trash",
            onDismiss = { deleting = null },
            onConfirm = {
                vm.trashCollection(deleteTarget.id)
                deleting = null
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Collection screen: its resources, with import
// ---------------------------------------------------------------------------
@Composable
fun CollectionScreen(
    vm: LibraryViewModel,
    collectionId: Long,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit
) {
    val context = LocalContext.current
    val collectionFlow = remember(collectionId) { vm.collection(collectionId) }
    val resourceFlow = remember(collectionId) { vm.resources(collectionId) }
    val collection by collectionFlow.collectAsState(initial = null)
    val resources by resourceFlow.collectAsState(initial = null)

    var renaming by remember { mutableStateOf<Resource?>(null) }
    var deleting by remember { mutableStateOf<Resource?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            vm.importFiles(collectionId, uris) { result ->
                val message = if (result.failed == 0) {
                    "Imported " + countText(result.imported, "file")
                } else {
                    "Imported ${result.imported}, could not read ${result.failed}"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val list = resources ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        DetailHeader(
            title = collection?.name ?: "",
            subtitle = "Resources",
            onBack = onBack
        )
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            val current = resources
            if (current != null && current.isEmpty()) {
                EmptyCard(
                    title = "No resources yet",
                    text = "Import PDF, JPEG, PNG or WebP files. They are copied into the app's private storage."
                )
                Spacer(Modifier.height(14.dp))
            }
            list.forEach { resource ->
                val typeLabel = if (resource.kind == "pdf") "PDF" else "Image"
                val progress = if (resource.lastOpenedAt != null && resource.pageCount > 1) {
                    "  \u2022  Page ${resource.lastPage + 1}"
                } else {
                    ""
                }
                ListRow(
                    title = resource.name,
                    subtitle = "$typeLabel  \u2022  ${countText(resource.pageCount, "page")}  \u2022  ${formatSize(resource.sizeBytes)}$progress",
                    icon = if (resource.kind == "pdf") AppIconKind.Document else AppIconKind.Photo,
                    tint = tintFor(1),
                    onClick = { onOpenReader(resource.id) },
                    menu = listOf(
                        MenuAction("Rename") { renaming = resource },
                        MenuAction("Move to Trash") { deleting = resource }
                    )
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Import files", AppIconKind.Cloud) {
                picker.launch(
                    arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                )
            }
            Spacer(Modifier.height(130.dp))
        }
    }

    val renameTarget = renaming
    if (renameTarget != null) {
        TextInputDialog(
            title = "Rename resource",
            subtitle = null,
            initial = renameTarget.name,
            placeholder = "Resource name",
            confirmText = "Save",
            takenNames = emptyList(),
            onDismiss = { renaming = null },
            onConfirm = { name ->
                vm.renameResource(renameTarget.id, name)
                renaming = null
            }
        )
    }
    val deleteTarget = deleting
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "Move to Trash?",
            message = "\"${deleteTarget.name}\" will move to the Trash. You can restore it from Settings.",
            confirmText = "Move to Trash",
            onDismiss = { deleting = null },
            onConfirm = {
                vm.trashResource(deleteTarget.id)
                deleting = null
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Trash
// ---------------------------------------------------------------------------
private data class TrashTarget(val type: String, val id: Long, val name: String)

@Composable
private fun TrashRow(title: String, kind: String, onRestore: () -> Unit, onDelete: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Text(
            title,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(kind, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row {
            Text(
                "Restore",
                color = if (LocalDark.current) Emerald else Forest,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onRestore)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Delete forever",
                color = if (LocalDark.current) DangerColorDark else DangerColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun TrashScreen(vm: LibraryViewModel, onBack: () -> Unit) {
    val subjectFlow = remember { vm.trashedSubjects() }
    val collectionFlow = remember { vm.trashedCollections() }
    val resourceFlow = remember { vm.trashedResources() }
    val subjects by subjectFlow.collectAsState(initial = emptyList())
    val collections by collectionFlow.collectAsState(initial = emptyList())
    val resources by resourceFlow.collectAsState(initial = emptyList())

    var target by remember { mutableStateOf<TrashTarget?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    val isEmpty = subjects.isEmpty() && collections.isEmpty() && resources.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        DetailHeader(
            title = "Trash",
            subtitle = "Deleted items wait here until you remove them",
            onBack = onBack
        )
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            if (isEmpty) {
                EmptyCard(title = "Trash is empty", text = "Nothing has been deleted.")
            } else {
                subjects.forEach { subject ->
                    TrashRow(
                        title = subject.name,
                        kind = "Subject (with everything inside it)",
                        onRestore = { vm.restoreSubject(subject.id) },
                        onDelete = { target = TrashTarget("subject", subject.id, subject.name) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                collections.forEach { collection ->
                    TrashRow(
                        title = collection.name,
                        kind = "Collection",
                        onRestore = { vm.restoreCollection(collection.id) },
                        onDelete = { target = TrashTarget("collection", collection.id, collection.name) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                resources.forEach { resource ->
                    TrashRow(
                        title = resource.name,
                        kind = if (resource.kind == "pdf") "PDF" else "Image",
                        onRestore = { vm.restoreResource(resource.id) },
                        onDelete = { target = TrashTarget("resource", resource.id, resource.name) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(6.dp))
                PrimaryButton("Empty Trash", AppIconKind.Trash) { confirmEmpty = true }
            }
            Spacer(Modifier.height(130.dp))
        }
    }

    val pending = target
    if (pending != null) {
        ConfirmDialog(
            title = "Delete forever?",
            message = "\"${pending.name}\" will be permanently deleted. This cannot be undone.",
            confirmText = "Delete",
            onDismiss = { target = null },
            onConfirm = {
                when (pending.type) {
                    "subject" -> vm.deleteSubjectForever(pending.id)
                    "collection" -> vm.deleteCollectionForever(pending.id)
                    else -> vm.deleteResourceForever(pending.id)
                }
                target = null
            }
        )
    }
    if (confirmEmpty) {
        ConfirmDialog(
            title = "Empty Trash?",
            message = "Everything in the Trash will be permanently deleted. This cannot be undone.",
            confirmText = "Empty Trash",
            onDismiss = { confirmEmpty = false },
            onConfirm = {
                vm.emptyTrash()
                confirmEmpty = false
            }
        )
    }
}
