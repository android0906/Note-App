package com.example.note_app_kotllin.data.repostories

import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.UserStyleDao
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.MAX_STYLE_LENGTH
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserStyleEntity
import com.example.note_app_kotllin.data.datasoruces.remote.services.UserApiService
import com.example.note_app_kotllin.data.models.dto.ManualStyleRequest
import com.example.note_app_kotllin.data.models.dto.UserStyleDto
import com.example.note_app_kotllin.data.models.dto.UserStyleResponse
import com.example.note_app_kotllin.data.sync.NoteSyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserStyleRepository @Inject constructor(
    private val dao: UserStyleDao,
    private val api: UserApiService,
    private val sessions: SessionManager,
    private val scheduler: NoteSyncScheduler
) {
    private val syncMutex = Mutex()

    fun observe(scope: SessionScope) = dao.observe(scope.userId)

    fun refresh(scope: SessionScope) = scheduler.requestStyleSync(scope.userId)

    suspend fun saveManual(scope: SessionScope, text: String): Boolean {
        require(text.length <= MAX_STYLE_LENGTH)
        val normalized = text.takeUnless(String::isBlank).orEmpty()
        return withContext(NonCancellable) {
            sessions.withActiveSession(scope) {
                val current = dao.get(scope.userId) ?: UserStyleEntity(scope.userId)
                if (current.text != normalized) {
                    dao.upsert(current.copy(
                        manualText = normalized,
                        learnedText = "",
                        pendingEditId = UUID.randomUUID().toString()
                    ))
                    scheduler.requestStyleSync(scope.userId, afterLocalChange = true)
                }
                true
            } ?: false
        }
    }

    /**
     * The server normally supplies the current style. If a local edit cannot be uploaded,
     * send it for this generation only while WorkManager keeps the edit queued.
     */
    suspend fun manualDraftForAi(scope: SessionScope): String? {
        if (dao.get(scope.userId)?.pendingEditId == null) return null
        sync(scope)
        val pending = dao.get(scope.userId)
        return pending?.manualText?.takeIf { pending.pendingEditId != null }
    }

    suspend fun cacheAiUpdate(scope: SessionScope, style: UserStyleDto) {
        cache(scope, style, acknowledgedEdit = null)
    }

    suspend fun sync(scope: SessionScope): Boolean = syncMutex.withLock {
        try {
            if (sessions.session.value?.scope !== scope) return@withLock true
            val local = dao.get(scope.userId)
            val editId = local?.pendingEditId
            val server = if (local != null && editId != null) {
                putManual(scope, local, editId)
            } else {
                api.getUserStyle(scope).requireStyle()
            }
            cache(scope, server, acknowledgedEdit = editId)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            // Periodic synchronization still checks servers that have yet to add this route.
            error.code() == 404
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun putManual(scope: SessionScope, local: UserStyleEntity, editId: String): UserStyleDto {
        val request = ManualStyleRequest(local.manualText, local.revision, editId)
        return try {
            api.putUserStyle(scope, request).requireStyle()
        } catch (error: HttpException) {
            if (error.code() != 409) throw error
            val latest = api.getUserStyle(scope).requireStyle()
            val active = sessions.withActiveSession(scope) {
                dao.get(scope.userId)?.pendingEditId == editId
            }
            if (active != true) return latest
            api.putUserStyle(scope, request.copy(baseRevision = latest.revision)).requireStyle()
        }
    }

    private suspend fun cache(scope: SessionScope, style: UserStyleDto, acknowledgedEdit: String?) {
        val remote = UserStyleEntity(scope.userId, style.manualText, style.learnedText, style.revision)
        check(remote.revision >= 0 && remote.text.length <= MAX_STYLE_LENGTH)
        sessions.withActiveSession(scope) {
            val current = dao.get(scope.userId)
            if (current?.pendingEditId == acknowledgedEdit && (current?.revision ?: 0) <= remote.revision) {
                if (current != remote && (current != null || remote.revision > 0)) dao.upsert(remote)
            }
        }
    }

    private fun UserStyleResponse.requireStyle(): UserStyleDto {
        check(success)
        return data
    }
}
