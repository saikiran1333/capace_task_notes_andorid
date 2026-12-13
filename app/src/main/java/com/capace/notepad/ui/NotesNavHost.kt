package com.capace.notepad.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.capace.notepad.ui.editor.EditorScreen
import com.capace.notepad.ui.notes.NotesScreen

private const val NOTES_ROUTE = "notes"
private const val EDITOR_ROUTE = "editor?noteId={noteId}"

@Composable
fun NotesNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = NOTES_ROUTE,
        enterTransition = { slideInHorizontally { it / 5 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 5 } + fadeOut() }
    ) {
        composable(NOTES_ROUTE) { entry ->
            // ignores double taps while a screen change is already running
            fun canNavigate() = entry.lifecycle.currentState == Lifecycle.State.RESUMED

            NotesScreen(
                onNoteClick = { id -> if (canNavigate()) navController.navigate("editor?noteId=$id") },
                onNewNote = { if (canNavigate()) navController.navigate("editor") }
            )
        }

        composable(
            route = EDITOR_ROUTE,
            arguments = listOf(navArgument("noteId") {
                type = NavType.LongType
                defaultValue = -1L
            })
        ) {
            // only pops the editor, so it can never close the list by mistake
            EditorScreen(onClose = { navController.popBackStack(EDITOR_ROUTE, inclusive = true) })
        }
    }
}
