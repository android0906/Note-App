package com.example.note_app_kotllin.data.datasoruces.local.room.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query(
        """
        SELECT * FROM Notes
        WHERE userId = :userId AND isDeleted = 0
        ORDER BY updatedAt DESC, createdAt DESC
        """
    )
    fun getAllNotes(userId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM Notes WHERE id = :noteId AND userId = :userId LIMIT 1")
    suspend fun getNoteById(noteId: String, userId: String): NoteEntity?

    @Query(
        """
        SELECT * FROM Notes
        WHERE userId = :userId AND isSynced = 0
        ORDER BY updatedAt ASC
        """
    )
    suspend fun getUnsyncedNotes(userId: String): List<NoteEntity>

    @Query(
        """
        UPDATE Notes
        SET isDeleted = 1, isSynced = 0, updatedAt = :updatedAt
        WHERE id = :noteId AND userId = :userId AND isDeleted = 0
        """
    )
    suspend fun markNoteDeleted(noteId: String, userId: String, updatedAt: Long): Int

    /**
     * Acknowledge only the exact local version that was sent.
     * If the user edited the note while the request was in flight, updatedAt no longer
     * matches and the newer local edit remains unsynced.
     */
    @Query(
        """
        UPDATE Notes
        SET isSynced = 1, serverRevision = :serverRevision
        WHERE id = :noteId
          AND userId = :userId
          AND updatedAt = :expectedUpdatedAt
          AND isDeleted = :expectedDeleted
          AND isSynced = 0
          AND serverRevision <= :serverRevision
        """
    )
    suspend fun markNoteSynced(
        noteId: String,
        userId: String,
        expectedUpdatedAt: Long,
        expectedDeleted: Boolean,
        serverRevision: Long
    ): Int
}
