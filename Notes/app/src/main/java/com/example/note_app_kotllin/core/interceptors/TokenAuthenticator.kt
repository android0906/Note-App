package com.example.note_app_kotllin.core.interceptors

import com.example.note_app_kotllin.core.exceptions.AuthException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenAuthenticator @Inject constructor(
    private val sessions: SessionManager
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse?.code == 401) return null
        val scope = response.request.tag(SessionScope::class.java) ?: return null
        val rejected = response.request.header("Authorization")?.removePrefix("Bearer ") ?: return null
        val refreshed = try {
            runBlocking { sessions.refresh(scope, rejected) }
        } catch (_: AuthException.InvalidRefreshToken) {
            return null
        } catch (e: AuthException) {
            throw IOException("Session refresh temporarily unavailable", e)
        } catch (e: NetworkException) {
            throw IOException("Session refresh temporarily unavailable", e)
        } ?: return null

        if (sessions.session.value?.scope !== scope) return null
        return response.request.newBuilder()
            .header("Authorization", "Bearer ${refreshed.tokens.accessToken}")
            .build()
    }
}
