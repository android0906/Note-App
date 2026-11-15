package com.example.note_app_kotllin.data.datasoruces.local

import android.content.Context
import android.util.AtomicFile
import com.example.note_app_kotllin.core.constants.AvatarLimits
import com.example.note_app_kotllin.domain.models.UserAvatar
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AvatarLocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()

    suspend fun get(userId: String): UserAvatar? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = avatarFile(userId)
            try {
                file.openRead().use { input ->
                    if (input.channel.size() !in 1L..AvatarLimits.MAX_JPEG_BYTES.toLong()) {
                        return@withLock null
                    }
                    UserAvatar(file.baseFile, sha256(input.readBytes()))
                }
            } catch (_: IOException) {
                null
            }
        }
    }

    suspend fun save(userId: String, bytes: ByteArray, version: String): UserAvatar =
        withContext(Dispatchers.IO) {
            require(bytes.size in 1..AvatarLimits.MAX_JPEG_BYTES && sha256(bytes) == version)
            mutex.withLock {
                val file = avatarFile(userId)
                val output = file.startWrite()
                try {
                    output.write(bytes)
                    file.finishWrite(output)
                } catch (e: IOException) {
                    file.failWrite(output)
                    throw e
                }
                if (file.baseFile.length() != bytes.size.toLong() || sha256(file.baseFile.readBytes()) != version) {
                    throw IOException("Could not commit the avatar cache")
                }
                UserAvatar(file.baseFile, version)
            }
        }

    private fun avatarFile(userId: String): AtomicFile {
        val filename = "${sha256(userId.encodeToByteArray())}.jpg"
        return AtomicFile(File(context.noBackupFilesDir, "avatars/$filename"))
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
