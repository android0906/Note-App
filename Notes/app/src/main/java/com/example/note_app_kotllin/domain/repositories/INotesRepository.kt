package com.example.note_app_kotllin.domain.repositories

import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteFormatting
import kotlinx.coroutines.flow.Flow

interface INotesRepository {

     fun getAllNotes(): Flow<List<Note>>

    fun requestSync()
    suspend fun syncNotes(expectedUserId: String? = null): Result<Unit>
    suspend fun getNoteById(id: String): Result<Note>

    suspend fun createNote(title: String, content: String, formatting: NoteFormatting? = null): Result<Note>

    suspend fun updateNote(id: String, title: String, content: String, formatting: NoteFormatting? = null): Result<Note>

    suspend fun deleteNote(id: String): Result<Unit>
}
