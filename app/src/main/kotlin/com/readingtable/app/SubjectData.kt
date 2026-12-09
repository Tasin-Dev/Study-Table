
package com.readingtable.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

// ---------------------------------------------------------------------------
// Subject table
// ---------------------------------------------------------------------------
@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int,
    val sortOrder: Int,
    val createdAt: Long
)

// ---------------------------------------------------------------------------
// Collection table
// Each collection belongs to one subject.
// Deleting a subject also deletes its collections.
// ---------------------------------------------------------------------------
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
    indices = [Index(value = ["subjectId"])]
)
data class Collection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val sortOrder: Int,
    val createdAt: Long
)

// ---------------------------------------------------------------------------
// Subject queries
// ---------------------------------------------------------------------------
@Dao
interface SubjectDao {

    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<Subject>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM subjects")
    suspend fun maxSortOrder(): Int

    @Query(
        "SELECT COUNT(*) FROM subjects " +
        "WHERE LOWER(name) = LOWER(:name)"
    )
    suspend fun countByName(name: String): Int

    @Query(
        "SELECT COUNT(*) FROM subjects " +
        "WHERE LOWER(name) = LOWER(:name) AND id != :excludeId"
    )
    suspend fun countByNameExcept(name: String, excludeId: Long): Int

    @Query("UPDATE subjects SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String): Int

    @Query("UPDATE subjects SET colorIndex = :colorIndex WHERE id = :id")
    suspend fun updateColor(id: Long, colorIndex: Int): Int

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM subjects WHERE id = :id")
    suspend fun exists(id: Long): Int

    @Insert
    suspend fun insert(subject: Subject): Long
}

// ---------------------------------------------------------------------------
// Collection queries
// ---------------------------------------------------------------------------
@Dao
interface CollectionDao {

    @Query(
        "SELECT * FROM collections " +
        "WHERE subjectId = :subjectId " +
        "ORDER BY sortOrder ASC, id ASC"
    )
    fun observeForSubject(subjectId: Long): Flow<List<Collection>>

    @Query(
        "SELECT COALESCE(MAX(sortOrder), -1) FROM collections " +
        "WHERE subjectId = :subjectId"
    )
    suspend fun maxSortOrder(subjectId: Long): Int

    @Query(
        "SELECT COUNT(*) FROM collections " +
        "WHERE subjectId = :subjectId " +
        "AND LOWER(name) = LOWER(:name)"
    )
    suspend fun countByName(subjectId: Long, name: String): Int

    @Query(
        "SELECT COUNT(*) FROM collections " +
        "WHERE subjectId = :subjectId " +
        "AND LOWER(name) = LOWER(:name) " +
        "AND id != :excludeId"
    )
    suspend fun countByNameExcept(
        subjectId: Long,
        name: String,
        excludeId: Long
    ): Int

    @Insert
    suspend fun insert(collection: Collection): Long

    @Query(
        "UPDATE collections SET name = :name " +
        "WHERE id = :collectionId AND subjectId = :subjectId"
    )
    suspend fun rename(
        collectionId: Long,
        subjectId: Long,
        name: String
    ): Int

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}

// ---------------------------------------------------------------------------
// Database and migration
// ---------------------------------------------------------------------------
@Database(
    entities = [Subject::class, Collection::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun subjectDao(): SubjectDao
    abstract fun collectionDao(): CollectionDao

    companion object {

        @Volatile
        private var instance: AppDatabase? = null

        // Version 1 -> 2:
        // Create the collections table without changing existing subjects.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS collections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        subjectId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(subjectId)
                            REFERENCES subjects(id)
                            ON UPDATE NO ACTION
                            ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    index_collections_subjectId
                    ON collections(subjectId)
                    """.trimIndent()
                )
            }
        }

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reading_table.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Repository
// ---------------------------------------------------------------------------
class SubjectRepository(
    private val subjectDao: SubjectDao,
    private val collectionDao: CollectionDao
) {

    val subjects: Flow<List<Subject>> = subjectDao.observeAll()

    fun collectionsFor(subjectId: Long): Flow<List<Collection>> {
        return collectionDao.observeForSubject(subjectId)
    }

    // Subjects

    suspend fun createSubject(name: String, colorIndex: Int): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        if (subjectDao.countByName(cleanName) > 0) return false

        subjectDao.insert(
            Subject(
                name = cleanName,
                colorIndex = colorIndex,
                sortOrder = subjectDao.maxSortOrder() + 1,
                createdAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun renameSubject(id: Long, name: String): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        if (subjectDao.countByNameExcept(cleanName, id) > 0) {
            return false
        }

        return subjectDao.rename(id, cleanName) > 0
    }

    suspend fun updateSubjectColor(
        id: Long,
        colorIndex: Int
    ): Boolean {
        return subjectDao.updateColor(id, colorIndex) > 0
    }

    suspend fun deleteSubject(id: Long) {
        subjectDao.deleteById(id)
    }

    // Collections

    suspend fun createCollection(
        subjectId: Long,
        name: String
    ): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        if (subjectDao.exists(subjectId) == 0) return false

        if (collectionDao.countByName(subjectId, cleanName) > 0) {
            return false
        }

        collectionDao.insert(
            Collection(
                subjectId = subjectId,
                name = cleanName,
                sortOrder = collectionDao.maxSortOrder(subjectId) + 1,
                createdAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun renameCollection(
        collectionId: Long,
        subjectId: Long,
        name: String
    ): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        if (
            collectionDao.countByNameExcept(
                subjectId,
                cleanName,
                collectionId
            ) > 0
        ) {
            return false
        }

        return collectionDao.rename(
            collectionId,
            subjectId,
            cleanName
        ) > 0
    }

    suspend fun deleteCollection(id: Long) {
        collectionDao.deleteById(id)
    }
}
