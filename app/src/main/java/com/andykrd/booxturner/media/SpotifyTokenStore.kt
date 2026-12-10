package com.andykrd.booxturner.media

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpotifyCredentials(
    val clientId: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L
) {
    val isConfigured: Boolean
        get() = clientId.isNotBlank() && refreshToken.isNotBlank()

    fun isAccessTokenValid(
        nowMs: Long = System.currentTimeMillis(),
        bufferMs: Long = DEFAULT_EXPIRY_BUFFER_MS
    ): Boolean = accessToken.isNotBlank() && expiresAtMs > nowMs + bufferMs

    companion object {
        const val DEFAULT_EXPIRY_BUFFER_MS: Long = 60_000L
    }
}

class SpotifyTokenStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _credentials = MutableStateFlow(load())
    val credentials: StateFlow<SpotifyCredentials> = _credentials.asStateFlow()

    val isConfigured: Boolean
        get() = _credentials.value.isConfigured

    fun current(): SpotifyCredentials = _credentials.value

    @Synchronized
    fun save(
        clientId: String,
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long
    ) {
        val updated = SpotifyCredentials(
            clientId = clientId.trim(),
            accessToken = accessToken.trim(),
            refreshToken = refreshToken.trim(),
            expiresAtMs = expiresAtMs
        )
        _credentials.value = updated
        persist(updated)
    }

    @Synchronized
    fun updateAccessToken(
        accessToken: String,
        expiresAtMs: Long,
        refreshToken: String? = null
    ) {
        val current = _credentials.value
        val updated = current.copy(
            accessToken = accessToken.trim(),
            refreshToken = refreshToken?.trim()?.takeIf { it.isNotBlank() } ?: current.refreshToken,
            expiresAtMs = expiresAtMs
        )
        _credentials.value = updated
        persist(updated)
    }

    @Synchronized
    fun clear() {
        _credentials.value = SpotifyCredentials()
        prefs.edit().clear().apply()
    }

    private fun load(): SpotifyCredentials = SpotifyCredentials(
        clientId = prefs.getString(KEY_CLIENT_ID, "").orEmpty(),
        accessToken = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty(),
        refreshToken = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty(),
        expiresAtMs = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)
    )

    private fun persist(creds: SpotifyCredentials) {
        prefs.edit()
            .putString(KEY_CLIENT_ID, creds.clientId)
            .putString(KEY_ACCESS_TOKEN, creds.accessToken)
            .putString(KEY_REFRESH_TOKEN, creds.refreshToken)
            .putLong(KEY_EXPIRES_AT_MS, creds.expiresAtMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "boox_turner_spotify"
        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT_MS = "expires_at_ms"
    }
}
