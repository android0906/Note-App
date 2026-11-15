package com.example.note_app_kotllin.data.datasoruces.remote.datasources

import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.managers.SessionScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.CancellationException
import com.example.note_app_kotllin.core.exceptions.NoteException
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteApiService
import com.example.note_app_kotllin.data.models.request.NoteDeleteRequest
import com.example.note_app_kotllin.data.models.request.NoteRequest
import com.example.note_app_kotllin.data.models.response.NoteResponse
import com.example.note_app_kotllin.data.models.response.NoteSyncResponse
import com.example.note_app_kotllin.domain.models.NoteFormatting
import okio.IOException
import retrofit2.HttpException
import javax.inject.Inject

class NoteRemoteDataSource @Inject constructor(
    private val noteApiService: NoteApiService
) {

    suspend fun getSyncChanges(scope: SessionScope, since: String? = null): NoteSyncResponse = safeCall {
        noteApiService.getSyncChanges(scope, since)
    }

    suspend fun createNote(
        scope: SessionScope,
        id: String,
        title: String,
        content: String,
        clientUpdatedAt: Long,
        formatting: NoteFormatting?
    ): NoteResponse = safeCall {
        noteApiService.createNote(
            scope,
            NoteRequest(
                title = title,
                content = content,
                id = id,
                clientUpdatedAt = clientUpdatedAt,
                formatting = formatting
            )
        )
    }

    suspend fun updateNote(
        scope: SessionScope,
        id: String,
        title: String,
        content: String,
        clientUpdatedAt: Long,
        formatting: NoteFormatting?
    ): NoteResponse = safeCall {
        noteApiService.updateNote(
            scope,
            id,
            NoteRequest(
                title = title,
                content = content,
                clientUpdatedAt = clientUpdatedAt,
                formatting = formatting
            )
        )
    }

    suspend fun deleteNoteById(scope: SessionScope, id: String, clientUpdatedAt: Long): NoteResponse = safeCall {
        noteApiService.deleteNoteById(
            scope,
            id,
            NoteDeleteRequest(clientUpdatedAt)
        )
    }

    private fun HttpException.errorCode(): String? = runCatching {
        val body = response()?.errorBody()?.use { it.string() } ?: return null
        Json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
            ?.get("code")?.jsonPrimitive?.content
    }.getOrNull()

    private suspend fun <T> safeCall(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: HttpException) {
            throw when (e.code()) {
                400 -> NoteException.ValidationError()
                401 -> NoteException.Unauthorized()
                404 -> NoteException.NoteNotFound()
                409 -> if (e.errorCode() == "NOTE_ID_CONFLICT") {
                    NoteException.ValidationError()
                } else {
                    NoteException.ServerError()
                }
                429 -> NoteException.ServerError()
                in 500..599 -> NoteException.ServerError()
                else -> NoteException.Unknown()
            }
        } catch (e: IOException) {
            throw NetworkException.NoInternet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw NoteException.Unknown()
        }
    }
}
