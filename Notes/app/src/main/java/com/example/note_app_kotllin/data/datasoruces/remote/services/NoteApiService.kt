package com.example.note_app_kotllin.data.datasoruces.remote.services

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.models.request.NoteDeleteRequest
import com.example.note_app_kotllin.data.models.request.NoteRequest
import com.example.note_app_kotllin.data.models.response.NoteResponse
import com.example.note_app_kotllin.data.models.response.NoteSyncResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Tag

interface NoteApiService {

    @GET("/api/notes/sync")
    suspend fun getSyncChanges(
        @Tag scope: SessionScope,
        @Query("since") since: String? = null
    ): NoteSyncResponse

    @POST("/api/notes")
    suspend fun createNote(@Tag scope: SessionScope, @Body noteRequest: NoteRequest): NoteResponse

    @PATCH("/api/notes/{id}")
    suspend fun updateNote(
        @Tag scope: SessionScope,
        @Path("id") id: String,
        @Body noteRequest: NoteRequest
    ): NoteResponse

    @HTTP(method = "DELETE", path = "/api/notes/{id}", hasBody = true)
    suspend fun deleteNoteById(
        @Tag scope: SessionScope,
        @Path("id") id: String,
        @Body request: NoteDeleteRequest
    ): NoteResponse
}
