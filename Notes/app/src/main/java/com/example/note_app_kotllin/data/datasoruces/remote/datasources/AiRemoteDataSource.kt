package com.example.note_app_kotllin.data.datasoruces.remote.datasources

import com.example.note_app_kotllin.core.exceptions.AiException
import com.example.note_app_kotllin.core.managers.AppNetworkManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiApiService
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiModelsApiService
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiRequest
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiResult
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteAiModels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import javax.inject.Inject

class AiRemoteDataSource @Inject constructor(
    private val noteAiApiService: NoteAiApiService,
    private val noteAiModelsApiService: NoteAiModelsApiService,
    private val network: AppNetworkManager
) {
    suspend fun getNoteAiModels(scope: SessionScope): NoteAiModels {
        val response = noteAiModelsApiService.getModels(scope)
        val models = response.data
        check(response.success && models.selectedModel.isNotBlank() &&
            models.selectedModel in models.availableModels)
        return models
    }

    suspend fun processNote(
        scope: SessionScope, text: String, mode: NoteAiMode, manualDraft: String?
    ): NoteAiResult {
        val action = when (mode) {
            NoteAiMode.CONTINUE -> "continue"
            NoteAiMode.SUMMARIZE -> "summarize"
        }
        val response = try {
            noteAiApiService.processNote(scope, action, NoteAiRequest(text, manualDraft = manualDraft))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            throw AiException.ServerError(noteAiError(e))
        } catch (e: InterruptedIOException) {
            currentCoroutineContext().ensureActive()
            throw AiException.ServerError("Истекло время ожидания ответа ИИ. Попробуйте ещё раз")
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            val message = if (network.isConnected.value) "Сервер заметок недоступен. Попробуйте позже"
            else "Нет подключения к интернету"
            throw AiException.ServerError(message)
        } catch (_: Exception) {
            throw AiException.ServerError("Сервер вернул некорректный результат обработки")
        }

        return response.data.takeIf { response.success }
            ?: throw AiException.ServerError("Сервер вернул некорректный результат обработки")
    }

    private fun noteAiError(error: HttpException): String {
        val code = runCatching {
            error.response()?.errorBody()?.use {
                Json.parseToJsonElement(it.string()).jsonObject["error"]?.jsonObject
                    ?.get("code")?.jsonPrimitive?.content
            }
        }.getOrNull()
        return when (code) {
            "AI_NOT_CONFIGURED", "AI_PROVIDER_AUTH" -> "Проверьте настройки доступа к ИИ на сервере"
            "AI_MODEL_UNAVAILABLE" -> "Модель Gemma сейчас недоступна"
            "AI_PROVIDER_INPUT" -> "Google отклонил запрос на обработку заметки"
            "AI_RESPONSE_BLOCKED" -> "ИИ не смог обработать этот текст"
            "AI_EMPTY_RESPONSE" -> "ИИ вернул пустой ответ. Попробуйте ещё раз"
            "AI_INVALID_RESPONSE" -> "ИИ вернул некорректный результат"
            "AI_INCOMPLETE_RESPONSE" -> "ИИ не завершил обработку. Попробуйте ещё раз"
            "AI_OUTPUT_TOO_LONG" -> "Результат ИИ превышает допустимую длину заметки"
            "AI_CANCELLED" -> "Обработка заметки отменена"
            else -> when (error.code()) {
                400, 413 -> "Проверьте текст заметки и его длину"
                401, 403 -> "Войдите в аккаунт, чтобы обработать заметку"
                404 -> "Обработка заметок ИИ недоступна на сервере"
                408, 504 -> "ИИ не ответил вовремя. Попробуйте ещё раз"
                429 -> "Достигнут лимит запросов к ИИ. Попробуйте позже"
                else -> "Сервис ИИ недоступен. Попробуйте позже"
            }
        }
    }
}
