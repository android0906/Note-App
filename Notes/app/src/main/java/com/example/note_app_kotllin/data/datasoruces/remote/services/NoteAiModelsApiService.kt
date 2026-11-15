package com.example.note_app_kotllin.data.datasoruces.remote.services

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.domain.models.NoteAiModels
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Tag

interface NoteAiModelsApiService {
    @GET("/api/ai/models")
    suspend fun getModels(@Tag scope: SessionScope): NoteAiModelsResponse
}

@Serializable
data class NoteAiModelsResponse(val success: Boolean, val data: NoteAiModels)
