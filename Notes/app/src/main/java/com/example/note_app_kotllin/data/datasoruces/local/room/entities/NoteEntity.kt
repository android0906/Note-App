package com.example.note_app_kotllin.data.datasoruces.local.room.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteFormatting

@Entity(
    tableName = "Notes",
    primaryKeys = ["userId", "id"],
    indices = [
        Index(value = ["userId", "isDeleted", "updatedAt"])
    ]
)
data class NoteEntity(
    val id: String,
    @ColumnInfo(defaultValue = "''") val userId: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isSynced: Boolean,
    val isDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val serverRevision: Long = 0,
    val formatting: NoteFormatting? = null
) {
    fun toDomainNote(): Note {
        return Note(
            id = id,
            title = title,
            content = content,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isSynced = isSynced,
            formatting = formatting
        )
    }
}
