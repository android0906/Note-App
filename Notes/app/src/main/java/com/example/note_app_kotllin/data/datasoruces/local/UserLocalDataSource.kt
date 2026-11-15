package com.example.note_app_kotllin.data.datasoruces.local

import androidx.room.withTransaction
import com.example.note_app_kotllin.data.datasoruces.local.room.AppDatabase
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.UserDao
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserLocalDataSource @Inject constructor(
    private val userDao: UserDao,
    private val database: AppDatabase
) {
    suspend fun saveUser(user: UserEntity) {
        database.withTransaction {
            userDao.clearUser()
            userDao.insertUser(user)
        }
    }

    suspend fun getUser(): UserEntity? {
        return userDao.getUser()
    }

    fun observeUser(): Flow<UserEntity?> {
        return userDao.observeUser()
    }

    suspend fun clearUser() {
        userDao.clearUser()
    }
}
