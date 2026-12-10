package com.andykrd.booxturner.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.andykrd.booxturner.shared.MediaProtocol
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale

data class SpotifyTokenResult(
    val clientId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long
)

/**
 * Performs Spotify OAuth 2.0 PKCE from the phone and pushes credentials to Galaxy Watch 7
 * over Wear OS Data Layer ([MediaProtocol.PATH_SPOTIFY_CONFIG]).
 */
object PhoneSpotifyAuthHelper {

    private const val TAG = "PhoneSpotifyAuth"

    const val REDIRECT_URI = "booxturner://spotify-callback"
    const val REDIRECT_SCHEME = "booxturner"
    const val REDIRECT_HOST = "spotify-callback"
    const val SCOPES = "user-read-playback-state user-modify-playback-state"
    const val AUTHORIZE_ENDPOINT = "https://accounts.spotify.com/authorize"
    const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"

    private const val PREFS_NAME = "booxturner_spotify_prefs"
    private const val PREF_CLIENT_ID = "client_id"
    private const val PREF_PENDING_VERIFIER = "pending_code_verifier"
    private const val PREF_PENDING_STATE = "pending_oauth_state"
    private const val PREF_LAST_SYNC_TEXT = "last_sync_text"

    private const val PKCE_CHARSET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    private val secureRandom = SecureRandom()

    fun generateCodeVerifier(length: Int = 64): String {
        val safeLength = length.coerceIn(43, 128)
        val sb = StringBuilder(safeLength)
        repeat(safeLength) {
            sb.append(PKCE_CHARSET[secureRandom.nextInt(PKCE_CHARSET.length)])
        }
        return sb.toString()
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun buildAuthorizeUrl(
        clientId: String,
        codeChallenge: String,
        state: String? = null,
        redirectUri: String = REDIRECT_URI,
        scopes: String = SCOPES
    ): String {
        val params = linkedMapOf(
            "client_id" to clientId.trim(),
            "response_type" to "code",
            "redirect_uri" to redirectUri,
            "code_challenge_method" to "S256",
            "code_challenge" to codeChallenge,
            "scope" to scopes
        )
        if (!state.isNullOrBlank()) {
            params["state"] = state
        }

        val query = params.entries.joinToString("&") { (k, v) ->
            "${urlEncode(k)}=${urlEncode(v)}"
        }
        return "$AUTHORIZE_ENDPOINT?$query"
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveClientId(context: Context, clientId: String) {
        prefs(context).edit().putString(PREF_CLIENT_ID, clientId.trim()).apply()
    }

    fun getSavedClientId(context: Context): String =
        prefs(context).getString(PREF_CLIENT_ID, "").orEmpty()

    fun getLastSyncSummary(context: Context): String? =
        prefs(context).getString(PREF_LAST_SYNC_TEXT, null)

    fun isSpotifyCallbackUri(uri: Uri?): Boolean =
        uri != null && uri.scheme == REDIRECT_SCHEME && uri.host == REDIRECT_HOST

    fun createAuthIntent(context: Context, clientId: String): Intent {
        val trimmedId = clientId.trim()
        require(trimmedId.isNotEmpty()) { "Spotify Client ID cannot be empty" }

        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        val state = generateState()

        prefs(context).edit()
            .putString(PREF_CLIENT_ID, trimmedId)
            .putString(PREF_PENDING_VERIFIER, verifier)
            .putString(PREF_PENDING_STATE, state)
            .apply()

        val authUrl = buildAuthorizeUrl(
            clientId = trimmedId,
            codeChallenge = challenge,
            state = state
        )
        return Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
    }

    suspend fun exchangeCode(
        clientId: String,
        code: String,
        codeVerifier: String,
        redirectUri: String = REDIRECT_URI
    ): SpotifyTokenResult = withContext(Dispatchers.IO) {
        val formBody = listOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to redirectUri,
            "client_id" to clientId.trim(),
            "code_verifier" to codeVerifier
        ).joinToString("&") { (k, v) ->
            "${urlEncode(k)}=${urlEncode(v)}"
        }

        val connection = (URL(TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept", "application/json")
        }

        try {
            connection.outputStream.use { out ->
                out.write(formBody.toByteArray(StandardCharsets.UTF_8))
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status !in 200..299) {
                throw IOException("Spotify token exchange failed (HTTP $status): $body")
            }

            val json = JSONObject(body)
            val accessToken = json.optString("access_token", "")
            val refreshToken = json.optString("refresh_token", "")
            val expiresIn = json.optLong("expires_in", 3600L)

            if (accessToken.isBlank()) {
                throw IOException("Spotify token response missing access_token")
            }

            val expiresAt = System.currentTimeMillis() + expiresIn * 1000L
            SpotifyTokenResult(
                clientId = clientId.trim(),
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun syncConfigToWatch(context: Context, tokenResult: SpotifyTokenResult) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val request = PutDataMapRequest.create(MediaProtocol.PATH_SPOTIFY_CONFIG).apply {
            dataMap.putString(MediaProtocol.KEY_SPOTIFY_CLIENT_ID, tokenResult.clientId)
            dataMap.putString(MediaProtocol.KEY_SPOTIFY_ACCESS_TOKEN, tokenResult.accessToken)
            dataMap.putString(MediaProtocol.KEY_SPOTIFY_REFRESH_TOKEN, tokenResult.refreshToken)
            dataMap.putLong(MediaProtocol.KEY_SPOTIFY_EXPIRES_AT, tokenResult.expiresAt)
            dataMap.putLong(MediaProtocol.KEY_UPDATED_AT, now)
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(appContext).putDataItem(request).await()

        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        prefs(appContext).edit()
            .putString(PREF_LAST_SYNC_TEXT, "Synced to Watch at $timeText")
            .apply()
    }

    suspend fun handleCallbackUri(context: Context, uri: Uri): Result<SpotifyTokenResult> {
        if (!isSpotifyCallbackUri(uri)) {
            return Result.failure(IllegalArgumentException("Not a Spotify callback URI"))
        }

        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            clearPendingAuth(context)
            return Result.failure(IOException("Spotify authorization denied: $error"))
        }

        val code = uri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            return Result.failure(IOException("Spotify callback missing authorization code"))
        }

        val sharedPrefs = prefs(context)
        val expectedState = sharedPrefs.getString(PREF_PENDING_STATE, null)
        val returnedState = uri.getQueryParameter("state")
        if (!expectedState.isNullOrBlank() && expectedState != returnedState) {
            clearPendingAuth(context)
            return Result.failure(SecurityException("OAuth state mismatch; please retry"))
        }

        val verifier = sharedPrefs.getString(PREF_PENDING_VERIFIER, null)
        val clientId = sharedPrefs.getString(PREF_CLIENT_ID, null)
        if (verifier.isNullOrBlank() || clientId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Missing pending PKCE session; retry authorization"))
        }

        return runCatching {
            val tokenResult = exchangeCode(
                clientId = clientId,
                code = code,
                codeVerifier = verifier
            )
            clearPendingAuth(context)
            syncConfigToWatch(context, tokenResult)
            Log.i(TAG, "Spotify PKCE credentials synced to Watch")
            tokenResult
        }
    }

    private fun clearPendingAuth(context: Context) {
        prefs(context).edit()
            .remove(PREF_PENDING_VERIFIER)
            .remove(PREF_PENDING_STATE)
            .apply()
    }
}
