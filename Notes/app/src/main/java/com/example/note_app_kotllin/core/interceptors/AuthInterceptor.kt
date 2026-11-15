package com.example.note_app_kotllin.core.interceptors

import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val sessions: SessionManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val expected = request.tag(SessionScope::class.java)
        val session = sessions.session.value
        if (expected != null && session?.scope !== expected) {
            throw IOException("Session changed before the request was sent")
        }
        if (session == null) return chain.proceed(request)

        return chain.proceed(
            request.newBuilder()
                .tag(SessionScope::class.java, session.scope)
                .header("Authorization", "Bearer ${session.tokens.accessToken}")
                .build()
        )
    }
}
