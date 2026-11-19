package com.example.note_app_kotllin.ui.screens.note_detail

import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.util.UiText

class NoteAiProposal internal constructor(
    val text: String,
    internal val sourceVersion: Long,
    internal val noteId: String?,
    internal val scope: SessionScope
)

data class NoteDetailState(
    val note: Note? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = true,
    val errorMessage: String? = null,
    val isProcessingNote: Boolean = false,
    val aiProposal: NoteAiProposal? = null,
    val aiError: UiText? = null
)
