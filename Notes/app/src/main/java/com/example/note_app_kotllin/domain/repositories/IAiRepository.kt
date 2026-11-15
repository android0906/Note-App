package com.example.note_app_kotllin.domain.repositories

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteAiModels

interface IAiRepository {
    suspend fun getNoteAiModels(): Result<NoteAiModels>
    suspend fun processNote(scope: SessionScope, text: String, mode: NoteAiMode): Result<String>
}
