package com.example.note_app_kotllin.data.repostories

import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionTokens
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.AuthRemoteDataSource
import com.example.note_app_kotllin.domain.models.User
import com.example.note_app_kotllin.domain.repositories.IAuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class AuthRepository @Inject constructor(
    private val remoteDataSource: AuthRemoteDataSource,
    private val sessions: SessionManager
) : IAuthRepository {
    override suspend fun register(userName: String, email: String, password: String): Result<User> = result {
        val response = remoteDataSource.register(userName.trim(), email.trim(), password)
        check(response.success)
        response.data.toDomainUser()
    }

    override suspend fun login(email: String, password: String): Result<User> = result {
        val response = remoteDataSource.login(email.trim(), password)
        check(response.success)
        val data = response.data
        val user = data.user.toEntityUser()
        sessions.activate(user, SessionTokens(data.accessToken, data.refreshToken))
        user.toDomainUser()
    }

    override suspend fun logout(): Result<Unit> = result {
        // Local sign-out works offline. Revoke the captured token if the server is reachable.
        withContext(Dispatchers.IO + NonCancellable) {
            val tokens = sessions.deactivate()
            if (tokens != null) {
                try {
                    remoteDataSource.logout(tokens.refreshToken)
                } catch (e: Exception) {
                    Timber.d("Server sign-out failed (%s)", e.javaClass.simpleName)
                    throw e
                }
            }
        }
    }

    private suspend fun <T> result(action: suspend () -> T): Result<T> = try {
        Result.success(action())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
