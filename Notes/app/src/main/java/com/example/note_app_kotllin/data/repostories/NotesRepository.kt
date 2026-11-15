package com.example.note_app_kotllin.data.repostories

import com.example.note_app_kotllin.core.exceptions.NoteException
import com.example.note_app_kotllin.core.managers.CacheManager
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.datasoruces.local.NoteLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.NoteRemoteDataSource
import com.example.note_app_kotllin.data.sync.NoteSyncScheduler
import com.example.note_app_kotllin.domain.models.MAX_NOTE_TEXT_LENGTH
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotesRepository @Inject constructor(
    private val local: NoteLocalDataSource,
    private val remote: NoteRemoteDataSource,
    private val sessions: SessionManager,
    private val cache: CacheManager,
    private val scheduler: NoteSyncScheduler
) : INotesRepository {
    private val syncMutex = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getAllNotes(): Flow<List<Note>> =
        sessions.session.map { it?.scope }.distinctUntilChanged().flatMapLatest { scope ->
            if (scope == null) flowOf(emptyList())
            else local.getAllNotes(scope.userId).map { notes -> notes.map(NoteEntity::toDomainNote) }
        }

    override fun requestSync() {
        val userId = sessions.session.value?.scope?.userId ?: return
        scheduler.ensurePeriodicSync(userId)
        scheduler.requestSync(userId)
    }

    override suspend fun syncNotes(expectedUserId: String?): Result<Unit> = result {
        val scope = sessions.load()?.scope ?: return@result
        if (expectedUserId != null && scope.userId != expectedUserId) return@result
        syncMutex.withLock {
            requireActive(scope)
            for (note in local.getUnsyncedNotes(scope.userId)) {
                requireActive(scope)
                val response = try {
                    upload(scope, note)
                } catch (_: NoteException.ValidationError) {
                    // Keep the rejected local version. Other notes can still sync.
                    continue
                } catch (e: NoteException.NoteNotFound) {
                    // DELETE with a timestamp creates a tombstone for a free ID. A 404
                    // means the ID cannot be deleted with this account.
                    if (!note.isDeleted) throw e
                    continue
                }
                check(response.success && response.data.id == note.id)
                val remoteVersion = response.data.toEntityNote(
                    userId = scope.userId,
                    fallbackFormatting = note.formatting.takeIf { note.content == response.data.content }
                )
                local.transaction {
                    requireActive(scope)
                    val acknowledged = if (remoteVersion.updatedAt == note.updatedAt &&
                        remoteVersion.isDeleted == note.isDeleted &&
                        (note.isDeleted || remoteVersion.sameContent(note))
                    ) {
                        local.markNoteSynced(
                            note.id, note.userId, note.updatedAt, note.isDeleted,
                            remoteVersion.serverRevision
                        )
                    } else 0
                    if (acknowledged == 0) mergeRemote(remoteVersion, response.data.includesFormatting)
                }
            }

            val cursorKey = "notes_sync_cursor_${scope.userId}"
            val since = cache.getString(cursorKey).first().ifEmpty { null }
            requireActive(scope)
            val changes = remote.getSyncChanges(scope, since)
            check(changes.success && changes.data.serverTime.isNotBlank())
            local.transaction {
                requireActive(scope)
                for (item in changes.data.items) {
                    mergeRemote(item.toEntityNote(scope.userId), item.includesFormatting)
                }
            }
            requireActive(scope)
            cache.setString(cursorKey, changes.data.serverTime)
        }
    }

    private suspend fun upload(scope: SessionScope, note: NoteEntity) = when {
        note.isDeleted -> remote.deleteNoteById(scope, note.id, note.updatedAt)
        note.serverRevision == 0L ->
            remote.createNote(scope, note.id, note.title, note.content, note.updatedAt, note.formatting)
        else -> try {
            remote.updateNote(scope, note.id, note.title, note.content, note.updatedAt, note.formatting)
        } catch (_: NoteException.NoteNotFound) {
            requireActive(scope)
            remote.createNote(scope, note.id, note.title, note.content, note.updatedAt, note.formatting)
        }
    }

    private suspend fun mergeRemote(remoteVersion: NoteEntity, includesFormatting: Boolean) {
        val current = local.getNoteById(remoteVersion.id, remoteVersion.userId)
        val version = if (!includesFormatting && current?.content == remoteVersion.content) {
            remoteVersion.copy(formatting = current.formatting)
        } else remoteVersion
        if (shouldApplyRemote(current, version)) local.insertNote(version)
    }

    override suspend fun getNoteById(id: String): Result<Note> = result {
        val scope = currentScope()
        val note = local.getNoteById(id, scope.userId)?.takeUnless { it.isDeleted }
        requireActive(scope)
        note?.toDomainNote() ?: throw NoSuchElementException("Заметка не найдена")
    }

    override suspend fun createNote(title: String, content: String, formatting: NoteFormatting?): Result<Note> = result {
        val scope = currentScope()
        validateContent(title, content)
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            id = UUID.randomUUID().toString(),
            userId = scope.userId,
            title = title,
            content = content,
            createdAt = now,
            updatedAt = now,
            isSynced = false,
            formatting = formatting
        )
        local.insertNote(note)
        scheduler.requestSync(scope.userId, afterLocalChange = true)
        note.toDomainNote()
    }

    override suspend fun updateNote(id: String, title: String, content: String, formatting: NoteFormatting?): Result<Note> = result {
        val scope = currentScope()
        validateContent(title, content)
        val updated = local.transaction {
            val note = local.getNoteById(id, scope.userId)?.takeUnless { it.isDeleted }
                ?: throw NoSuchElementException("Заметка не найдена или удалена")
            note.copy(
                title = title,
                content = content,
                updatedAt = maxOf(System.currentTimeMillis(), note.updatedAt + 1),
                isSynced = false,
                formatting = formatting
            ).also { local.insertNote(it) }
        }
        scheduler.requestSync(scope.userId, afterLocalChange = true)
        updated.toDomainNote()
    }

    override suspend fun deleteNote(id: String): Result<Unit> = result {
        val scope = currentScope()
        val changed = local.transaction {
            val note = local.getNoteById(id, scope.userId)
                ?: throw NoSuchElementException("Заметка не найдена")
            if (note.isDeleted) return@transaction false
            val timestamp = maxOf(System.currentTimeMillis(), note.updatedAt + 1)
            local.markNoteDeleted(id, scope.userId, timestamp) > 0
        }
        if (changed) scheduler.requestSync(scope.userId, afterLocalChange = true)
    }

    private fun currentScope(): SessionScope = sessions.session.value?.scope
        ?: error("Для работы с заметками необходимо войти в аккаунт")

    private fun requireActive(scope: SessionScope) {
        check(sessions.session.value?.scope === scope) { "Сессия изменилась" }
    }

    private fun validateContent(title: String, content: String) {
        require(title.length <= 200) { "Заголовок должен содержать не более 200 символов" }
        require(content.length <= MAX_NOTE_TEXT_LENGTH) { "Текст должен содержать не более 100 000 символов" }
    }

    private suspend fun <T> result(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun NoteEntity.sameContent(other: NoteEntity): Boolean =
    title == other.title && content == other.content && formatting == other.formatting

internal fun shouldApplyRemote(local: NoteEntity?, remote: NoteEntity): Boolean {
    if (local == null) return true
    if (local.updatedAt != remote.updatedAt) return remote.updatedAt > local.updatedAt
    if (remote.serverRevision < local.serverRevision) return false
    // The backend gives deletes priority over active versions at the same timestamp.
    if (local.isDeleted != remote.isDeleted) return remote.isDeleted
    return remote.serverRevision > local.serverRevision ||
        (!local.isSynced && (local.isDeleted || local.sameContent(remote)))
}
