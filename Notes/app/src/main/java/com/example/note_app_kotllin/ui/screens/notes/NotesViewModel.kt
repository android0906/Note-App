
package com.example.note_app_kotllin.ui.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.models.NoteHashtag
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val notesRepository: INotesRepository,
    private val sessions: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(NotesState())

    val state: StateFlow<NotesState> = _state.asStateFlow()
    private val deleting = mutableSetOf<PendingNoteDeletion>()
    private var sessionScope = sessions.session.value?.scope

    init {
        listenLocalNotes()
        observeVisibleNotes()
        viewModelScope.launch {
            sessions.session.collect { session ->
                if (session?.scope !== sessionScope) {
                    sessionScope = session?.scope
                    _state.update {
                        it.copy(
                            pendingDeletion = null,
                            activeTags = emptyList(),
                            isTagPanelVisible = false,
                            isTagDialogOpen = false,
                            tagInput = ""
                        )
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeVisibleNotes() {
        val filter = NoteListFilter()
        viewModelScope.launch {
            _state.map { it.filterInput }
                .distinctUntilChanged()
                .mapLatest { input ->
                    input to withContext(Dispatchers.Default) { filter.select(input) }
                }
                .collect { (input, visible) ->
                    _state.update { current ->
                        if (current.filterInput == input) current.copy(filteredNotes = visible) else current
                    }
                }
        }
    }

    // =========================================
    // LISTEN LOCAL NOTES
    // =========================================

    private fun listenLocalNotes() {

        viewModelScope.launch {

            notesRepository.getAllNotes().collect { notes ->

                _state.update {
                    it.copy(
                        notes = notes,
                        isLoading = false,
                        pendingDeletion = it.pendingDeletion?.takeIf { pending ->
                            notes.any { note -> note.id == pending.noteId }
                        }
                    )
                }
            }
        }
    }

    // =========================================
    // SEARCH NOTES
    // =========================================

    fun updateSearchQuery(query: String) {

        _state.update {
            it.copy(searchQuery = query)
        }
    }

    fun revealTagPanel() {
        if (hasCurrentSession()) _state.update { it.copy(isTagPanelVisible = true) }
    }

    fun hideTagPanel() {
        _state.update { if (it.activeTags.isEmpty()) it.copy(isTagPanelVisible = false) else it }
    }

    fun openTagDialog() {
        if (hasCurrentSession()) _state.update {
            it.copy(isTagPanelVisible = true, isTagDialogOpen = true, tagInput = "")
        }
    }

    fun updateTagInput(input: String) {
        _state.update { if (it.isTagDialogOpen) it.copy(tagInput = input.trimStart().removePrefix("#")) else it }
    }

    fun closeTagDialog() {
        _state.update { it.copy(isTagDialogOpen = false, tagInput = "") }
    }

    fun addTagFilter() {
        if (!hasCurrentSession()) return
        _state.update { current ->
            val tag = current.inputTag
            if (current.isTagDialogOpen && tag != null && !current.containsFilter(tag)) {
                current.copy(activeTags = current.activeTags + tag, isTagDialogOpen = false, tagInput = "")
            } else current
        }
    }

    fun removeTagFilter(tag: NoteHashtag) {
        _state.update { it.copy(activeTags = it.activeTags.filterNot { selected -> selected.key == tag.key }) }
    }

    fun resetTagFilters() {
        _state.update { it.copy(activeTags = emptyList()) }
    }

    private fun hasCurrentSession(): Boolean = sessionScope != null && sessions.session.value?.scope === sessionScope

    // =========================================
    // DELETE NOTE
    // =========================================

    fun requestDeletion(noteId: String) {
        val scope = sessions.session.value?.scope ?: return
        val current = _state.value
        if (current.pendingDeletion != null || current.notes.none { it.id == noteId } ||
            deleting.any { it.noteId == noteId && it.scope === scope }
        ) return
        _state.value = current.copy(pendingDeletion = PendingNoteDeletion(noteId, scope))
    }

    fun cancelDeletion(pending: PendingNoteDeletion) {
        _state.update { if (it.pendingDeletion === pending) it.copy(pendingDeletion = null) else it }
    }

    fun confirmDeletion(pending: PendingNoteDeletion) {
        val current = _state.value
        if (current.pendingDeletion !== pending) return
        _state.value = current.copy(pendingDeletion = null)
        if (current.notePendingDeletion == null) return
        deleting.add(pending)
        viewModelScope.launch {
            try {
                val result = sessions.withActiveSession(pending.scope) {
                    notesRepository.deleteNote(pending.noteId)
                }
                if (result?.isFailure == true && sessions.session.value?.scope === pending.scope) {
                    _state.update { it.copy(errorMessage = UiText.StringResource(R.string.note_delete_error)) }
                }
            } finally {
                deleting.remove(pending)
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    // =========================================
    // REFRESH NOTES
    // =========================================

    fun refreshNotes() {
        notesRepository.requestSync()
    }
}
