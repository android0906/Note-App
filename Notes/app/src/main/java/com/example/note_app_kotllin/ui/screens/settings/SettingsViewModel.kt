package com.example.note_app_kotllin.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.exceptions.AvatarException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.exceptions.UserException
import com.example.note_app_kotllin.core.extensions.isValidEmail
import com.example.note_app_kotllin.core.extensions.isValidUserName
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.repositories.IAiRepository
import com.example.note_app_kotllin.domain.repositories.IAuthRepository
import com.example.note_app_kotllin.domain.repositories.IUserRepository
import com.example.note_app_kotllin.ui.screens.profile.ProfileSheetState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: IAuthRepository,
    private val userRepository: IUserRepository,
    private val aiRepository: IAiRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()
    private var modelsJob: Job? = null

    init {
        viewModelScope.launch {
            userRepository.observeUser().collect { user ->
                _state.update { it.copy(user = user) }
            }
        }
        syncUser()
    }

    fun logout() {
        if (_state.value.isLoggingOut) return
        _state.update { it.copy(isLoggingOut = true, profileError = null) }
        viewModelScope.launch {
            val result = authRepository.logout()
            _state.update {
                it.copy(
                    isLoggingOut = false,
                    profileError = if (result.isFailure) UiText.StringResource(R.string.profile_logout_error) else null
                )
            }
        }
    }

    fun uploadAvatar(source: Uri) {
        if (_state.value.isUploadingAvatar || _state.value.isLoggingOut) return
        _state.update { it.copy(isUploadingAvatar = true, profileError = null) }
        viewModelScope.launch {
            val result = userRepository.uploadAvatar(source)
            val message = result.exceptionOrNull()?.let { error ->
                val resource = when (error) {
                    is AvatarException.TooLarge -> R.string.profile_avatar_too_large
                    is AvatarException.InvalidImage -> R.string.profile_avatar_invalid
                    is NetworkException -> R.string.profile_avatar_offline
                    else -> R.string.profile_avatar_upload_error
                }
                UiText.StringResource(resource)
            }
            _state.update {
                it.copy(
                    avatar = result.getOrNull() ?: it.avatar,
                    isUploadingAvatar = false,
                    profileError = if (it.isLoggingOut) null else message
                )
            }
        }
    }

    fun openEditProfile() {
        _state.update { current ->
            val user = current.user
            if (user == null || current.profileSheet != null || current.isLoggingOut) current
            else current.copy(profileSheet = ProfileSheetState.Edit(user))
        }
    }

    fun changeProfileName(name: String) = updateEdit {
        if (it.isSaving || it.isClosing || it.showConfirmation) it
        else it.copy(name = name, nameError = null, saveError = null)
    }

    fun changeProfileEmail(email: String) = updateEdit {
        if (it.isSaving || it.isClosing || it.showConfirmation) it
        else it.copy(email = email, emailError = null, saveError = null)
    }

    fun canDismissEditProfile(): Boolean {
        val edit = _state.value.profileSheet as? ProfileSheetState.Edit ?: return true
        if (edit.isSaving) return false
        if (edit.isClosing || !edit.hasChanges) return true
        if (!edit.showConfirmation) updateEdit { it.copy(showConfirmation = true) }
        return false
    }

    fun editProfileDismissed() {
        _state.update {
            val edit = it.profileSheet as? ProfileSheetState.Edit ?: return@update it
            if (!edit.isSaving && (edit.isClosing || !edit.hasChanges)) it.copy(profileSheet = null)
            else it
        }
    }

    fun dismissProfileConfirmation() = updateEdit { it.copy(showConfirmation = false) }

    fun discardProfileChanges() = updateEdit {
        if (it.showConfirmation) it.copy(showConfirmation = false, isClosing = true) else it
    }

    fun saveProfileChanges() {
        val edit = _state.value.profileSheet as? ProfileSheetState.Edit ?: return
        if (!edit.showConfirmation || edit.isSaving || edit.isClosing) return
        val name = edit.changedName
        val email = edit.changedEmail
        val nameError = when {
            name == null -> null
            name.isBlank() -> R.string.error_empty_username
            !name.isValidUserName() -> R.string.error_invalid_username
            else -> null
        }
        val emailError = when {
            email == null -> null
            email.isBlank() -> R.string.error_empty_email
            !email.isValidEmail() -> R.string.error_invalid_email
            else -> null
        }
        val valid = nameError == null && emailError == null
        val hasPatch = name != null || email != null
        updateEdit {
            it.copy(
                showConfirmation = false,
                isSaving = valid && hasPatch,
                isClosing = !hasPatch,
                nameError = nameError,
                emailError = emailError,
                saveError = null
            )
        }
        if (!valid || !hasPatch) return

        viewModelScope.launch {
            val result = userRepository.updateUser(name, email)
            updateEdit { current ->
                val error = result.exceptionOrNull()
                current.copy(
                    isSaving = false,
                    isClosing = result.isSuccess,
                    emailError = if (error is UserException.EmailAlreadyRegistered) R.string.error_email_exists else null,
                    saveError = when (error) {
                        null, is UserException.EmailAlreadyRegistered -> null
                        is UserException.Unauthorized -> R.string.profile_save_unauthorized
                        is UserException.ValidationError -> R.string.error_auth_validation
                        is NetworkException.NoInternet -> R.string.error_auth_no_internet
                        is UserException.ServerError -> R.string.error_auth_server
                        else -> R.string.profile_save_error
                    }
                )
            }
        }
    }

    private fun updateEdit(transform: (ProfileSheetState.Edit) -> ProfileSheetState.Edit) {
        _state.update { current ->
            val edit = current.profileSheet as? ProfileSheetState.Edit ?: return@update current
            current.copy(profileSheet = transform(edit))
        }
    }

    fun openAiModels() {
        if (_state.value.profileSheet != null || _state.value.isLoggingOut) return
        loadAiModels()
    }

    fun retryAiModels() {
        if ((_state.value.profileSheet as? ProfileSheetState.Models)?.loadFailed == true) loadAiModels()
    }

    fun closeAiModels() {
        modelsJob?.cancel()
        modelsJob = null
        _state.update {
            if (it.profileSheet is ProfileSheetState.Models) it.copy(profileSheet = null) else it
        }
    }

    private fun loadAiModels() {
        val loading = ProfileSheetState.Models()
        _state.update { it.copy(profileSheet = loading) }
        modelsJob = viewModelScope.launch {
            val result = aiRepository.getNoteAiModels()
            _state.update {
                if (it.profileSheet === loading) {
                    it.copy(profileSheet = ProfileSheetState.Models(result.getOrNull(), result.isFailure))
                } else it
            }
        }
    }

    private suspend fun loadAvatar() {
        val previousAvatar = _state.value.avatar
        val avatar = userRepository.getAvatar()
        _state.update {
            if (it.avatar == previousAvatar) it.copy(avatar = avatar) else it
        }
    }

    fun syncUser() {
        viewModelScope.launch {
            loadAvatar()
            userRepository.syncUser().onSuccess { loadAvatar() }
        }
    }
}
