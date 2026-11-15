package com.example.note_app_kotllin.data.models.response

import kotlinx.serialization.Serializable

@Serializable
data class RefreshResponse(
    val success: Boolean,
    val data: TokensDto
) {
    @Serializable
    data class TokensDto(
        val accessToken: String,
        val refreshToken: String,
        val tokenType: String = "Bearer"
    )
}
