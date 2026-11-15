package com.example.note_app_kotllin.data.repostories

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.exceptions.AiException
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.AiRemoteDataSource
import com.example.note_app_kotllin.data.models.dto.UserStyleDto
import com.example.note_app_kotllin.domain.models.MAX_NOTE_TEXT_LENGTH
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteAiModels
import com.example.note_app_kotllin.domain.repositories.IAiRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import javax.inject.Inject

class AiRepository @Inject constructor(
    private val aiRemoteDataSource: AiRemoteDataSource,
    private val sessions: SessionManager,
    private val styles: UserStyleRepository
) : IAiRepository {

    override suspend fun getNoteAiModels(): Result<NoteAiModels> = try {
        val scope = sessions.session.value?.scope
            ?: throw AiException.Unauthorized("Войдите в аккаунт, чтобы посмотреть модели")
        val models = aiRemoteDataSource.getNoteAiModels(scope)
        check(sessions.session.value?.scope === scope)
        Result.success(models)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun processNote(scope: SessionScope, text: String, mode: NoteAiMode): Result<String> = try {
        if (sessions.session.value?.scope !== scope) {
            throw AiException.Unauthorized("Сессия изменилась. Повторите обработку заметки")
        }
        val manualDraft = try {
            styles.manualDraftForAi(scope)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        val response = aiRemoteDataSource.processNote(scope, text, mode, manualDraft)
        if (sessions.session.value?.scope !== scope) {
            throw AiException.Unauthorized("Сессия изменилась. Повторите обработку заметки")
        }
        response.updatedUserStyle?.let { payload ->
            try {
                styles.cacheAiUpdate(scope, Json.decodeFromJsonElement<UserStyleDto>(payload))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                runCatching { styles.refresh(scope) }
            }
        }
        val result = response.result?.takeIf { it.isNotBlank() && it.length <= MAX_NOTE_TEXT_LENGTH }
            ?: throw AiException.ServerError("Сервер вернул некорректный результат обработки")
        Result.success(result)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
