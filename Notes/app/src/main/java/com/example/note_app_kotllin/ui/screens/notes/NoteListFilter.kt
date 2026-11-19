package com.example.note_app_kotllin.ui.screens.notes

import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteHashtag
import com.example.note_app_kotllin.domain.models.NoteHashtags

internal data class NoteFilterInput(
    val notes: List<Note>,
    val searchQuery: String,
    val tags: List<NoteHashtag>
)

/** Used by the list's background filtering collector. */
internal class NoteListFilter {
    private data class IndexedContent(val text: String, val keys: Set<String>)

    private var indexedNotes: List<Note>? = null
    private var tagsById: Map<String, IndexedContent> = emptyMap()

    fun select(input: NoteFilterInput): List<Note> {
        val (notes, query, tags) = input
        if (notes !== indexedNotes) {
            if (tags.isEmpty()) {
                indexedNotes = null
                tagsById = emptyMap()
            } else {
                tagsById = notes.associate { note ->
                    val index = tagsById[note.id]?.takeIf { it.text == note.content }
                        ?: IndexedContent(note.content, NoteHashtags.keys(note.content))
                    note.id to index
                }
                indexedNotes = notes
            }
        }

        if (query.isBlank() && tags.isEmpty()) return notes
        val requiredKeys = tags.map { it.key }
        return notes.filter { note ->
            (query.isBlank() || note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true)) &&
                (requiredKeys.isEmpty() || tagsById.getValue(note.id).keys.containsAll(requiredKeys))
        }
    }
}
