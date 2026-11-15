package com.example.note_app_kotllin.data.datasoruces.remote.services

import com.example.note_app_kotllin.core.managers.SessionScope
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Tag

interface NoteAiApiService {
    @POST("/api/ai/{action}")
    suspend fun processNote(
        @Tag scope: SessionScope,
        @Path("action") action: String,
        @Body request: NoteAiRequest
    ): NoteAiResponse
}

@Serializable
@OptIn(ExperimentalSerializationApi::class)
data class NoteAiRequest(
    val text: String,
    @EncodeDefault val personalize: Boolean = true,
    val manualDraft: String? = null
)

@Serializable
data class NoteAiResponse(val success: Boolean, val data: NoteAiResult)

@Serializable
data class NoteAiResult(
    val result: String? = null,
    val updatedUserStyle: JsonElement? = null
)
