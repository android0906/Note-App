package com.example.note_app_kotllin.ui.screens.user_style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.MAX_STYLE_LENGTH
import com.example.note_app_kotllin.data.repostories.UserStyleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class UserStyleEditorState(
    val text: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val hasError: Boolean = false,
    val limitReached: Boolean = false
)

@HiltViewModel
class UserStyleViewModel @Inject constructor(
    private val styles: UserStyleRepository,
    private val sessions: SessionManager
) : ViewModel() {
    private val scope = sessions.session.value?.scope
    private val _state = MutableStateFlow(UserStyleEditorState())
    val state = _state.asStateFlow()
    private var timer: Job? = null
    private val saveMutex = Mutex()
    private var editVersion = 0L
    private var savedVersion = 0L

    init {
        viewModelScope.launch {
            if (scope != null) {
                styles.refresh(scope)
                styles.observe(scope).catch {
                    _state.update { it.copy(hasError = true) }
                }.collect { style ->
                    if (sessions.session.value?.scope !== scope) return@collect
                    if (editVersion == savedVersion) {
                        _state.update { it.copy(text = style?.text.orEmpty(), isLoading = false, isSaved = true, hasError = false) }
                    }
                }
            }
        }
        viewModelScope.launch {
            sessions.session.collect { session ->
                if (scope !== session?.scope) {
                    timer?.cancel()
                    _state.value = UserStyleEditorState()
                }
            }
        }
    }

    fun edit(text: String) {
        if (scope == null || scope !== sessions.session.value?.scope || _state.value.isLoading) return
        if (text.length > MAX_STYLE_LENGTH) {
            _state.update { it.copy(limitReached = true) }
            return
        }
        if (text == _state.value.text) return
        editVersion++
        _state.update { it.copy(text = text, isSaved = false, hasError = false, limitReached = false) }
        timer?.cancel()
        timer = viewModelScope.launch {
            delay(800)
            viewModelScope.launch { saveLatest() }
        }
    }

    suspend fun saveNow(): Boolean {
        timer?.cancel()
        while (editVersion != savedVersion) {
            if (!saveLatest()) return false
        }
        return true
    }

    private suspend fun saveLatest(): Boolean = saveMutex.withLock {
        if (editVersion == savedVersion) return@withLock true
        val active = scope?.takeIf { it === sessions.session.value?.scope } ?: return@withLock false
        val version = editVersion
        val text = _state.value.text
        _state.update { it.copy(isSaving = true, hasError = false) }
        val saved = try {
            styles.saveManual(active, text)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
        if (active !== sessions.session.value?.scope) return@withLock false
        if (saved) savedVersion = version
        _state.update {
            it.copy(isSaving = false, isSaved = saved && version == editVersion, hasError = !saved)
        }
        saved
    }
}
