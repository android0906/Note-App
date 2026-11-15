package com.example.note_app_kotllin.data.models.dto

import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity
import com.example.note_app_kotllin.domain.models.User
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Locale

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    val createdAt: String,
    val avatarVersion: String? = null
) {
    private fun createdAtMillis(): Long =
        runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX", Locale.US)
                .parse(createdAt)?.time
        }.getOrNull() ?: createdAt.toLongOrNull() ?: System.currentTimeMillis()

    fun toDomainUser(): User {
        return User(
            id = id,
            name = name,
            email = email,
            createdAt = createdAtMillis()
        )
    }

    fun toEntityUser(): UserEntity {
        return UserEntity(
            id = id,
            name = name,
            email = email,
            createdAt = createdAtMillis()
        )
    }
}
