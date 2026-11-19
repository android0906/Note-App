package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.exceptions.AiException
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.models.MAX_NOTE_TEXT_LENGTH
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.repositories.IAiRepository
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class NoteDetailViewModel @Inject constructor(
    private val notesRepository: INotesRepository,
    private val aiRepository: IAiRepository,
    private val savedStateHandle: SavedStateHandle,
    private val sessions: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(NoteDetailState())
    val state: StateFlow<NoteDetailState> = _state.asStateFlow()

    // All writes are serialised so an older save cannot overwrite a newer one.
    private val saveMutex = Mutex()
    private var currentNoteId: String? = null
    private var lastSavedTitle: String = ""
    private var lastSavedDocument = NoteDocument()
    private var lastSavedVersion = -1L
    private var editVersion: Long = 0L
    private var debounceJob: Job? = null
    private var aiJob: Job? = null
    private var editorScope: SessionScope? = null
    private var loadedRouteId: String? = null

    init {
        viewModelScope.launch {
            sessions.session.collect { session ->
                if (editorScope != null && editorScope !== session?.scope) {
                    editorScope = null
                    ++editVersion
                    cancelAi()
                    cancelPendingAutoSave()
                }
            }
        }
    }

    fun hasLoadedEditor(id: String?): Boolean =
        loadedRouteId == id && editorScope != null && editorScope === sessions.session.value?.scope

    suspend fun loadNote(id: String?): Result<Note?> {
        cancelAi()
        ++editVersion
        val scope = sessions.session.value?.scope ?: return Result.failure(inactiveSession())
        val result = loadDraft(id)
        if (scope !== sessions.session.value?.scope) return Result.failure(inactiveSession())
        if (result.isSuccess) {
            loadedRouteId = id
            editorScope = scope
        }
        return result
    }

    private suspend fun loadDraft(id: String?): Result<Note?> {
        // A newly created note may still be on a route without an ID.
        // SavedStateHandle keeps its generated Room ID across process recreation.
        val resolvedId = id ?: savedStateHandle.get<String>("currentNoteId")

        if (resolvedId.isNullOrBlank()) {
            currentNoteId = null
            lastSavedTitle = ""
            lastSavedDocument = NoteDocument()
            _state.value = NoteDetailState(isSaved = true)
            return Result.success(null)
        }

        _state.update { it.copy(isLoading = true, errorMessage = null) }

        return notesRepository.getNoteById(resolvedId).fold(
            onSuccess = { note ->
                currentNoteId = note.id
                savedStateHandle["currentNoteId"] = note.id
                lastSavedTitle = note.title
                lastSavedDocument = NoteDocument(note.content, note.formatting)
                _state.value = NoteDetailState(
                    note = note,
                    isLoading = false,
                    isSaved = true
                )
                Result.success(note)
            },
            onFailure = { error ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isSaved = false,
                        errorMessage = error.message ?: "Не удалось загрузить заметку"
                    )
                }
                Result.failure(error)
            }
        )
    }

    fun cancelPendingAutoSave() {
        debounceJob?.cancel()
        debounceJob = null
    }

    fun requestAiProposal(document: NoteDocument, mode: NoteAiMode) {
        val scope = editorScope ?: return
        if (scope !== sessions.session.value?.scope || _state.value.isProcessingNote ||
            _state.value.aiProposal != null
        ) return
        val inputError = when {
            document.text.isBlank() -> R.string.note_ai_empty_input
            document.text.length > MAX_NOTE_TEXT_LENGTH -> R.string.note_ai_input_too_long
            else -> null
        }
        if (inputError != null) {
            _state.update { it.copy(aiError = UiText.StringResource(inputError)) }
            return
        }

        val sourceVersion = editVersion
        val sourceNoteId = currentNoteId
        _state.update { it.copy(isProcessingNote = true, aiError = null) }
        aiJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = aiRepository.processNote(scope, document.text, mode).getOrThrow()
                currentCoroutineContext().ensureActive()
                if (scope !== sessions.session.value?.scope) return@launch
                val proposal = NoteAiProposal(result, sourceVersion, sourceNoteId, scope)
                _state.update {
                    when {
                        !isCurrent(proposal) -> it.copy(aiError = staleProposal())
                        result.isBlank() || result.length > MAX_NOTE_TEXT_LENGTH ->
                            it.copy(aiError = UiText.StringResource(R.string.note_ai_invalid_result))
                        else -> it.copy(aiProposal = proposal)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (scope === sessions.session.value?.scope) {
                    val message = (e as? AiException)?.message?.let { UiText.DynamicString(it) }
                        ?: UiText.StringResource(R.string.note_ai_failed)
                    _state.update { it.copy(aiError = message) }
                }
            } finally {
                // A cancelled request can finish after a new one has started.
                if (currentCoroutineContext()[Job] === aiJob) {
                    aiJob = null
                    _state.update { it.copy(isProcessingNote = false) }
                }
            }
        }
        aiJob?.start()
    }

    fun rejectAiProposal(proposal: NoteAiProposal) {
        _state.update { if (it.aiProposal === proposal) it.copy(aiProposal = null) else it }
    }

    fun acceptAiProposal(proposal: NoteAiProposal, title: String, document: NoteDocument): NoteDocument? {
        if (_state.value.aiProposal !== proposal) return null
        rejectAiProposal(proposal)
        if (!isCurrent(proposal)) {
            _state.update { it.copy(aiError = staleProposal()) }
            return null
        }
        val updatedDocument = if (proposal.text == document.text) document else NoteDocument(proposal.text)
        cancelPendingAutoSave()
        val version = ++editVersion
        _state.update { it.copy(isSaved = false, errorMessage = null) }
        viewModelScope.launch { saveDraft(title, updatedDocument, version, proposal.scope) }
        return updatedDocument
    }

    fun cancelAi() {
        aiJob?.cancel()
        aiJob = null
        _state.update { it.copy(isProcessingNote = false, aiProposal = null, aiError = null) }
    }

    // A new draft may receive its first Room ID while the request is in flight.
    private fun isCurrent(proposal: NoteAiProposal): Boolean =
        proposal.sourceVersion == editVersion && editorScope === proposal.scope &&
            sessions.session.value?.scope === proposal.scope &&
            (proposal.noteId == null || proposal.noteId == currentNoteId)

    private fun staleProposal() = UiText.StringResource(R.string.note_ai_stale)

    private fun inactiveSession() = IllegalStateException("Сессия изменилась")

    fun scheduleAutoSave(title: String, document: NoteDocument) {
        val scope = editorScope ?: return
        val version = ++editVersion
        _state.update {
            it.copy(isSaved = false, errorMessage = null)
        }

        // Cancel only the waiting timer. A save that has already started
        // runs independently and is followed by the newest scheduled save.
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(800)
            viewModelScope.launch {
                saveDraft(title, document, version, scope)
            }
        }
    }

    suspend fun saveDraft(title: String, document: NoteDocument): Result<Unit> {
        val scope = editorScope ?: return Result.failure(inactiveSession())
        return saveDraft(title, document, editVersion, scope)
    }

    private suspend fun saveDraft(
        title: String, document: NoteDocument, version: Long, scope: SessionScope
    ): Result<Unit> =
        saveMutex.withLock {
            if (scope !== editorScope || scope !== sessions.session.value?.scope) {
                return@withLock Result.failure(inactiveSession())
            }
            if (version < lastSavedVersion) return@withLock Result.success(Unit)
            val emptyDraft = currentNoteId == null && title.isBlank() &&
                document.text.isBlank() && document.formatting == null
            if (emptyDraft || (title == lastSavedTitle && document == lastSavedDocument)) {
                lastSavedVersion = version
                _state.update { it.copy(isSaving = false, isSaved = version == editVersion, errorMessage = null) }
                return@withLock Result.success(Unit)
            }

            _state.update { it.copy(isSaving = true, errorMessage = null) }

            val result = try {
                val id = currentNoteId
                val noteResult = sessions.withActiveSession(scope) {
                    if (id == null) notesRepository.createNote(title, document.text, document.formatting)
                    else notesRepository.updateNote(id, title, document.text, document.formatting)
                } ?: Result.failure(inactiveSession())

                noteResult.map { note ->
                    currentNoteId = note.id
                    savedStateHandle["currentNoteId"] = note.id
                    lastSavedTitle = note.title
                    lastSavedDocument = NoteDocument(note.content, note.formatting)
                    lastSavedVersion = version
                    _state.update {
                        it.copy(
                            note = note,
                            isSaving = false,
                            isSaved = version == editVersion,
                            errorMessage = null
                        )
                    }
                }.map { Unit }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }

            if (result.isFailure) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        isSaved = false,
                        errorMessage = result.exceptionOrNull()?.message
                            ?: "Не удалось сохранить заметку"
                    )
                }
            }

            result
        }
}
