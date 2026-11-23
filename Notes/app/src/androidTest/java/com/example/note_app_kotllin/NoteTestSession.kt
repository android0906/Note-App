package com.example.note_app_kotllin

import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.room.Room
import com.example.note_app_kotllin.core.managers.EncryptedCacheManager
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionTokens
import com.example.note_app_kotllin.data.datasoruces.local.UserLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.room.AppDatabase
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.AuthRemoteDataSource
import com.example.note_app_kotllin.data.datasoruces.remote.services.AuthApiService
import kotlinx.coroutines.runBlocking
import retrofit2.Retrofit
import java.util.UUID

internal class NoteTestSession(context: Context) : AutoCloseable {
    private val cachePrefix = "note-dialog-test-${UUID.randomUUID()}"
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val cache = EncryptedCacheManager(object : ContextWrapper(context) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int) =
            context.getSharedPreferences("$cachePrefix-$name", mode)
    })
    private val auth = Retrofit.Builder().baseUrl("http://127.0.0.1/").build()
        .create(AuthApiService::class.java)
    val manager = SessionManager(
        cache, UserLocalDataSource(database.userDao(), database), AuthRemoteDataSource(auth)
    )

    fun signIn() = runBlocking {
        val user = UserEntity(id = "dialog-test-user", name = "Test", email = "test@example.test", createdAt = 1)
        val expires = System.currentTimeMillis() / 1000 + 3600
        val claims = """{"sub":"${user.id}","exp":$expires}"""
        val payload = Base64.encodeToString(claims.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
        manager.activate(user, SessionTokens("header.$payload.signature", "test-refresh"))
    }

    override fun close() {
        runBlocking { manager.deactivate() }
        database.close()
    }
}
