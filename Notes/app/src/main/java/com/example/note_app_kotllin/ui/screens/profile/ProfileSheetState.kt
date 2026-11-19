package com.example.note_app_kotllin.ui.screens.profile

import androidx.annotation.StringRes
import com.example.note_app_kotllin.domain.models.NoteAiModels
import com.example.note_app_kotllin.domain.models.User

sealed interface ProfileSheetState {
    data class Edit(
        val original: User,
        val name: String = original.name,
        val email: String = original.email,
        val showConfirmation: Boolean = false,
        val isSaving: Boolean = false,
        val isClosing: Boolean = false,
        @StringRes val nameError: Int? = null,
        @StringRes val emailError: Int? = null,
        @StringRes val saveError: Int? = null
    ) : ProfileSheetState {
        val changedName: String?
            get() = name.trim { it.isWhitespace() || it == '\uFEFF' }.takeUnless { it == original.name }
        val changedEmail: String?
            get() = email.trim { it.isWhitespace() || it == '\uFEFF' }.takeUnless { it == original.email }
        val hasChanges: Boolean get() = name != original.name || email != original.email
    }

    data class Models(
        val data: NoteAiModels? = null,
        val loadFailed: Boolean = false
    ) : ProfileSheetState
}
