package com.readingtable.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// ---------------------------------------------------------------------------
// Table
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
// Queries
// ---------------------------------------------------------------------------
@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<Subject>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM subjects")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insert(subject: Subject): Long
}

// ---------------------------------------------------------------------------
// Database
// ---------------------------------------------------------------------------
@Database(entities = [Subject::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reading_table.db"
                ).build().also { instance = it }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Repository
// ---------------------------------------------------------------------------
class SubjectRepository(private val dao: SubjectDao) {
    val subjects: Flow<List<Subject>> = dao.observeAll()

    suspend fun create(name: String, colorIndex: Int) {
        val nextOrder = dao.maxSortOrder() + 1
        dao.insert(
            Subject(
                name = name.trim(),
                colorIndex = colorIndex,
                sortOrder = nextOrder,
                createdAt = System.currentTimeMillis()
            )
        )
    }
}
