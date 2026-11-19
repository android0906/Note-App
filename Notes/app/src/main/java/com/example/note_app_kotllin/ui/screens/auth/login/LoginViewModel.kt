package com.example.note_app_kotllin.ui.screens.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.exceptions.AuthException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.extensions.isValidEmail
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.repositories.IAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: IAuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    fun updateEmail(value: String) =
        _state.update { if (it.isLoading) it else it.copy(email = value, emailError = null, errorMessage = null) }

    fun updatePassword(value: String) =
        _state.update { if (it.isLoading) it else it.copy(password = value, passwordError = null, errorMessage = null) }

    fun login() {
        val form = _state.value
        if (form.isLoading || form.isSuccess || !validate(form.email.trim(), form.password)) return
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            authRepository.login(form.email, form.password).onSuccess {
                _state.update { it.copy(isLoading = false, isSuccess = true) }
            }.onFailure { e ->
                val error = when (e) {
                    is AuthException.InvalidCredentials -> UiText.StringResource(R.string.error_invalid_credentials)
                    is AuthException.ValidationError -> UiText.StringResource(R.string.error_auth_validation)
                    is AuthException.ServerError -> UiText.StringResource(R.string.error_auth_server)
                    is AuthException.TooManyRequests -> UiText.StringResource(R.string.error_auth_rate_limit)
                    is NetworkException.NoInternet -> UiText.StringResource(R.string.error_auth_no_internet)
                    else -> UiText.StringResource(R.string.error_auth_unknown)
                }
                _state.update {
                    it.copy(isLoading = false, errorMessage = error)
                }
            }
        }
    }

    private fun validate(
        email: String,
        password: String,
    ): Boolean {

        val emailError = when {
            email.isBlank() -> UiText.StringResource(R.string.error_empty_email)
            !email.isValidEmail() -> UiText.StringResource(R.string.error_invalid_email)
            else -> null
        }

        val passwordError = when {
            password.isBlank() -> UiText.StringResource(R.string.error_empty_password)
            password.length > 128 -> UiText.StringResource(R.string.error_invalid_credentials)
            else -> null
        }

        _state.update {
            it.copy(
                emailError = emailError,
                passwordError = passwordError,
            )
        }

        return emailError == null && passwordError == null
    }
}
