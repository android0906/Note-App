package com.example.note_app_kotllin.data.models.response

import com.example.note_app_kotllin.data.models.dto.NoteDto
import kotlinx.serialization.Serializable

@Serializable
data class NoteSyncResponse(
    val success: Boolean,
    val data: NoteSyncData
) {
    @Serializable
    data class NoteSyncData(
        val items: List<NoteDto>,
        val serverTime: String
    )
}
