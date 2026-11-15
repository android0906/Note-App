package com.example.note_app_kotllin.data.datasoruces.local

import androidx.room.withTransaction
import com.example.note_app_kotllin.data.datasoruces.local.room.AppDatabase
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.NoteDao
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteLocalDataSource @Inject constructor(
    private val noteDao: NoteDao,
    private val database: AppDatabase
) {
    suspend fun <T> transaction(block: suspend () -> T): T = database.withTransaction(block)

    fun getAllNotes(userId: String): Flow<List<NoteEntity>> =
        noteDao.getAllNotes(userId)

    suspend fun getNoteById(id: String, userId: String): NoteEntity? =
        noteDao.getNoteById(id, userId)

    suspend fun insertNote(note: NoteEntity) =
        noteDao.insertNote(note)

    suspend fun getUnsyncedNotes(userId: String): List<NoteEntity> =
        noteDao.getUnsyncedNotes(userId)

    suspend fun markNoteDeleted(id: String, userId: String, updatedAt: Long): Int =
        noteDao.markNoteDeleted(id, userId, updatedAt)

    suspend fun markNoteSynced(
        id: String,
        userId: String,
        expectedUpdatedAt: Long,
        expectedDeleted: Boolean,
        serverRevision: Long
    ): Int = noteDao.markNoteSynced(
        id, userId, expectedUpdatedAt, expectedDeleted, serverRevision
    )
}
