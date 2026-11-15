package com.example.note_app_kotllin.data.repostories

import android.net.Uri
import com.example.note_app_kotllin.core.exceptions.UserException
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.datasoruces.local.AvatarImagePreparer
import com.example.note_app_kotllin.data.datasoruces.local.AvatarLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.UserLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.UserRemoteDataSource
import com.example.note_app_kotllin.domain.models.User
import com.example.note_app_kotllin.domain.models.UserAvatar
import com.example.note_app_kotllin.domain.repositories.IUserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val userRemoteDataSource: UserRemoteDataSource,
    private val userLocalDataSource: UserLocalDataSource,
    private val avatarCache: AvatarLocalDataSource,
    private val imagePreparer: AvatarImagePreparer,
    private val sessions: SessionManager
) : IUserRepository {
    private val profileMutex = Mutex()

    override fun observeUser(): Flow<User?> =
        combine(sessions.session, userLocalDataSource.observeUser()) { session, user ->
            user?.takeIf { it.id == session?.scope?.userId }?.toDomainUser()
        }.distinctUntilChanged()

    override suspend fun getAvatar(): UserAvatar? {
        val scope = sessions.load()?.scope ?: return null
        return avatarCache.get(scope.userId)?.takeIf { isActive(scope) }
    }

    override suspend fun syncUser(): Result<Unit> = result {
        val scope = sessions.load()?.scope ?: error("No active session")
        profileMutex.withLock {
            check(isActive(scope))
            val response = userRemoteDataSource.getUser(scope)
            val profile = response.data
            check(response.success && profile.id == scope.userId)
            check(sessions.updateProfile(scope, profile.toEntityUser()))
            if (profile.avatarVersion != null) {
                // A download failure leaves the confirmed avatar available from disk.
                result { refreshAvatar(scope, profile.avatarVersion) }
            }
        }
    }

    override suspend fun updateUser(name: String?, email: String?): Result<Unit> = result {
        val scope = sessions.load()?.scope ?: throw UserException.Unauthorized()
        profileMutex.withLock {
            if (!isActive(scope)) throw UserException.Unauthorized()
            val response = userRemoteDataSource.updateUser(scope, name, email)
            if (!response.success || response.data.id != scope.userId) throw UserException.ServerError()
            withContext(NonCancellable) {
                if (!sessions.updateProfile(scope, response.data.toEntityUser())) {
                    throw UserException.Unauthorized()
                }
            }
        }
    }

    override suspend fun uploadAvatar(source: Uri): Result<UserAvatar> = result {
        val scope = sessions.load()?.scope ?: error("No active session")
        val image = imagePreparer.prepare(source)
        profileMutex.withLock {
            check(isActive(scope))
            val confirmed = userRemoteDataSource.putAvatar(scope, image)
            check(isActive(scope))
            avatarCache.save(scope.userId, confirmed.bytes, confirmed.version)
        }
    }

    private suspend fun refreshAvatar(scope: SessionScope, remoteVersion: String) {
        if (avatarCache.get(scope.userId)?.version == remoteVersion) return
        check(isActive(scope))
        val avatar = userRemoteDataSource.getAvatar(scope)
        check(isActive(scope))
        avatarCache.save(scope.userId, avatar.bytes, avatar.version)
    }

    private fun isActive(scope: SessionScope): Boolean = sessions.session.value?.scope === scope

    private suspend fun <T> result(action: suspend () -> T): Result<T> = try {
        Result.success(action())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
