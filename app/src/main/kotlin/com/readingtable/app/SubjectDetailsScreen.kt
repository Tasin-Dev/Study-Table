
package com.readingtable.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SubjectDetailsScreen(
    subject: Subject,
    viewModel: SubjectViewModel,
    onBack: () -> Unit
) {
    val collectionFlow = remember(subject.id) {
        viewModel.collectionsFor(subject.id)
    }
    val collections by collectionFlow.collectAsState(initial = emptyList())

    var showEditSubject by rememberSaveable { mutableStateOf(false) }
    var showCreateCollection by rememberSaveable { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<Collection?>(null) }
    var deletingCollection by remember { mutableStateOf<Collection?>(null) }
    var showDeleteSubject by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF22603F), Color(0xFF15412C))
                    )
                )
                .padding(top = 42.dp, start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "‹",
                    color = Color.White,
                    fontSize = 34.sp,
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(end = 16.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "SUBJECT",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        subject.name,
                        color = Color.White,
                        fontSize = 27.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Edit",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { showEditSubject = true }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            SectionLabel("COLLECTIONS")

            if (collections.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "No collections yet",
                        fontSize = 19.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create a collection to organise resources in this subject.",
                        color = Color(0xFF858A83),
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    ActionButton("Create Collection") {
                        showCreateCollection = true
                    }
                }
            } else {
                collections.forEach { collection ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .glass(RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color(0xFFC4E3C8)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcon(
                                AppIconKind.Books,
                                Color(0xFF1B4D35),
                                Modifier.size(23.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                collection.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Collection",
                                fontSize = 12.sp,
                                color = Color(0xFF858A83)
                            )
                        }
                        Text(
                            "Edit",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable { editingCollection = collection }
                                .padding(8.dp)
                        )
                        Text(
                            "×",
                            color = Color(0xFFB65C51),
                            fontSize = 22.sp,
                            modifier = Modifier
                                .clickable { deletingCollection = collection }
                                .padding(start = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                ActionButton("＋  Create Collection") {
                    showCreateCollection = true
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("SUBJECT SETTINGS")
            SettingsAction("Edit subject details") {
                showEditSubject = true
            }
            SettingsAction("Delete subject", danger = true) {
                showDeleteSubject = true
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showEditSubject) {
        SubjectEditDialog(
            subject = subject,
            onDismiss = { showEditSubject = false },
            onSave = { name, color ->
                viewModel.renameSubject(subject.id, name) { success ->
                    if (success) {
                        viewModel.updateSubjectColor(subject.id, color)
                        showEditSubject = false
                    }
                }
            }
        )
    }

    if (showCreateCollection) {
        CollectionNameDialog(
            title = "New collection",
            initialName = "",
            onDismiss = { showCreateCollection = false },
            onSave = { name ->
                viewModel.createCollection(subject.id, name) { success ->
                    if (success) showCreateCollection = false
                }
            }
        )
    }

    editingCollection?.let { collection ->
        CollectionNameDialog(
            title = "Rename collection",
            initialName = collection.name,
            onDismiss = { editingCollection = null },
            onSave = { name ->
                viewModel.renameCollection(collection.id, subject.id, name) { success ->
                    if (success) editingCollection = null
                }
            }
        )
    }

    deletingCollection?.let { collection ->
        ConfirmDialog(
            title = "Delete collection?",
            message = "“${collection.name}” will be permanently deleted.",
            confirmText = "Delete",
            onDismiss = { deletingCollection = null },
            onConfirm = {
                viewModel.deleteCollection(collection.id)
                deletingCollection = null
            }
        )
    }

    if (showDeleteSubject) {
        ConfirmDialog(
            title = "Delete subject?",
            message = "“${subject.name}” and all its collections will be permanently deleted. This cannot be undone.",
            confirmText = "Delete subject",
            onDismiss = { showDeleteSubject = false },
            onConfirm = {
                viewModel.deleteSubject(subject.id)
                showDeleteSubject = false
                onBack()
            }
        )
    }
}

@Composable
private fun ActionButton(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF286B49), Color(0xFF1B4D35))))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsAction(
    text: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .glass(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = if (danger) Color(0xFFB65C51) else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SubjectEditDialog(
    subject: Subject,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var name by rememberSaveable(subject.id) { mutableStateOf(subject.name) }
    var color by rememberSaveable(subject.id) { mutableIntStateOf(subject.colorIndex) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(22.dp)
        ) {
            Text(
                "Edit subject",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))
            NameInput(name, { name = it }, "Subject name")
            Spacer(Modifier.height(18.dp))
            Text(
                "COLOUR",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            ColorPicker(color) { color = it }
            DialogButtons(
                onDismiss = onDismiss,
                onSave = { onSave(name.trim(), color) },
                enabled = name.isNotBlank()
            )
        }
    }
}

@Composable
private fun CollectionNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by rememberSaveable(title, initialName) {
        mutableStateOf(initialName)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(22.dp)
        ) {
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))
            NameInput(name, { name = it }, "Collection name")
            DialogButtons(
                onDismiss = onDismiss,
                onSave = { onSave(name.trim()) },
                enabled = name.isNotBlank()
            )
        }
    }
}

@Composable
private fun NameInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFB8D9BE).copy(alpha = 0.2f))
            .border(1.dp, Color(0xFFB8D9BE), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= 40) onValueChange(it) },
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp
            ),
            cursorBrush = SolidColor(Color(0xFF286B49)),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = Color(0xFF858A83))
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
private fun ColorPicker(selected: Int, onSelect: (Int) -> Unit) {
    val colors = listOf(
        Color(0xFFC4E3C8),
        Color(0xFFF6D9A8),
        Color(0xFFE3DCEB),
        Color(0xFFF8DFA0),
        Color(0xFFCFE3F0),
        Color(0xFFF2CFCB)
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        colors.forEachIndexed { index, color ->
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        if (index == selected) 3.dp else 1.dp,
                        if (index == selected) Color(0xFF1B4D35)
                        else Color.Black.copy(alpha = 0.1f),
                        CircleShape
                    )
                    .clickable { onSelect(index) }
            )
        }
    }
}

@Composable
private fun DialogButtons(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    enabled: Boolean
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 22.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Cancel",
            color = Color(0xFF858A83),
            modifier = Modifier
                .clickable(onClick = onDismiss)
                .padding(12.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (enabled) Color(0xFF286B49)
                    else Color(0xFFB8D9BE)
                )
                .clickable(enabled = enabled, onClick = onSave)
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Text("Save", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(22.dp)
        ) {
            Text(
                title,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                message,
                color = Color(0xFF858A83),
                fontSize = 14.sp
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    "Cancel",
                    color = Color(0xFF858A83),
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(12.dp)
                )
                Text(
                    confirmText,
                    color = Color(0xFFB65C51),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onConfirm)
                        .padding(12.dp)
                )
            }
        }
    }
}
