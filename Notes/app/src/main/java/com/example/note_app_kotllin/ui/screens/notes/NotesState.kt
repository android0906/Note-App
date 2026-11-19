
package com.example.note_app_kotllin.ui.screens.notes

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteHashtag
import com.example.note_app_kotllin.domain.models.NoteHashtags

class PendingNoteDeletion internal constructor(val noteId: String, internal val scope: SessionScope)

data class NotesState(
    val isLoading: Boolean = false,
    val notes: List<Note> = emptyList(),
    val searchQuery: String = "",
    val errorMessage: UiText? = null,
    val pendingDeletion: PendingNoteDeletion? = null,
    val activeTags: List<NoteHashtag> = emptyList(),
    val isTagPanelVisible: Boolean = false,
    val isTagDialogOpen: Boolean = false,
    val tagInput: String = "",
    val filteredNotes: List<Note> = emptyList()
) {
    val notePendingDeletion: Note?
        get() = pendingDeletion?.let { pending -> notes.firstOrNull { it.id == pending.noteId } }

    internal val filterInput = NoteFilterInput(notes, searchQuery, activeTags)

    internal val inputTag: NoteHashtag?
        get() = NoteHashtags.fromName(tagInput)

    internal fun containsFilter(tag: NoteHashtag): Boolean = activeTags.any { it.key == tag.key }
}
