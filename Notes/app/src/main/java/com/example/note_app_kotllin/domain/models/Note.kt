package com.example.note_app_kotllin.domain.models

const val MAX_NOTE_TEXT_LENGTH = 100_000

data class Note(
    val id: String,
    val title: String,
    val content: String,
    val createdAt: Long=System.currentTimeMillis(),
    val updatedAt: Long=System.currentTimeMillis(),
    val isSynced: Boolean=false,
    val formatting: NoteFormatting? = null
)
