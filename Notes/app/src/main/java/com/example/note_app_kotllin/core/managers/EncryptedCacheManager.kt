package com.example.note_app_kotllin.core.managers

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.note_app_kotllin.core.constants.CacheKeys
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedCacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val encryptedPrefs = EncryptedSharedPreferences.create(
        context,
        CacheKeys.SECURE_APP_CACHE,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun readSessionTokens(): SessionTokens? {
        val access = encryptedPrefs.getString(CacheKeys.ACCESS_TOKEN, null)
        val refresh = encryptedPrefs.getString(CacheKeys.REFRESH_TOKEN, null)
        if (access.isNullOrBlank() || refresh.isNullOrBlank()) return null
        return SessionTokens(access, refresh)
    }

    fun writeSessionTokens(tokens: SessionTokens?) {
        val editor = encryptedPrefs.edit()
        if (tokens == null) {
            editor.remove(CacheKeys.ACCESS_TOKEN).remove(CacheKeys.REFRESH_TOKEN)
        } else {
            editor.putString(CacheKeys.ACCESS_TOKEN, tokens.accessToken)
                .putString(CacheKeys.REFRESH_TOKEN, tokens.refreshToken)
        }
        check(editor.commit()) { "Could not persist the session" }
    }
}
