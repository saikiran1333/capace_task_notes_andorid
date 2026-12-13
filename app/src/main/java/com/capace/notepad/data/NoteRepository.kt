package com.capace.notepad.data

import android.content.ContentValues
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class NoteRepository(private val dbHelper: NotesDbHelper) {

    // goes up by one after every write so screens know when to reload
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private fun notifyChanged() = _changes.update { it + 1 }

    suspend fun getNotes(query: String, categoryId: Long?): List<Note> = withContext(Dispatchers.IO) {
        val filters = mutableListOf<String>()
        val args = mutableListOf<String>()

        val search = query.trim()
        if (search.isNotEmpty()) {
            // escape % and _ so they are searched as normal characters
            val safe = search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            filters += "(n.title LIKE ? ESCAPE '\\' OR n.content LIKE ? ESCAPE '\\')"
            args += "%$safe%"
            args += "%$safe%"
        }
        if (categoryId != null) {
            filters += "n.category_id = ?"
            args += categoryId.toString()
        }

        val where = if (filters.isEmpty()) "" else "WHERE " + filters.joinToString(" AND ")

        // the list only shows a preview, so we don't load huge notes fully
        val sql = """
            SELECT n.id, n.title, substr(n.content, 1, 400), n.category_id, c.name, n.created_at, n.updated_at
            FROM notes n
            LEFT JOIN categories c ON c.id = n.category_id
            $where
            ORDER BY n.updated_at DESC
        """

        dbHelper.readableDatabase.rawQuery(sql, args.toTypedArray()).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toNote()) }
        }
    }

    suspend fun getNote(id: Long): Note? = withContext(Dispatchers.IO) {
        val sql = """
            SELECT n.id, n.title, n.content, n.category_id, c.name, n.created_at, n.updated_at
            FROM notes n
            LEFT JOIN categories c ON c.id = n.category_id
            WHERE n.id = ?
        """
        dbHelper.readableDatabase.rawQuery(sql, arrayOf(id.toString())).use { cursor ->
            if (cursor.moveToFirst()) cursor.toNote() else null
        }
    }

    suspend fun titleExists(title: String, excludeId: Long?): Boolean = withContext(Dispatchers.IO) {
        // the title column is NOCASE so this check ignores upper/lower case
        dbHelper.readableDatabase.rawQuery(
            "SELECT 1 FROM notes WHERE title = ? AND id != ? LIMIT 1",
            arrayOf(title, (excludeId ?: -1L).toString())
        ).use { it.moveToFirst() }
    }

    suspend fun addNote(title: String, content: String, categoryId: Long?): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val values = noteValues(title, content, categoryId).apply {
            put("created_at", now)
            put("updated_at", now)
        }
        val id = dbHelper.writableDatabase.insertOrThrow("notes", null, values)
        notifyChanged()
        id
    }

    // returns false when the note was already gone
    suspend fun updateNote(id: Long, title: String, content: String, categoryId: Long?): Boolean =
        withContext(Dispatchers.IO) {
            val values = noteValues(title, content, categoryId).apply {
                put("updated_at", System.currentTimeMillis())
            }
            val rows = dbHelper.writableDatabase.update("notes", values, "id = ?", arrayOf(id.toString()))
            notifyChanged()
            rows > 0
        }

    suspend fun deleteNote(id: Long): Boolean = withContext(Dispatchers.IO) {
        val rows = dbHelper.writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
        notifyChanged()
        rows > 0
    }

    suspend fun getCategories(): List<Category> = withContext(Dispatchers.IO) {
        val sql = """
            SELECT c.id, c.name, COUNT(n.id)
            FROM categories c
            LEFT JOIN notes n ON n.category_id = c.id
            GROUP BY c.id
            ORDER BY c.name
        """
        dbHelper.readableDatabase.rawQuery(sql, null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Category(cursor.getLong(0), cursor.getString(1), cursor.getInt(2)))
                }
            }
        }
    }

    suspend fun addCategory(name: String): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply { put("name", name.trim()) }
        val id = dbHelper.writableDatabase.insertOrThrow("categories", null, values)
        notifyChanged()
        id
    }

    suspend fun deleteCategory(id: Long): Boolean = withContext(Dispatchers.IO) {
        val rows = dbHelper.writableDatabase.delete("categories", "id = ?", arrayOf(id.toString()))
        notifyChanged()
        rows > 0
    }

    private fun noteValues(title: String, content: String, categoryId: Long?) = ContentValues().apply {
        put("title", title)
        put("content", content)
        put("category_id", categoryId)
    }

    private fun Cursor.toNote() = Note(
        id = getLong(0),
        title = getString(1),
        content = getString(2) ?: "",
        categoryId = if (isNull(3)) null else getLong(3),
        categoryName = if (isNull(4)) null else getString(4),
        createdAt = getLong(5),
        updatedAt = getLong(6)
    )
}
