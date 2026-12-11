package com.readingtable.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

// ===========================================================================
// Tables
// ===========================================================================

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int,
    val sortOrder: Int,
    val createdAt: Long,
    val deletedAt: Long? = null
)

// Named StudyCollection so it never clashes with kotlin.collections.Collection.
@Entity(
    tableName = "collections",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class StudyCollection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val sortOrder: Int,
    val createdAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "resources",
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
data class Resource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val name: String,
    val kind: String,          // "pdf" or "image"
    val storedName: String,    // file name inside app-private storage
    val sizeBytes: Long,
    val pageCount: Int,
    val lastPage: Int = 0,
    val lastOpenedAt: Long? = null,
    val createdAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "bookmarks",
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
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val resourceId: Long,
    val pageIndex: Int,
    val createdAt: Long
)

// Chapters are metadata only (a title and a start page). The file is never split.
@Entity(
    tableName = "chapters",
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
data class Chapter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val resourceId: Long,
    val title: String,
    val startPage: Int
)

// ===========================================================================
// Query result shapes
// ===========================================================================

data class SubjectSummary(
    val id: Long,
    val name: String,
    val colorIndex: Int,
    val collectionCount: Int,
    val resourceCount: Int
)

data class CollectionSummary(
    val id: Long,
    val subjectId: Long,
    val name: String,
    val resourceCount: Int
)

data class RecentResource(
    val id: Long,
    val name: String,
    val pageCount: Int,
    val lastPage: Int,
    val collectionName: String,
    val subjectName: String
)

data class BookmarkItem(
    val id: Long,
    val resourceId: Long,
    val pageIndex: Int,
    val resourceName: String,
    val createdAt: Long
)

data class SearchHit(
    val id: Long,
    val title: String,
    val subtitle: String,
    val page: Int
)

data class SearchResults(
    val collections: List<SearchHit>,
    val resources: List<SearchHit>,
    val chapters: List<SearchHit>
) {
    val isEmpty: Boolean
        get() = collections.isEmpty() && resources.isEmpty() && chapters.isEmpty()
}

data class ImportResult(val imported: Int, val failed: Int)

// ===========================================================================
// Queries
// ===========================================================================

@Dao
interface LibraryDao {

    // ---------------- Subjects ----------------

    @Query(
        """
        SELECT s.id AS id, s.name AS name, s.colorIndex AS colorIndex,
          (SELECT COUNT(*) FROM collections c
             WHERE c.subjectId = s.id AND c.deletedAt IS NULL) AS collectionCount,
          (SELECT COUNT(*) FROM resources r
             INNER JOIN collections c2 ON r.collectionId = c2.id
             WHERE c2.subjectId = s.id AND c2.deletedAt IS NULL
               AND r.deletedAt IS NULL) AS resourceCount
        FROM subjects s
        WHERE s.deletedAt IS NULL
        ORDER BY s.sortOrder ASC, s.id ASC
        """
    )
    fun observeSubjectSummaries(): Flow<List<SubjectSummary>>

    @Query("SELECT * FROM subjects WHERE deletedAt IS NULL ORDER BY sortOrder ASC, id ASC")
    suspend fun activeSubjects(): List<Subject>

    @Query("SELECT * FROM subjects WHERE id = :id")
    fun observeSubject(id: Long): Flow<Subject?>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubject(id: Long): Subject?

