package com.example.note_app_kotllin.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.ui.screens.settings.SettingsViewModel

@Composable
fun ProfileRoute(
    onBackClick: () -> Unit,
    onUserStyleClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val profile by viewModel.state.collectAsStateWithLifecycle()
    val avatarPicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadAvatar(uri)
    }

    ProfileScreen(
        userName = profile.user?.name ?: stringResource(R.string.profile_name_unavailable),
        userEmail = profile.user?.email ?: stringResource(R.string.profile_email_unavailable),
        userAvatar = profile.avatar?.file?.toUri(),
        avatarVersion = profile.avatar?.version,
        isUploadingAvatar = profile.isUploadingAvatar,
        isLoggingOut = profile.isLoggingOut,
        errorMessage = profile.profileError?.asString(),
        onBackClick = onBackClick,
        onEditAvatarClick = { avatarPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        onEditProfileClick = if (profile.user == null || profile.isLoggingOut) null else viewModel::openEditProfile,
        onAiAssistantClick = viewModel::openAiModels,
        onUserStyleClick = onUserStyleClick,
        onLogoutClick = viewModel::logout,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    )

    when (val sheet = profile.profileSheet) {
        is ProfileSheetState.Edit -> EditProfileSheet(
            state = sheet,
            onNameChange = viewModel::changeProfileName,
            onEmailChange = viewModel::changeProfileEmail,
            canDismiss = viewModel::canDismissEditProfile,
            onDismiss = viewModel::editProfileDismissed,
            onDismissConfirmation = viewModel::dismissProfileConfirmation,
            onDiscard = viewModel::discardProfileChanges,
            onSave = viewModel::saveProfileChanges
        )
        is ProfileSheetState.Models -> AiModelsSheet(
            state = sheet,
            onDismiss = viewModel::closeAiModels,
            onRetry = viewModel::retryAiModels
        )
        null -> Unit
    }
}
