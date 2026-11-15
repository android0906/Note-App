package com.example.note_app_kotllin.data.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class UserStyleDto(val manualText: String, val learnedText: String, val revision: Long)

@Serializable
data class UserStyleResponse(val success: Boolean, val data: UserStyleDto)

@Serializable
data class ManualStyleRequest(val text: String, val baseRevision: Long, val editId: String)
