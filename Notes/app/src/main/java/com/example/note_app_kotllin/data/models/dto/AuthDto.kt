package com.example.note_app_kotllin.data.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class AuthDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val user: UserDto
)
