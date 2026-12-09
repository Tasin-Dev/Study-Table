
package com.readingtable.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SubjectViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.get(application)

    private val repository = SubjectRepository(
        database.subjectDao(),
        database.collectionDao()
    )

    val subjects: StateFlow<List<Subject>?> = repository.subjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    fun collectionsFor(subjectId: Long): Flow<List<Collection>> {
        return repository.collectionsFor(subjectId)
    }

    // Subjects

    fun createSubject(
        name: String,
        colorIndex: Int,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(repository.createSubject(name, colorIndex))
        }
    }

    fun renameSubject(
        id: Long,
        name: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(repository.renameSubject(id, name))
        }
    }

    fun updateSubjectColor(id: Long, colorIndex: Int) {
        viewModelScope.launch {
            repository.updateSubjectColor(id, colorIndex)
        }
    }

    fun deleteSubject(id: Long) {
        viewModelScope.launch {
            repository.deleteSubject(id)
        }
    }

    // Collections

    fun createCollection(
        subjectId: Long,
        name: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(repository.createCollection(subjectId, name))
        }
    }

    fun renameCollection(
        collectionId: Long,
        subjectId: Long,
        name: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(
                repository.renameCollection(
                    collectionId,
                    subjectId,
                    name
                )
            )
        }
    }

    fun deleteCollection(id: Long) {
        viewModelScope.launch {
            repository.deleteCollection(id)
        }
    }
}
