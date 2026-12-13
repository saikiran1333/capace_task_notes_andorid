package com.capace.notepad.data

data class Note(
    val id: Long,
    val title: String,
    val content: String,
    val categoryId: Long?,
    val categoryName: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class Category(
    val id: Long,
    val name: String,
    val noteCount: Int
)
