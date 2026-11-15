package com.example.note_app_kotllin.data.datasoruces.local.room.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

const val MAX_STYLE_LENGTH = 8_000

@Entity(tableName = "UserStyles")
data class UserStyleEntity(
    @PrimaryKey val userId: String,
    val manualText: String = "",
    val learnedText: String = "",
    val revision: Long = 0,
    val pendingEditId: String? = null
) {
    val text: String
        get() = listOf(manualText, learnedText).filter(String::isNotEmpty).joinToString("\n\n")
}
