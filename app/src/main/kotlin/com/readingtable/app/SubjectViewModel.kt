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

    private val repository = SubjectRepository(
        AppDatabase.get(application).subjectDao()
    )

    private val subjectFlow: Flow<List<Subject>?> = repository.subjects

    // null = still loading from the database, empty list = loaded but no subjects
    val subjects: StateFlow<List<Subject>?> = subjectFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    fun createSubject(name: String, colorIndex: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.create(name, colorIndex)
        }
    }
}
