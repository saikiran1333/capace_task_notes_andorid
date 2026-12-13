package com.capace.notepad.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.capace.notepad.R
import com.capace.notepad.data.Category
import com.capace.notepad.data.Note
import com.capace.notepad.ui.components.AddCategoryDialog
import com.capace.notepad.ui.components.CategoryDot
import com.capace.notepad.ui.components.ConfirmDialog
import com.capace.notepad.ui.components.EmptyState
import com.capace.notepad.util.noteCountLabel

private const val MAX_SEARCH_LENGTH = 100

@Composable
fun NotesScreen(
    onNoteClick: (Long) -> Unit,
    onNewNote: () -> Unit,
    viewModel: NotesViewModel = viewModel(factory = NotesViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyStaggeredGridState()

    // the fab shrinks to an icon once the user scrolls down
    val fabExpanded by remember { derivedStateOf { gridState.firstVisibleItemIndex == 0 } }

    var noteToDelete by remember { mutableStateOf<Note?>(null) }
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }
    var showAddCategory by rememberSaveable { mutableStateOf(false) }

    // pressing back while searching clears the search instead of closing the app
    BackHandler(enabled = state.query.isNotEmpty()) { viewModel.onQueryChange("") }

    Scaffold(
        topBar = {
            NotesHeader(
                noteCount = state.notes.size,
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                categories = state.categories,
                selectedCategoryId = state.selectedCategoryId,
                onCategorySelected = viewModel::onCategorySelected,
                onManageCategories = { showCategorySheet = true }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewNote,
                expanded = fabExpanded,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New note") }
            )
        }
    ) { padding ->
        val bodyModifier = Modifier
            .padding(padding)
            .consumeWindowInsets(padding)
            .imePadding()

        when {
            // avoids flashing the empty state before the first load finishes
            state.isLoading -> Unit

            state.notes.isEmpty() -> {
                val selectedName = state.categories.find { it.id == state.selectedCategoryId }?.name
                when {
                    state.query.isNotBlank() -> EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No matches",
                        message = "Nothing found for \"${state.query.trim()}\". Try another word.",
                        modifier = bodyModifier
                    )
                    selectedName != null -> EmptyState(
                        icon = Icons.AutoMirrored.Rounded.List,
                        title = "Nothing in $selectedName",
                        message = "Notes you put in this category will show up here.",
                        modifier = bodyModifier
                    )
                    else -> EmptyState(
                        icon = Icons.Rounded.Create,
                        title = "No notes yet",
                        message = "Tap \"New note\" to write your first one.",
                        modifier = bodyModifier
                    )
                }
            }

            else -> LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(160.dp),
                state = gridState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp
                ),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                items(state.notes, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        query = state.query,
                        onClick = { onNoteClick(note.id) },
                        onLongClick = { noteToDelete = note },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }

    if (showCategorySheet) {
        CategorySheet(
            categories = state.categories,
            onAddClick = { showAddCategory = true },
            onDeleteClick = { categoryToDelete = it },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showAddCategory) {
        AddCategoryDialog(
            existing = state.categories,
            onAdd = { name ->
                viewModel.addCategory(name)
                showAddCategory = false
            },
            onDismiss = { showAddCategory = false }
        )
    }

    noteToDelete?.let { note ->
        ConfirmDialog(
            title = "Delete note?",
            message = "\"${note.title}\" will be permanently deleted.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteNote(note)
                noteToDelete = null
            },
            onDismiss = { noteToDelete = null }
        )
    }

    categoryToDelete?.let { category ->
        ConfirmDialog(
            title = "Delete \"${category.name}\"?",
            message = "Your notes are kept, they just won't belong to this category anymore.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteCategory(category)
                categoryToDelete = null
            },
            onDismiss = { categoryToDelete = null }
        )
    }
}

@Composable
private fun NotesHeader(
    noteCount: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    onManageCategories: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .statusBarsPadding()
                .padding(top = 12.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("My Notes", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = noteCountLabel(noteCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // the logo is dark, so it sits on a white badge to stay visible in dark mode
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = Color.White,
                    shadowElevation = 1.dp
                ) {
                    Image(
                        painter = painterResource(R.drawable.capace_logo),
                        contentDescription = "Capace logo",
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .height(30.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(12.dp))

            CategoryFilterRow(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                onCategorySelected = onCategorySelected,
                onManageCategories = onManageCategories
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val fieldColor = MaterialTheme.colorScheme.surfaceContainerHigh

    TextField(
        value = query,
        onValueChange = { onQueryChange(it.take(MAX_SEARCH_LENGTH)) },
        placeholder = { Text("Search by title or content") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fieldColor,
            unfocusedContainerColor = fieldColor,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun CategoryFilterRow(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    onManageCategories: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedCategoryId == null,
                onClick = { onCategorySelected(null) },
                label = { Text("All") }
            )
        }

        items(categories, key = { it.id }) { category ->
            val selected = category.id == selectedCategoryId
            FilterChip(
                selected = selected,
                // tapping the active chip again goes back to "All"
                onClick = { onCategorySelected(if (selected) null else category.id) },
                label = { Text(category.name) },
                leadingIcon = { CategoryDot(category.id) }
            )
        }

        item {
            AssistChip(
                onClick = onManageCategories,
                label = { Text(if (categories.isEmpty()) "Add category" else "Manage") },
                leadingIcon = {
                    Icon(
                        imageVector = if (categories.isEmpty()) Icons.Rounded.Add else Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}
