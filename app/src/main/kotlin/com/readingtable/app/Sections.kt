package com.readingtable.app

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Data
// ---------------------------------------------------------------------------
@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = StudyCollection::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("collectionId")]
)
data class Section(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val sectionNo: Int,
    val name: String,
    val createdAt: Long
)

data class SectionSummary(
    val id: Long,
    val collectionId: Long,
    val sectionNo: Int,
    val name: String,
    val resourceCount: Int
)

@Dao
interface SectionDao {
    @Query(
        """
        SELECT s.id AS id, s.collectionId AS collectionId, s.sectionNo AS sectionNo, s.name AS name,
          (SELECT COUNT(*) FROM resources r
             WHERE r.sectionId = s.id AND r.deletedAt IS NULL) AS resourceCount
        FROM sections s
        WHERE s.collectionId = :collectionId
        ORDER BY s.sectionNo ASC, s.id ASC
        """
    )
    fun observeSummaries(collectionId: Long): Flow<List<SectionSummary>>

    @Query("SELECT * FROM sections WHERE id = :id")
    fun observeSection(id: Long): Flow<Section?>

    @Query(
        """
        SELECT * FROM resources
        WHERE sectionId = :sectionId AND deletedAt IS NULL
        ORDER BY createdAt ASC, id ASC
        """
    )
    fun observeSectionResources(sectionId: Long): Flow<List<Resource>>

    @Query(
        """
        SELECT * FROM resources
        WHERE collectionId = :collectionId AND sectionId IS NULL AND deletedAt IS NULL
        ORDER BY createdAt ASC, id ASC
        """
    )
    fun observeUnsorted(collectionId: Long): Flow<List<Resource>>

