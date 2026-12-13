package com.capace.notepad

import android.app.Application
import com.capace.notepad.data.NoteRepository
import com.capace.notepad.data.NotesDbHelper
import com.capace.notepad.util.AppToast

class NotesApp : Application() {

    // one repository shared by every screen
    lateinit var repository: NoteRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AppToast.init(this)
        repository = NoteRepository(NotesDbHelper(this))
    }
}
