package com.example.note_app_kotllin.domain.repositories

import android.net.Uri
import com.example.note_app_kotllin.domain.models.User
import com.example.note_app_kotllin.domain.models.UserAvatar
import kotlinx.coroutines.flow.Flow

interface IUserRepository {
    fun observeUser(): Flow<User?>
    suspend fun syncUser(): Result<Unit>
    suspend fun updateUser(name: String?, email: String?): Result<Unit>
    suspend fun getAvatar(): UserAvatar?
    suspend fun uploadAvatar(source: Uri): Result<UserAvatar>
}
