package com.example.note_app_kotllin.data.datasoruces.local.room.daos

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserStyleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserStyleDao {
    @Query("SELECT * FROM UserStyles WHERE userId = :userId")
    fun observe(userId: String): Flow<UserStyleEntity?>

    @Query("SELECT * FROM UserStyles WHERE userId = :userId")
    suspend fun get(userId: String): UserStyleEntity?

    @Upsert
    suspend fun upsert(style: UserStyleEntity)
}
