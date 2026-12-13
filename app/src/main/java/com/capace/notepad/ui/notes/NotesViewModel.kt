package com.capace.notepad.ui.notes

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.capace.notepad.NotesApp
import com.capace.notepad.data.Category
import com.capace.notepad.data.Note
import com.capace.notepad.data.NoteRepository
import com.capace.notepad.util.AppToast
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val query: String = "",
    val isLoading: Boolean = true
)

@OptIn(FlowPreview::class)
class NotesViewModel(private val repository: NoteRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedCategoryId = MutableStateFlow<Long?>(null)

    private val _uiState = MutableStateFlow(NotesUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // wait a moment while the user types, but react instantly when search is cleared
            val typedQuery = query.debounce { if (it.isBlank()) 0L else 250L }

            // reload when the search, the filter or the data changes
            combine(typedQuery, selectedCategoryId, repository.changes) { text, categoryId, _ -> text to categoryId }
                .collectLatest { (text, categoryId) -> load(text, categoryId) }
        }
    }

    private suspend fun load(text: String, categoryId: Long?) {
        try {
            val categories = repository.getCategories()
            val notes = repository.getNotes(text, categoryId)
            _uiState.update { it.copy(notes = notes, categories = categories, isLoading = false) }
        } catch (e: SQLiteException) {
            _uiState.update { it.copy(isLoading = false) }
            AppToast.show("Couldn't load your notes")
        }
    }

    fun onQueryChange(text: String) {
        query.value = text
        _uiState.update { it.copy(query = text) }
    }

    fun onCategorySelected(categoryId: Long?) {
        selectedCategoryId.value = categoryId
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            try {
                val deleted = repository.deleteNote(note.id)
                AppToast.show(if (deleted) "Note deleted" else "Note was already deleted")
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't delete the note")
            }
        }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            try {
                repository.addCategory(name)
                AppToast.show("Category added")
            } catch (e: SQLiteConstraintException) {
                AppToast.show("That category already exists")
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't add the category")
            }
        }
    }

    fun deleteCategory(category: Category) {
        // stop filtering by a category that is about to disappear
        if (selectedCategoryId.value == category.id) onCategorySelected(null)

        viewModelScope.launch {
            try {
                repository.deleteCategory(category.id)
                AppToast.show("\"${category.name}\" deleted")
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't delete the category")
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as NotesApp
                NotesViewModel(app.repository)
            }
        }
    }
}
