package com.example.note_app_kotllin.data.models.request

import com.example.note_app_kotllin.domain.models.NoteFormatting
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class NoteRequest(
    val title: String,
    val content: String,
    val id: String? = null,
    val clientUpdatedAt: Long,
    @EncodeDefault val formatting: NoteFormatting? = null
)
