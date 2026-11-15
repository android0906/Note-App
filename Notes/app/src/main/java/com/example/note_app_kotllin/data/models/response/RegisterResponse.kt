package com.example.note_app_kotllin.data.models.response

import com.example.note_app_kotllin.data.models.dto.UserDto
import kotlinx.serialization.Serializable

/**
 * Registration creates an account but does not create an authenticated session.
 * The user must sign in explicitly afterwards.
 */
@Serializable
data class RegisterResponse(
    val success: Boolean,
    val data: UserDto
)
