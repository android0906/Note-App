package com.example.note_app_kotllin.data.models.response

import com.example.note_app_kotllin.data.models.dto.AuthDto
import kotlinx.serialization.Serializable

@Serializable
data class LoginResponse(
    val success: Boolean,
    val data: AuthDto
)
