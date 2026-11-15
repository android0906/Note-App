package com.example.note_app_kotllin.core.exceptions

sealed class AiException(override val message: String) : Exception(message) {
    data class Unauthorized(override val message: String = "Missing or invalid API key") : AiException(message)
    data class ServerError(override val message: String = "Something went wrong on AI server") : AiException(message)
}
