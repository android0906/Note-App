package com.example.note_app_kotllin.ui.screens.auth.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.exceptions.AuthException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.extensions.isValidEmail
import com.example.note_app_kotllin.core.extensions.isValidPassword
import com.example.note_app_kotllin.core.extensions.isValidUserName
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.repositories.IAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: IAuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterState())
    val state = _state.asStateFlow()

    fun updateUserName(value: String) =
        _state.update { if (it.isLoading) it else it.copy(userName = value, userNameError = null, errorMessage = null) }

    fun updateEmail(value: String) =
        _state.update { if (it.isLoading) it else it.copy(email = value, emailError = null, errorMessage = null) }

    fun updatePassword(value: String) =
        _state.update { if (it.isLoading) it else it.copy(password = value, passwordError = null, errorMessage = null) }

    fun updateConfirmPassword(value: String) =
        _state.update { if (it.isLoading) it else it.copy(confirmPassword = value, confirmPasswordError = null, errorMessage = null) }

    fun register() {
        val form = _state.value
        if (form.isLoading || form.isSuccess) return
        if (!validate(form.userName.trim(), form.email.trim(), form.password, form.confirmPassword)) return
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            authRepository.register(form.userName, form.email, form.password)
                .onSuccess {
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                }
                .onFailure { e ->
                    val error = when (e) {
                        is AuthException.EmailAlreadyExists -> UiText.StringResource(R.string.error_email_exists)
                        is AuthException.ValidationError -> UiText.StringResource(R.string.error_auth_validation)
                        is AuthException.ServerError -> UiText.StringResource(R.string.error_auth_server)
                        is AuthException.TooManyRequests -> UiText.StringResource(R.string.error_auth_rate_limit)
                        is NetworkException.NoInternet -> UiText.StringResource(R.string.error_auth_no_internet)
                        else -> UiText.StringResource(R.string.error_auth_unknown)
                    }
                    _state.update { it.copy(isLoading = false, errorMessage = error) }
                }
        }
    }

    private fun validate(
        userName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        val userNameError = when {
            userName.isBlank() -> UiText.StringResource(R.string.error_empty_username)
            !userName.isValidUserName() -> UiText.StringResource(R.string.error_invalid_username)
            else -> null
        }

        val emailError = when {
            email.isBlank() -> UiText.StringResource(R.string.error_empty_email)
            !email.isValidEmail() -> UiText.StringResource(R.string.error_invalid_email)
            else -> null
        }

        val passwordError = when {
            password.isBlank() -> UiText.StringResource(R.string.error_empty_password)
            !password.isValidPassword() -> UiText.StringResource(R.string.error_invalid_password)
            else -> null
        }

        val confirmPasswordError = when {
            confirmPassword.isBlank() -> UiText.StringResource(R.string.error_empty_confirm_password)
            confirmPassword != password -> UiText.StringResource(R.string.error_passwords_not_match)
            else -> null
        }

        _state.update {
            it.copy(
                userNameError = userNameError,
                emailError = emailError,
                passwordError = passwordError,
                confirmPasswordError = confirmPasswordError
            )
        }

        return listOf(userNameError, emailError, passwordError, confirmPasswordError)
            .all { it == null }
    }
}
