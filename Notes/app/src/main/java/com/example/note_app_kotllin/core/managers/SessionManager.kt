package com.example.note_app_kotllin.core.managers

import android.util.Base64
import com.example.note_app_kotllin.core.exceptions.AuthException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.data.datasoruces.local.UserLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.AuthRemoteDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Identity of one sign-in. Token rotation keeps the same scope. */
class SessionScope(val userId: String)

class SessionTokens(val accessToken: String, val refreshToken: String)

class UserSession(val scope: SessionScope, val tokens: SessionTokens)

@Singleton
class SessionManager @Inject constructor(
    private val cache: EncryptedCacheManager,
    private val users: UserLocalDataSource,
    private val auth: AuthRemoteDataSource
) {
    private val mutex = Mutex()
    private var initialized = false
    private val _session = MutableStateFlow<UserSession?>(null)
    val session = _session.asStateFlow()

    suspend fun load(): UserSession? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!initialized) {
                val profile = users.getUser()
                val tokens = cache.readSessionTokens()
                if (profile != null && tokens != null &&
                    accessClaims(tokens.accessToken)?.first == profile.id
                ) {
                    _session.value = UserSession(SessionScope(profile.id), tokens)
                }
                initialized = true
            }
            _session.value
        }
    }

    suspend fun activate(user: UserEntity, tokens: SessionTokens) {
        check(accessClaims(tokens.accessToken)?.first == user.id && tokens.refreshToken.isNotBlank())
        withContext(Dispatchers.IO + NonCancellable) {
            mutex.withLock {
                _session.value = null
                cache.writeSessionTokens(null)
                users.saveUser(user)
                cache.writeSessionTokens(tokens)
                initialized = true
                _session.value = UserSession(SessionScope(user.id), tokens)
            }
        }
    }

    suspend fun deactivate(): SessionTokens? = withContext(Dispatchers.IO + NonCancellable) {
        load()
        mutex.withLock {
            val tokens = _session.value?.tokens
            clearLocked()
            tokens
        }
    }

    suspend fun restore(): UserSession? {
        val current = load() ?: return null
        val expiry = accessClaims(current.tokens.accessToken)?.second ?: 0L
        if (expiry > System.currentTimeMillis() / 1000) return current
        return try {
            refresh(current.scope, current.tokens.accessToken)
        } catch (_: AuthException.InvalidRefreshToken) {
            null
        } catch (_: AuthException) {
            _session.value?.takeIf { it.scope === current.scope }
        } catch (_: NetworkException) {
            _session.value?.takeIf { it.scope === current.scope }
        }
    }

    suspend fun refresh(scope: SessionScope, rejectedToken: String): UserSession? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = _session.value?.takeIf { it.scope === scope } ?: return@withLock null
                if (current.tokens.accessToken != rejectedToken) return@withLock current

                // Complete rotation and persistence together even if the initiating screen or
                // worker is stopped while the server is processing the refresh.
                withContext(NonCancellable) {
                    val result = try {
                        auth.refresh(current.tokens.refreshToken)
                    } catch (e: AuthException.InvalidRefreshToken) {
                        clearLocked()
                        throw e
                    }
                    val data = result.data
                    if (!result.success || data.refreshToken.isBlank() ||
                        accessClaims(data.accessToken)?.first != scope.userId
                    ) {
                        throw AuthException.ServerError()
                    }
                    val tokens = SessionTokens(data.accessToken, data.refreshToken)
                    cache.writeSessionTokens(tokens)
                    UserSession(scope, tokens).also { _session.value = it }
                }
            }
        }

    suspend fun updateProfile(scope: SessionScope, user: UserEntity): Boolean = mutex.withLock {
        if (_session.value?.scope !== scope || user.id != scope.userId) return@withLock false
        users.saveUser(user)
        true
    }

    /** Keeps a local write bound to the sign-in that authorized it. */
    suspend fun <T> withActiveSession(scope: SessionScope, write: suspend () -> T): T? =
        mutex.withLock {
            if (_session.value?.scope !== scope) return@withLock null
            write()
        }

    private suspend fun clearLocked() {
        cache.writeSessionTokens(null)
        _session.value = null
        users.clearUser()
    }

    // Used for local routing only. The server verifies the signature and authorization.
    private fun accessClaims(token: String): Pair<String, Long>? = runCatching {
        val segments = token.split('.')
        require(segments.size == 3)
        val payload = Base64.decode(segments[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val claims = Json.parseToJsonElement(payload.decodeToString()).jsonObject
        val subject = requireNotNull(claims["sub"]?.jsonPrimitive?.content).also {
            require(it.isNotBlank())
        }
        subject to requireNotNull(claims["exp"]?.jsonPrimitive?.longOrNull)
    }.getOrNull()
}
