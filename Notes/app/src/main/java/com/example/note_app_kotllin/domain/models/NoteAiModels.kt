package com.example.note_app_kotllin.domain.models

import kotlinx.serialization.Serializable

@Serializable
data class NoteAiModels(
    val availableModels: List<String>,
    val selectedModel: String
)