    @Query(
        """
        SELECT COUNT(*) FROM resources
        WHERE collectionId = :collectionId AND sectionId IS NULL AND deletedAt IS NULL
        """
    )
    fun observeUnsortedCount(collectionId: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM sections
        WHERE collectionId = :collectionId AND sectionNo = :no AND id != :excludeId
        """
    )
    suspend fun countByNumber(collectionId: Long, no: Int, excludeId: Long): Int

    @Insert
    suspend fun insert(section: Section): Long

    @Query("UPDATE sections SET sectionNo = :no, name = :name WHERE id = :id")
    suspend fun update(id: Long, no: Int, name: String)

    @Query("UPDATE resources SET sectionId = NULL WHERE sectionId = :sectionId")
    suspend fun unassign(sectionId: Long)

    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun deleteRow(id: Long)

    @Query("UPDATE resources SET sectionId = :sectionId WHERE id = :resourceId")
    suspend fun assign(resourceId: Long, sectionId: Long?)

    @Query("UPDATE collections SET useSections = :enabled WHERE id = :id")
    suspend fun setUseSections(id: Long, enabled: Boolean)
}

class SectionViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val dao = db.sectionDao()

    fun sections(collectionId: Long): Flow<List<SectionSummary>> = dao.observeSummaries(collectionId)
    fun section(id: Long): Flow<Section?> = dao.observeSection(id)
    fun sectionResources(sectionId: Long): Flow<List<Resource>> = dao.observeSectionResources(sectionId)
    fun unsorted(collectionId: Long): Flow<List<Resource>> = dao.observeUnsorted(collectionId)
    fun unsortedCount(collectionId: Long): Flow<Int> = dao.observeUnsortedCount(collectionId)

    private fun clean(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    fun addSection(collectionId: Long, no: Int, name: String) {
        viewModelScope.launch {
            val n = clean(name)
            if (n.isNotEmpty()) {
                db.withTransaction {
                    if (dao.countByNumber(collectionId, no, -1L) == 0) {
                        dao.insert(
                            Section(
                                collectionId = collectionId,
                                sectionNo = no,
                                name = n,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    }
                    Unit
                }
            }
        }
    }

    fun editSection(id: Long, collectionId: Long, no: Int, name: String) {
        viewModelScope.launch {
            val n = clean(name)
            if (n.isNotEmpty()) {
                db.withTransaction {
                    if (dao.countByNumber(collectionId, no, id) == 0) {
                        dao.update(id, no, n)
                    }
                    Unit
                }
            }
        }
    }

    // Files inside are kept: they move to "Unsorted".
    fun deleteSection(id: Long) {
        viewModelScope.launch {
            db.withTransaction {
                dao.unassign(id)
                dao.deleteRow(id)
                Unit
            }
        }
    }

    fun moveResource(resourceId: Long, sectionId: Long?) {
        viewModelScope.launch { dao.assign(resourceId, sectionId) }
    }
}

// ---------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------
@Composable
fun CreateCollectionDialog(
    takenNames: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String, Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var useSections by rememberSaveable { mutableStateOf(false) }
    val clean = name.trim()
    val duplicate = clean.isNotEmpty() &&
        takenNames.any { it.trim().equals(clean, ignoreCase = true) }

    DialogFrame(
        title = "New collection",
        subtitle = "For example: Lecture notes",
        confirmText = "Create",
        confirmEnabled = clean.isNotEmpty() && !duplicate,
        destructive = false,
        onDismiss = onDismiss,
        onConfirm = { onCreate(clean, useSections) }
    ) {
        Column {
            FieldBox(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                placeholder = "Collection name"
            )
            if (duplicate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "This name is already used here.",
                    color = if (LocalDark.current) DangerColorDark else DangerColor,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Organise into sections",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Each section has a number and a name. Examples: lecture notes split into 1 Motion, 2 Forces; a textbook split into units.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = useSections,
                    onCheckedChange = { useSections = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Forest,
                        checkedThumbColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun SectionDialog(
    title: String,
    initialNo: Int,
    initialName: String,
    confirmText: String,
    takenNumbers: List<Int>,
    onDismiss: () -> Unit,
    onConfirm: (Int, String) -> Unit
) {
    var noText by rememberSaveable { mutableStateOf(initialNo.toString()) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    val no = noText.toIntOrNull()
    val clean = name.trim()
    val duplicate = no != null && no in takenNumbers

    DialogFrame(
        title = title,
        subtitle = "For example: 3 and Thermodynamics",
        confirmText = confirmText,
        confirmEnabled = no != null && clean.isNotEmpty() && !duplicate,
        destructive = false,
        onDismiss = onDismiss,
        onConfirm = { if (no != null) onConfirm(no, clean) }
    ) {
        Column {
            FieldBox(
                value = noText,
                onValueChange = { if (it.length <= 4) noText = it.filter { c -> c.isDigit() } },
                placeholder = "Number (1, 2, 3...)",
                keyboardType = KeyboardType.Number
            )
            Spacer(Modifier.height(8.dp))
            FieldBox(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                placeholder = "Section name"
            )
            if (duplicate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "This number is already used here.",
                    color = if (LocalDark.current) DangerColorDark else DangerColor,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun PickRow(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp)
    )
}

@Composable
private fun MoveDialog(
    sections: List<SectionSummary>,
    currentSectionId: Long?,
    onDismiss: () -> Unit,
    onPick: (Long?) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {
            Text(
                "Move to",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            sections.forEach { s ->
                if (s.id != currentSectionId) {
                    PickRow("${s.sectionNo}. ${s.name}") { onPick(s.id) }
                }
            }
            if (currentSectionId != null) {
                PickRow("Unsorted") { onPick(null) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Cancel",
                color = Muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Screens
// ---------------------------------------------------------------------------

// Shows the normal file list, or the section list when the collection uses sections.
@Composable
fun CollectionRouter(
    vm: LibraryViewModel,
    collectionId: Long,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit,
    onOpenSection: (Long) -> Unit,
    onOpenUnsorted: () -> Unit
) {
    val flow = remember(collectionId) { vm.collection(collectionId) }
    val collection by flow.collectAsState(initial = null)
    val c = collection
    if (c == null) {
        Box(modifier = Modifier.fillMaxSize())
    } else if (c.useSections) {
        SectionsScreen(
            collectionId = collectionId,
            collectionName = c.name,
            onBack = onBack,
            onOpenSection = onOpenSection,
            onOpenUnsorted = onOpenUnsorted
        )
    } else {
        CollectionScreen(
            vm = vm,
            collectionId = collectionId,
            onBack = onBack,
            onOpenReader = onOpenReader
        )
    }
}

@Composable
private fun SectionsScreen(
    collectionId: Long,
    collectionName: String,
    onBack: () -> Unit,
    onOpenSection: (Long) -> Unit,
    onOpenUnsorted: () -> Unit
) {
    val svm: SectionViewModel = viewModel()
    val sectionFlow = remember(collectionId) { svm.sections(collectionId) }
    val unsortedFlow = remember(collectionId) { svm.unsortedCount(collectionId) }
    val sections by sectionFlow.collectAsState(initial = null)
    val unsortedCount by unsortedFlow.collectAsState(initial = 0)

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SectionSummary?>(null) }
    var deleting by remember { mutableStateOf<SectionSummary?>(null) }
    val list = sections ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        DetailHeader(title = collectionName, subtitle = "Sections", onBack = onBack)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            if (sections != null && list.isEmpty() && unsortedCount == 0) {
                EmptyCard(
                    title = "No sections yet",
                    text = "Add a section for each chapter or unit, for example 1. Motion."
                )
                Spacer(Modifier.height(14.dp))
            }
            if (unsortedCount > 0) {
                ListRow(
                    title = "Unsorted",
                    subtitle = countText(unsortedCount, "resource"),
                    icon = AppIconKind.Document,
                    tint = tintFor(2),
                    onClick = onOpenUnsorted
                )
                Spacer(Modifier.height(10.dp))
            }
            list.forEach { s ->
                ListRow(
                    title = "${s.sectionNo}. ${s.name}",
                    subtitle = countText(s.resourceCount, "resource"),
                    icon = AppIconKind.Books,
                    tint = tintFor(0),
                    onClick = { onOpenSection(s.id) },
                    menu = listOf(
                        MenuAction("Edit section") { editing = s },
                        MenuAction("Delete section") { deleting = s }
                    )
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Add a section", AppIconKind.Add) { adding = true }
            Spacer(Modifier.height(130.dp))
        }
    }

    if (adding) {
        SectionDialog(
            title = "New section",
            initialNo = (list.maxOfOrNull { it.sectionNo } ?: 0) + 1,
            initialName = "",
            confirmText = "Create",
            takenNumbers = list.map { it.sectionNo },
            onDismiss = { adding = false },
            onConfirm = { no, name ->
                svm.addSection(collectionId, no, name)
                adding = false
            }
        )
    }
    val editTarget = editing
    if (editTarget != null) {
        SectionDialog(
            title = "Edit section",
            initialNo = editTarget.sectionNo,
            initialName = editTarget.name,
            confirmText = "Save",
            takenNumbers = list.filter { it.id != editTarget.id }.map { it.sectionNo },
            onDismiss = { editing = null },
            onConfirm = { no, name ->
                svm.editSection(editTarget.id, collectionId, no, name)
                editing = null
            }
        )
    }
    val deleteTarget = deleting
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "Delete section?",
            message = "\"${deleteTarget.name}\" will be removed. Its files are kept and move to Unsorted.",
            confirmText = "Delete section",
            onDismiss = { deleting = null },
            onConfirm = {
                svm.deleteSection(deleteTarget.id)
                deleting = null
            }
        )
    }
}

@Composable
fun SectionScreen(
    vm: LibraryViewModel,
    sectionId: Long,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit
) {
    val svm: SectionViewModel = viewModel()
    val flow = remember(sectionId) { svm.section(sectionId) }
    val section by flow.collectAsState(initial = null)
    val s = section
    if (s == null) {
        Box(modifier = Modifier.fillMaxSize())
    } else {
        SectionFiles(
            vm = vm,
            svm = svm,
            title = "${s.sectionNo}. ${s.name}",
            collectionId = s.collectionId,
            sectionId = s.id,
            onBack = onBack,
            onOpenReader = onOpenReader
        )
    }
}

@Composable
fun UnsortedScreen(
    vm: LibraryViewModel,
    collectionId: Long,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit
) {
    val svm: SectionViewModel = viewModel()
    SectionFiles(
        vm = vm,
        svm = svm,
        title = "Unsorted",
        collectionId = collectionId,
        sectionId = null,
        onBack = onBack,
        onOpenReader = onOpenReader
    )
}

@Composable
private fun SectionFiles(
    vm: LibraryViewModel,
    svm: SectionViewModel,
    title: String,
    collectionId: Long,
    sectionId: Long?,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit
) {
    val context = LocalContext.current
    val resourceFlow = remember(collectionId, sectionId) {
        if (sectionId != null) svm.sectionResources(sectionId) else svm.unsorted(collectionId)
    }
    val sectionsFlow = remember(collectionId) { svm.sections(collectionId) }
    val resources by resourceFlow.collectAsState(initial = null)
    val sections by sectionsFlow.collectAsState(initial = emptyList())

    var renaming by remember { mutableStateOf<Resource?>(null) }
    var deleting by remember { mutableStateOf<Resource?>(null) }
    var moving by remember { mutableStateOf<Resource?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            vm.importFiles(collectionId, uris, sectionId) { result ->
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
        DetailHeader(title = title, subtitle = "Resources", onBack = onBack)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            val current = resources
            if (current != null && current.isEmpty()) {
                EmptyCard(
                    title = "No resources yet",
                    text = if (sectionId != null) {
                        "Import PDF, JPEG, PNG or WebP files into this section."
                    } else {
                        "Files that are not in a section appear here."
                    }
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
                        MenuAction("Move to section") { moving = resource },
                        MenuAction("Move to Trash") { deleting = resource }
                    )
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            if (sectionId != null) {
                PrimaryButton("Import files", AppIconKind.Cloud) {
                    picker.launch(
                        arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                    )
                }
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
    val moveTarget = moving
    if (moveTarget != null) {
        MoveDialog(
            sections = sections,
            currentSectionId = moveTarget.sectionId,
            onDismiss = { moving = null },
            onPick = { target ->
                svm.moveResource(moveTarget.id, target)
                moving = null
            }
        )
    }
}