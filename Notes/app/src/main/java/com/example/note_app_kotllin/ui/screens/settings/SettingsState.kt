package com.example.note_app_kotllin.ui.screens.settings

import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.domain.models.User
import com.example.note_app_kotllin.domain.models.UserAvatar
import com.example.note_app_kotllin.ui.screens.profile.ProfileSheetState

data class SettingsState(
    val user: User? = null,
    val profileSheet: ProfileSheetState? = null,
    val avatar: UserAvatar? = null,
    val isUploadingAvatar: Boolean = false,
    val isLoggingOut: Boolean = false,
    val profileError: UiText? = null
)
