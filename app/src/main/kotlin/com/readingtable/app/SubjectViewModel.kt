package com.readingtable.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LibraryRepository(application, AppDatabase.get(application))

    // null means "still loading from the database"
    private fun <T> stateOf(flow: Flow<T>): StateFlow<T?> =
        flow.map<T, T?> { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val subjects: StateFlow<List<SubjectSummary>?> = stateOf(repo.subjectSummaries())
    val recent: StateFlow<RecentResource?> = stateOf(repo.recent())
    val bookmarks: StateFlow<List<BookmarkItem>?> = stateOf(repo.allBookmarks())

    // Flows for individual screens (screens remember them by id)
    fun subject(id: Long): Flow<Subject?> = repo.subject(id)
    fun collections(subjectId: Long): Flow<List<CollectionSummary>> = repo.collections(subjectId)
    fun collection(id: Long): Flow<StudyCollection?> = repo.collection(id)
    fun resources(collectionId: Long): Flow<List<Resource>> = repo.resources(collectionId)
    fun bookmarksFor(resourceId: Long): Flow<List<Bookmark>> = repo.bookmarks(resourceId)
    fun chaptersFor(resourceId: Long): Flow<List<Chapter>> = repo.chapters(resourceId)
    fun trashedSubjects(): Flow<List<Subject>> = repo.trashedSubjects()
    fun trashedCollections(): Flow<List<StudyCollection>> = repo.trashedCollections()
    fun trashedResources(): Flow<List<Resource>> = repo.trashedResources()

    suspend fun getResource(id: Long): Resource? = repo.getResource(id)
    fun fileFor(resource: Resource): File = repo.fileFor(resource.storedName)
    suspend fun search(query: String): SearchResults = repo.search(query)

    // ---------------- Subjects ----------------
    fun createSubject(name: String, colorIndex: Int) {
        viewModelScope.launch { repo.createSubject(name, colorIndex) }
    }

    fun renameSubject(id: Long, name: String) {
        viewModelScope.launch { repo.renameSubject(id, name) }
    }

    fun trashSubject(id: Long) {
        viewModelScope.launch { repo.trashSubject(id) }
    }

    fun restoreSubject(id: Long) {
        viewModelScope.launch { repo.restoreSubject(id) }
    }

    fun deleteSubjectForever(id: Long) {
        viewModelScope.launch { repo.deleteSubjectForever(id) }
    }

    fun moveSubject(id: Long, delta: Int) {
        viewModelScope.launch { repo.moveSubject(id, delta) }
    }

    // ---------------- Collections ----------------
    fun createCollection(subjectId: Long, name: String) {
        viewModelScope.launch { repo.createCollection(subjectId, name) }
    }

    fun renameCollection(id: Long, name: String) {
        viewModelScope.launch { repo.renameCollection(id, name) }
    }

    fun trashCollection(id: Long) {
        viewModelScope.launch { repo.trashCollection(id) }
    }

    fun restoreCollection(id: Long) {
        viewModelScope.launch { repo.restoreCollection(id) }
    }

    fun deleteCollectionForever(id: Long) {
        viewModelScope.launch { repo.deleteCollectionForever(id) }
    }

    // ---------------- Resources ----------------
    fun importFiles(collectionId: Long, uris: List<Uri>, onResult: (ImportResult) -> Unit) {
        viewModelScope.launch {
            val result = repo.importFiles(collectionId, uris)
            onResult(result)
        }
    }

    fun renameResource(id: Long, name: String) {
        viewModelScope.launch { repo.renameResource(id, name) }
    }

    fun trashResource(id: Long) {
        viewModelScope.launch { repo.trashResource(id) }
    }

    fun restoreResource(id: Long) {
        viewModelScope.launch { repo.restoreResource(id) }
    }

    fun deleteResourceForever(id: Long) {
        viewModelScope.launch { repo.deleteResourceForever(id) }
    }

    fun emptyTrash() {
        viewModelScope.launch { repo.emptyTrash() }
    }

    // ---------------- Reading state ----------------
    fun markOpened(resourceId: Long) {
        viewModelScope.launch { repo.markOpened(resourceId) }
    }

    fun saveLastPage(resourceId: Long, page: Int) {
        viewModelScope.launch { repo.saveLastPage(resourceId, page) }
    }

    fun toggleBookmark(resourceId: Long, page: Int) {
        viewModelScope.launch { repo.toggleBookmark(resourceId, page) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repo.deleteBookmark(id) }
    }

    fun addChapter(resourceId: Long, title: String, startPage: Int) {
        viewModelScope.launch { repo.addChapter(resourceId, title, startPage) }
    }

    fun deleteChapter(id: Long) {
        viewModelScope.launch { repo.deleteChapter(id) }
    }
}
