package com.example.note_app_kotllin.data.models.response

import com.example.note_app_kotllin.data.models.dto.UserDto
import kotlinx.serialization.Serializable

@Serializable
data class UserResponse(
    val success: Boolean,
    val data: UserDto
)
