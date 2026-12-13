package com.capace.notepad.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NotesDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        // without this sqlite ignores the "ON DELETE SET NULL" rule below
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // NOCASE makes "Work" and "work" count as the same name
        db.execSQL(
            """
            CREATE TABLE categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE COLLATE NOCASE
            )
            """
        )

        // deleting a category keeps its notes, they just lose the category
        db.execSQL(
            """
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL UNIQUE COLLATE NOCASE,
                content TEXT NOT NULL DEFAULT '',
                category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """
        )

        db.execSQL("CREATE INDEX idx_notes_category ON notes(category_id)")
        db.execSQL("CREATE INDEX idx_notes_updated ON notes(updated_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // first version of the app, nothing to migrate yet
    }

    companion object {
        private const val DB_NAME = "notes.db"
        private const val DB_VERSION = 1
    }
}
