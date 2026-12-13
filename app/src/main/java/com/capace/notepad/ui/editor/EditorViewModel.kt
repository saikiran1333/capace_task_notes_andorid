package com.capace.notepad.ui.editor

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.capace.notepad.NotesApp
import com.capace.notepad.data.Category
import com.capace.notepad.data.MAX_CONTENT_LENGTH
import com.capace.notepad.data.MAX_TITLE_LENGTH
import com.capace.notepad.data.NoteRepository
import com.capace.notepad.util.AppToast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DUPLICATE_TITLE = "Another note already has this title"

data class EditorUiState(
    val title: String = "",
    val content: String = "",
    val categoryId: Long? = null,
    val categories: List<Category> = emptyList(),
    val titleError: String? = null,
    val updatedAt: Long? = null,
    val isNew: Boolean = true,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isFinished: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    // what is stored in the database, used to spot unsaved changes
    val savedTitle: String = "",
    val savedContent: String = "",
    val savedCategoryId: Long? = null
) {
    val hasChanges: Boolean
        get() = title.trim() != savedTitle || content.trim() != savedContent || categoryId != savedCategoryId

    val isBlank: Boolean
        get() = title.isBlank() && content.isBlank()
}

class EditorViewModel(
    private val repository: NoteRepository,
    private val noteId: Long?
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState(isNew = noteId == null, isLoading = noteId != null))
    val uiState = _uiState.asStateFlow()

    init {
        // keeps the category chips fresh, e.g. right after adding one
        viewModelScope.launch {
            repository.changes.collect { loadCategories() }
        }
        if (noteId != null) loadNote(noteId)
    }

    private suspend fun loadCategories() {
        try {
            val categories = repository.getCategories()
            _uiState.update { state ->
                // forget the selection if that category was deleted
                val ids = categories.map { it.id }
                state.copy(
                    categories = categories,
                    categoryId = state.categoryId?.takeIf { it in ids },
                    savedCategoryId = state.savedCategoryId?.takeIf { it in ids }
                )
            }
        } catch (e: SQLiteException) {
            AppToast.show("Couldn't load categories")
        }
    }

    private fun loadNote(id: Long) {
        viewModelScope.launch {
            try {
                val note = repository.getNote(id)
                if (note == null) {
                    AppToast.show("This note no longer exists")
                    finish()
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        title = note.title,
                        content = note.content,
                        categoryId = note.categoryId,
                        updatedAt = note.updatedAt,
                        savedTitle = note.title,
                        savedContent = note.content,
                        savedCategoryId = note.categoryId,
                        isLoading = false
                    )
                }
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't open this note")
                finish()
            }
        }
    }

    fun onTitleChange(value: String) {
        // titles stay on one line, even when pasted text has line breaks
        val clean = value.replace("\r", "").replace("\n", " ").take(MAX_TITLE_LENGTH)
        _uiState.update { it.copy(title = clean, titleError = null) }
    }

    fun onContentChange(value: String) {
        if (value.length > MAX_CONTENT_LENGTH) AppToast.show("Note is too long, extra text was cut off")
        _uiState.update { it.copy(content = value.take(MAX_CONTENT_LENGTH)) }
    }

    fun onCategorySelected(categoryId: Long?) {
        _uiState.update { it.copy(categoryId = categoryId) }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            try {
                val id = repository.addCategory(name)
                // a new category is almost always meant for this note
                _uiState.update { it.copy(categoryId = id) }
                AppToast.show("Category added")
            } catch (e: SQLiteConstraintException) {
                AppToast.show("That category already exists")
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't add the category")
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return

        val title = state.title.trim()
        val content = state.content.trim()

        // nothing was written, so there is nothing to keep
        if (state.isNew && title.isEmpty() && content.isEmpty()) {
            AppToast.show("Empty note discarded")
            finish()
            return
        }
        if (title.isEmpty()) {
            _uiState.update { it.copy(titleError = "Please add a title") }
            return
        }
        // no edits on an existing note, skip the write
        if (!state.isNew && !state.hasChanges) {
            finish()
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                if (repository.titleExists(title, excludeId = noteId)) {
                    _uiState.update { it.copy(isSaving = false, titleError = DUPLICATE_TITLE) }
                    return@launch
                }
                if (noteId == null) {
                    repository.addNote(title, content, state.categoryId)
                    AppToast.show("Note saved")
                } else {
                    val updated = repository.updateNote(noteId, title, content, state.categoryId)
                    AppToast.show(if (updated) "Changes saved" else "This note no longer exists")
                }
                finish()
            } catch (e: SQLiteConstraintException) {
                // the database's unique title rule caught a duplicate
                _uiState.update { it.copy(isSaving = false, titleError = DUPLICATE_TITLE) }
            } catch (e: SQLiteFullException) {
                _uiState.update { it.copy(isSaving = false) }
                AppToast.show("Not enough storage to save this note")
            } catch (e: SQLiteException) {
                _uiState.update { it.copy(isSaving = false) }
                AppToast.show("Couldn't save the note, please try again")
            }
        }
    }

    fun onBackRequested() {
        val state = _uiState.value
        when {
            state.isLoading -> finish()
            state.isNew && state.isBlank -> finish()
            state.hasChanges -> _uiState.update { it.copy(showDiscardDialog = true) }
            else -> finish()
        }
    }

    fun onDiscardConfirmed() = finish()

    fun onDiscardDismissed() = _uiState.update { it.copy(showDiscardDialog = false) }

    fun onDeleteRequested() = _uiState.update { it.copy(showDeleteDialog = true) }

    fun onDeleteDismissed() = _uiState.update { it.copy(showDeleteDialog = false) }

    fun onDeleteConfirmed() {
        val id = noteId ?: return
        _uiState.update { it.copy(showDeleteDialog = false) }
        viewModelScope.launch {
            try {
                repository.deleteNote(id)
                AppToast.show("Note deleted")
                finish()
            } catch (e: SQLiteException) {
                AppToast.show("Couldn't delete the note")
            }
        }
    }

    private fun finish() {
        _uiState.update { it.copy(isFinished = true, showDiscardDialog = false, showDeleteDialog = false) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as NotesApp
                // -1 means a brand new note
                val id = createSavedStateHandle().get<Long>("noteId")?.takeIf { it > 0 }
                EditorViewModel(app.repository, id)
            }
        }
    }
}
