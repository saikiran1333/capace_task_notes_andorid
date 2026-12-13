package com.capace.notepad.data

const val MAX_TITLE_LENGTH = 100
const val MAX_CONTENT_LENGTH = 100_000
const val MAX_CATEGORY_LENGTH = 24

// returns an error message, or null when the name is fine
fun categoryNameError(name: String, existing: List<Category>): String? {
    val clean = name.trim()
    return when {
        clean.isEmpty() -> "Category name can't be empty"
        clean.length > MAX_CATEGORY_LENGTH -> "Keep it under $MAX_CATEGORY_LENGTH characters"
        existing.any { it.name.equals(clean, ignoreCase = true) } -> "\"$clean\" already exists"
        else -> null
    }
}
