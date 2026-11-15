package com.example.note_app_kotllin.data.models.dto

import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteFormatting
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Locale

private val UnsentFormatting = NoteFormatting(version = 0)

@Serializable
data class NoteDto(
    val id: String,
    val title: String,
    val content: String,
    val createdAt: String,
    val updatedAt: String,
    val clientUpdatedAt: Long,
    val revision: Long = 1,
    val deletedAt: String? = null,
    val formatting: NoteFormatting? = UnsentFormatting
) {
    // Older servers omitted the field. A modern server uses an explicit null to clear it.
    val includesFormatting: Boolean get() = formatting != UnsentFormatting

    private fun parseTimestamp(value: String): Long {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX", Locale.US)
                .parse(value)?.time
        }.getOrNull() ?: value.toLongOrNull() ?: System.currentTimeMillis()
    }

    fun toDomainNote(): Note {
        return Note(
            id = id,
            title = title,
            content = content,
            createdAt = parseTimestamp(createdAt),
            updatedAt = clientUpdatedAt,
            isSynced = true,
            formatting = formatting.takeIf { includesFormatting }
        )
    }

    fun toEntityNote(userId: String, isSynced: Boolean = true, fallbackFormatting: NoteFormatting? = null): NoteEntity {
        return NoteEntity(
            id = id,
            userId = userId,
            title = title,
            content = content,
            createdAt = parseTimestamp(createdAt),
            updatedAt = clientUpdatedAt,
            isSynced = isSynced,
            isDeleted = deletedAt != null,
            serverRevision = revision,
            formatting = if (includesFormatting) formatting else fallbackFormatting
        )
    }
}