    @Query("SELECT * FROM subjects WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrashedSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM subjects WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    suspend fun trashedSubjects(): List<Subject>

    @Query(
        """
        SELECT COUNT(*) FROM subjects
        WHERE deletedAt IS NULL AND LOWER(name) = LOWER(:name) AND id != :excludeId
        """
    )
    suspend fun countActiveSubjectsByName(name: String, excludeId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM subjects")
    suspend fun maxSubjectOrder(): Int

    @Insert
    suspend fun insertSubject(subject: Subject): Long

    @Query("UPDATE subjects SET name = :name WHERE id = :id")
    suspend fun renameSubject(id: Long, name: String)

    @Query("UPDATE subjects SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setSubjectDeleted(id: Long, deletedAt: Long?)

    @Query("UPDATE subjects SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSubjectOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteSubjectRow(id: Long)

    @Query(
        """
        DELETE FROM bookmarks WHERE resourceId IN (
          SELECT r.id FROM resources r
          INNER JOIN collections c ON r.collectionId = c.id
          WHERE c.subjectId = :subjectId)
        """
    )
    suspend fun deleteBookmarksOfSubject(subjectId: Long)

    @Query(
        """
        DELETE FROM chapters WHERE resourceId IN (
          SELECT r.id FROM resources r
          INNER JOIN collections c ON r.collectionId = c.id
          WHERE c.subjectId = :subjectId)
        """
    )
    suspend fun deleteChaptersOfSubject(subjectId: Long)

    @Query(
        """
        DELETE FROM resources WHERE collectionId IN (
          SELECT id FROM collections WHERE subjectId = :subjectId)
        """
    )
    suspend fun deleteResourcesOfSubject(subjectId: Long)

    @Query("DELETE FROM collections WHERE subjectId = :subjectId")
    suspend fun deleteCollectionsOfSubject(subjectId: Long)

    @Query(
        """
        SELECT r.storedName FROM resources r
        INNER JOIN collections c ON r.collectionId = c.id
        WHERE c.subjectId = :subjectId
        """
    )
    suspend fun storedNamesOfSubject(subjectId: Long): List<String>

    // ---------------- Collections ----------------

    @Query(
        """
        SELECT c.id AS id, c.subjectId AS subjectId, c.name AS name,
          (SELECT COUNT(*) FROM resources r
             WHERE r.collectionId = c.id AND r.deletedAt IS NULL) AS resourceCount
        FROM collections c
        WHERE c.subjectId = :subjectId AND c.deletedAt IS NULL
        ORDER BY c.sortOrder ASC, c.id ASC
        """
    )
    fun observeCollectionSummaries(subjectId: Long): Flow<List<CollectionSummary>>

    @Query("SELECT * FROM collections WHERE id = :id")
    fun observeCollection(id: Long): Flow<StudyCollection?>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun getCollection(id: Long): StudyCollection?

    @Query(
        """
        SELECT c.* FROM collections c
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE c.deletedAt IS NOT NULL AND s.deletedAt IS NULL
        ORDER BY c.deletedAt DESC
        """
    )
    fun observeTrashedCollections(): Flow<List<StudyCollection>>

    @Query(
        """
        SELECT c.* FROM collections c
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE c.deletedAt IS NOT NULL AND s.deletedAt IS NULL
        ORDER BY c.deletedAt DESC
        """
    )
    suspend fun trashedCollections(): List<StudyCollection>

    @Query(
        """
        SELECT COUNT(*) FROM collections
        WHERE subjectId = :subjectId AND deletedAt IS NULL
          AND LOWER(name) = LOWER(:name) AND id != :excludeId
        """
    )
    suspend fun countActiveCollectionsByName(subjectId: Long, name: String, excludeId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM collections WHERE subjectId = :subjectId")
    suspend fun maxCollectionOrder(subjectId: Long): Int

    @Insert
    suspend fun insertCollection(collection: StudyCollection): Long

    @Query("UPDATE collections SET name = :name WHERE id = :id")
    suspend fun renameCollection(id: Long, name: String)

    @Query("UPDATE collections SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setCollectionDeleted(id: Long, deletedAt: Long?)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollectionRow(id: Long)

    @Query(
        """
        DELETE FROM bookmarks WHERE resourceId IN (
          SELECT id FROM resources WHERE collectionId = :collectionId)
        """
    )
    suspend fun deleteBookmarksOfCollection(collectionId: Long)

    @Query(
        """
        DELETE FROM chapters WHERE resourceId IN (
          SELECT id FROM resources WHERE collectionId = :collectionId)
        """
    )
    suspend fun deleteChaptersOfCollection(collectionId: Long)

    @Query("DELETE FROM resources WHERE collectionId = :collectionId")
    suspend fun deleteResourcesOfCollection(collectionId: Long)

    @Query("SELECT storedName FROM resources WHERE collectionId = :collectionId")
    suspend fun storedNamesOfCollection(collectionId: Long): List<String>

    // ---------------- Resources ----------------

    @Query(
        """
        SELECT * FROM resources
        WHERE collectionId = :collectionId AND deletedAt IS NULL
        ORDER BY createdAt ASC, id ASC
        """
    )
    fun observeResources(collectionId: Long): Flow<List<Resource>>

    @Query("SELECT * FROM resources WHERE id = :id")
    suspend fun getResource(id: Long): Resource?

    @Query(
        """
        SELECT r.* FROM resources r
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NOT NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
        ORDER BY r.deletedAt DESC
        """
    )
    fun observeTrashedResources(): Flow<List<Resource>>

    @Query(
        """
        SELECT r.* FROM resources r
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NOT NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
        ORDER BY r.deletedAt DESC
        """
    )
    suspend fun trashedResources(): List<Resource>

    @Insert
    suspend fun insertResource(resource: Resource): Long

    @Query("UPDATE resources SET name = :name WHERE id = :id")
    suspend fun renameResource(id: Long, name: String)

    @Query("UPDATE resources SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setResourceDeleted(id: Long, deletedAt: Long?)

    @Query("UPDATE resources SET lastOpenedAt = :time WHERE id = :id")
    suspend fun setLastOpened(id: Long, time: Long)

    @Query("UPDATE resources SET lastPage = :page WHERE id = :id")
    suspend fun setLastPage(id: Long, page: Int)

    @Query("DELETE FROM resources WHERE id = :id")
    suspend fun deleteResourceRow(id: Long)

    @Query("DELETE FROM bookmarks WHERE resourceId = :resourceId")
    suspend fun deleteBookmarksOfResource(resourceId: Long)

    @Query("DELETE FROM chapters WHERE resourceId = :resourceId")
    suspend fun deleteChaptersOfResource(resourceId: Long)

    @Query("SELECT storedName FROM resources WHERE id = :id")
    suspend fun storedNameOfResource(id: Long): String?

    @Query(
        """
        SELECT r.id AS id, r.name AS name, r.pageCount AS pageCount, r.lastPage AS lastPage,
               c.name AS collectionName, s.name AS subjectName
        FROM resources r
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
          AND r.lastOpenedAt IS NOT NULL
        ORDER BY r.lastOpenedAt DESC
        LIMIT 1
        """
    )
    fun observeRecent(): Flow<RecentResource?>

    // ---------------- Bookmarks ----------------

    @Query("SELECT * FROM bookmarks WHERE resourceId = :resourceId ORDER BY pageIndex ASC")
    fun observeBookmarks(resourceId: Long): Flow<List<Bookmark>>

    @Query(
        """
        SELECT b.id AS id, b.resourceId AS resourceId, b.pageIndex AS pageIndex,
               r.name AS resourceName, b.createdAt AS createdAt
        FROM bookmarks b
        INNER JOIN resources r ON b.resourceId = r.id
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
        ORDER BY b.createdAt DESC
        """
    )
    fun observeAllBookmarks(): Flow<List<BookmarkItem>>

    @Query("SELECT id FROM bookmarks WHERE resourceId = :resourceId AND pageIndex = :page LIMIT 1")
    suspend fun bookmarkIdAt(resourceId: Long, page: Int): Long?

    @Insert
    suspend fun insertBookmark(bookmark: Bookmark): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    // ---------------- Chapters ----------------

    @Query("SELECT * FROM chapters WHERE resourceId = :resourceId ORDER BY startPage ASC, id ASC")
    fun observeChapters(resourceId: Long): Flow<List<Chapter>>

    @Insert
    suspend fun insertChapter(chapter: Chapter): Long

    @Query("DELETE FROM chapters WHERE id = :id")
    suspend fun deleteChapter(id: Long)

    // ---------------- Search (structure and chapter titles) ----------------

    @Query(
        """
        SELECT c.id AS id, c.name AS title, s.name AS subtitle, 0 AS page
        FROM collections c
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE c.deletedAt IS NULL AND s.deletedAt IS NULL
          AND c.name LIKE '%' || :q || '%'
        ORDER BY c.name ASC
        LIMIT 30
        """
    )
    suspend fun searchCollections(q: String): List<SearchHit>

    @Query(
        """
        SELECT r.id AS id, r.name AS title, s.name || ' / ' || c.name AS subtitle, 0 AS page
        FROM resources r
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
          AND r.name LIKE '%' || :q || '%'
        ORDER BY r.name ASC
        LIMIT 30
        """
    )
    suspend fun searchResources(q: String): List<SearchHit>

    @Query(
        """
        SELECT ch.resourceId AS id, ch.title AS title, r.name AS subtitle,
               ch.startPage AS page
        FROM chapters ch
        INNER JOIN resources r ON ch.resourceId = r.id
        INNER JOIN collections c ON r.collectionId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE r.deletedAt IS NULL AND c.deletedAt IS NULL AND s.deletedAt IS NULL
          AND ch.title LIKE '%' || :q || '%'
        ORDER BY ch.title ASC
        LIMIT 30
        """
    )
    suspend fun searchChapters(q: String): List<SearchHit>
}

// ===========================================================================
// Database
// ===========================================================================

@Database(
    entities = [
        Subject::class,
        StudyCollection::class,
        Resource::class,
        Bookmark::class,
        Chapter::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reading_table.db"
                )
                    // Development stage only: any version change recreates the tables.
                    // Real migrations replace this before the app holds data that matters.
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

// ===========================================================================
// Repository (database + app-private file storage)
// ===========================================================================

class LibraryRepository(private val context: Context, private val db: AppDatabase) {

    private val dao = db.libraryDao()

    private val storageDir: File
        get() = File(context.filesDir, "resources").also { it.mkdirs() }

    fun fileFor(storedName: String): File = File(storageDir, storedName)

    private fun now(): Long = System.currentTimeMillis()

    private fun cleanName(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    // ---------------- Observing ----------------

    fun subjectSummaries(): Flow<List<SubjectSummary>> = dao.observeSubjectSummaries()
    fun subject(id: Long): Flow<Subject?> = dao.observeSubject(id)
    fun collections(subjectId: Long): Flow<List<CollectionSummary>> =
        dao.observeCollectionSummaries(subjectId)
    fun collection(id: Long): Flow<StudyCollection?> = dao.observeCollection(id)
    fun resources(collectionId: Long): Flow<List<Resource>> = dao.observeResources(collectionId)
    fun recent(): Flow<RecentResource?> = dao.observeRecent()
    fun allBookmarks(): Flow<List<BookmarkItem>> = dao.observeAllBookmarks()
    fun bookmarks(resourceId: Long): Flow<List<Bookmark>> = dao.observeBookmarks(resourceId)
    fun chapters(resourceId: Long): Flow<List<Chapter>> = dao.observeChapters(resourceId)
    fun trashedSubjects(): Flow<List<Subject>> = dao.observeTrashedSubjects()
    fun trashedCollections(): Flow<List<StudyCollection>> = dao.observeTrashedCollections()
    fun trashedResources(): Flow<List<Resource>> = dao.observeTrashedResources()

    suspend fun getResource(id: Long): Resource? = dao.getResource(id)

    // ---------------- Subjects ----------------

    suspend fun createSubject(name: String, colorIndex: Int): Boolean {
        val clean = cleanName(name)
        if (clean.isEmpty()) return false
        return db.withTransaction {
            if (dao.countActiveSubjectsByName(clean, -1L) > 0) {
                false
            } else {
                val next = dao.maxSubjectOrder() + 1
                dao.insertSubject(
                    Subject(name = clean, colorIndex = colorIndex, sortOrder = next, createdAt = now())
                )
                true
            }
        }
    }

    suspend fun renameSubject(id: Long, name: String): Boolean {
        val clean = cleanName(name)
        if (clean.isEmpty()) return false
        return db.withTransaction {
            if (dao.countActiveSubjectsByName(clean, id) > 0) {
                false
            } else {
                dao.renameSubject(id, clean)
                true
            }
        }
    }

    suspend fun trashSubject(id: Long) {
        dao.setSubjectDeleted(id, now())
    }

    suspend fun restoreSubject(id: Long) {
        db.withTransaction {
            val subject = dao.getSubject(id)
            if (subject != null) {
                var name = subject.name
                while (dao.countActiveSubjectsByName(name, id) > 0) {
                    name = "$name (restored)"
                }
                if (name != subject.name) dao.renameSubject(id, name)
                val next = dao.maxSubjectOrder() + 1
                dao.setSubjectOrder(id, next)
                dao.setSubjectDeleted(id, null)
            }
        }
    }

    suspend fun deleteSubjectForever(id: Long) {
        val files = dao.storedNamesOfSubject(id)
        db.withTransaction {
            dao.deleteBookmarksOfSubject(id)
            dao.deleteChaptersOfSubject(id)
            dao.deleteResourcesOfSubject(id)
            dao.deleteCollectionsOfSubject(id)
            dao.deleteSubjectRow(id)
        }
        deleteFiles(files)
    }

    // delta = -1 moves the subject up the list, +1 moves it down.
    suspend fun moveSubject(id: Long, delta: Int) {
        db.withTransaction {
            val list = dao.activeSubjects().toMutableList()
            val from = list.indexOfFirst { it.id == id }
            val to = from + delta
            if (from >= 0 && to >= 0 && to < list.size) {
                val item = list.removeAt(from)
                list.add(to, item)
                list.forEachIndexed { index, subject ->
                    dao.setSubjectOrder(subject.id, index)
                }
            }
        }
    }

    // ---------------- Collections ----------------

    suspend fun createCollection(subjectId: Long, name: String): Boolean {
        val clean = cleanName(name)
        if (clean.isEmpty()) return false
        return db.withTransaction {
            if (dao.countActiveCollectionsByName(subjectId, clean, -1L) > 0) {
                false
            } else {
                val next = dao.maxCollectionOrder(subjectId) + 1
                dao.insertCollection(
                    StudyCollection(
                        subjectId = subjectId,
                        name = clean,
                        sortOrder = next,
                        createdAt = now()
                    )
                )
                true
            }
        }
    }

    suspend fun renameCollection(id: Long, name: String): Boolean {
        val clean = cleanName(name)
        if (clean.isEmpty()) return false
        return db.withTransaction {
            val existing = dao.getCollection(id)
            if (existing == null) {
                false
            } else if (dao.countActiveCollectionsByName(existing.subjectId, clean, id) > 0) {
                false
            } else {
                dao.renameCollection(id, clean)
                true
            }
        }
    }

    suspend fun trashCollection(id: Long) {
        dao.setCollectionDeleted(id, now())
    }

    suspend fun restoreCollection(id: Long) {
        db.withTransaction {
            val collection = dao.getCollection(id)
            if (collection != null) {
                var name = collection.name
                while (dao.countActiveCollectionsByName(collection.subjectId, name, id) > 0) {
                    name = "$name (restored)"
                }
                if (name != collection.name) dao.renameCollection(id, name)
                dao.setCollectionDeleted(id, null)
            }
        }
    }

    suspend fun deleteCollectionForever(id: Long) {
        val files = dao.storedNamesOfCollection(id)
        db.withTransaction {
            dao.deleteBookmarksOfCollection(id)
            dao.deleteChaptersOfCollection(id)
            dao.deleteResourcesOfCollection(id)
            dao.deleteCollectionRow(id)
        }
        deleteFiles(files)
    }

    // ---------------- Resources ----------------

    suspend fun renameResource(id: Long, name: String) {
        val clean = cleanName(name)
        if (clean.isNotEmpty()) dao.renameResource(id, clean)
    }

    suspend fun trashResource(id: Long) {
        dao.setResourceDeleted(id, now())
    }

    suspend fun restoreResource(id: Long) {
        dao.setResourceDeleted(id, null)
    }

    suspend fun deleteResourceForever(id: Long) {
        val file = dao.storedNameOfResource(id)
        db.withTransaction {
            dao.deleteBookmarksOfResource(id)
            dao.deleteChaptersOfResource(id)
            dao.deleteResourceRow(id)
        }
        if (file != null) deleteFiles(listOf(file))
    }

    suspend fun emptyTrash() {
        dao.trashedSubjects().forEach { deleteSubjectForever(it.id) }
        dao.trashedCollections().forEach { deleteCollectionForever(it.id) }
        dao.trashedResources().forEach { deleteResourceForever(it.id) }
    }

    private suspend fun deleteFiles(names: List<String>) {
        withContext(Dispatchers.IO) {
            names.forEach { File(storageDir, it).delete() }
        }
    }

    // ---------------- Importing (Storage Access Framework) ----------------

    suspend fun importFiles(collectionId: Long, uris: List<Uri>): ImportResult {
        return withContext(Dispatchers.IO) {
            var imported = 0
            var failed = 0
            for (uri in uris) {
                if (importOne(collectionId, uri)) imported++ else failed++
            }
            ImportResult(imported, failed)
        }
    }

    private suspend fun importOne(collectionId: Long, uri: Uri): Boolean {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase()
        val kind: String
        val extension: String
        when (mime) {
            "application/pdf" -> { kind = "pdf"; extension = "pdf" }
            "image/jpeg", "image/jpg" -> { kind = "image"; extension = "jpg" }
            "image/png" -> { kind = "image"; extension = "png" }
            "image/webp" -> { kind = "image"; extension = "webp" }
            else -> return false
        }

        var displayName = "Untitled"
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && !cursor.isNull(index)) displayName = cursor.getString(index)
                }
            }
        } catch (e: Exception) {
            // keep the default name
        }

        val storedName = UUID.randomUUID().toString() + "." + extension
        val target = File(storageDir, storedName)
        try {
            val input = resolver.openInputStream(uri)
            if (input == null) return false
            input.use { source ->
                target.outputStream().use { out -> source.copyTo(out) }
            }
        } catch (e: Exception) {
            target.delete()
            return false
        }

        val pages = if (kind == "pdf") countPdfPages(target) else countImagePages(target)
        if (pages <= 0) {
            target.delete()
            return false
        }

        val baseName = displayName.substringBeforeLast('.', displayName).ifBlank { "Untitled" }
        dao.insertResource(
            Resource(
                collectionId = collectionId,
                name = cleanName(baseName),
                kind = kind,
                storedName = storedName,
                sizeBytes = target.length(),
                pageCount = pages,
                createdAt = now()
            )
        )
        return true
    }

    private fun countPdfPages(file: File): Int {
        return try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(descriptor)
                val count = renderer.pageCount
                renderer.close()
                count
            } finally {
                descriptor.close()
            }
        } catch (e: Exception) {
            -1
        }
    }

    private fun countImagePages(file: File): Int {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return if (options.outWidth > 0 && options.outHeight > 0) 1 else -1
    }

    // ---------------- Reading state ----------------

    suspend fun markOpened(resourceId: Long) {
        dao.setLastOpened(resourceId, now())
    }

    suspend fun saveLastPage(resourceId: Long, page: Int) {
        dao.setLastPage(resourceId, page)
    }

    suspend fun toggleBookmark(resourceId: Long, page: Int) {
        db.withTransaction {
            val existing = dao.bookmarkIdAt(resourceId, page)
            if (existing != null) {
                dao.deleteBookmark(existing)
            } else {
                dao.insertBookmark(
                    Bookmark(resourceId = resourceId, pageIndex = page, createdAt = now())
                )
            }
        }
    }

    suspend fun deleteBookmark(id: Long) {
        dao.deleteBookmark(id)
    }

    suspend fun addChapter(resourceId: Long, title: String, startPage: Int) {
        val clean = cleanName(title)
        if (clean.isNotEmpty()) {
            dao.insertChapter(Chapter(resourceId = resourceId, title = clean, startPage = startPage))
        }
    }

    suspend fun deleteChapter(id: Long) {
        dao.deleteChapter(id)
    }

    // ---------------- Search ----------------

    suspend fun search(query: String): SearchResults {
        val q = query.trim()
        if (q.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList())
        return SearchResults(
            collections = dao.searchCollections(q),
            resources = dao.searchResources(q),
            chapters = dao.searchChapters(q)
        )
    }
}
