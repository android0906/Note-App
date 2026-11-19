package com.example.note_app_kotllin.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.core.managers.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val sessions: SessionManager
) : ViewModel() {
    private val _state = MutableStateFlow(SplashState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                sessions.restore()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A local storage failure must not leave a blank startup screen.
            }
            sessions.session.collect { session ->
                _state.value = SplashState(isAuthenticated = session != null, isLoading = false)
            }
        }
    }
}
