package com.example.note_app_kotllin.data.datasoruces.local.room

import androidx.room.TypeConverter
import com.example.note_app_kotllin.domain.models.NoteFormatting
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class NoteFormattingConverter {
    @TypeConverter
    fun encode(formatting: NoteFormatting?): String? = formatting?.let { Json.encodeToString(it) }

    @TypeConverter
    fun decode(value: String?): NoteFormatting? = value?.let {
        try {
            Json.decodeFromString<NoteFormatting>(it)
        } catch (_: SerializationException) {
            null // The plain text remains readable if metadata is damaged.
        }
    }
}
