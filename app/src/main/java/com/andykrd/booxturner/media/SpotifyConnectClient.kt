package com.andykrd.booxturner.media

import android.util.Log
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.SpotifyDeviceInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class SpotifyConnectClient(
    private val tokenStore: SpotifyTokenStore
) {
    private val refreshMutex = Mutex()

    suspend fun refreshTokenIfNeeded(force: Boolean = false): String? = refreshMutex.withLock {
        val creds = tokenStore.current()
        if (!creds.isConfigured) return null

        val nowMs = System.currentTimeMillis()
        if (!force && creds.isAccessTokenValid(nowMs = nowMs, bufferMs = TOKEN_REFRESH_BUFFER_MS)) {
            return creds.accessToken
        }

        val formBody = buildString {
            append("grant_type=refresh_token")
            append("&refresh_token=").append(urlEncode(creds.refreshToken))
            append("&client_id=").append(urlEncode(creds.clientId))
        }

        val response = executeHttp(
            method = "POST",
            url = TOKEN_URL,
            accessToken = null,
            body = formBody,
            contentType = "application/x-www-form-urlencoded"
        )

        if (response.code in 200..299) {
            val parsed = SpotifyParsers.parseTokenResponseJson(
                json = response.body,
                nowMs = System.currentTimeMillis()
            )
            if (parsed != null) {
                tokenStore.updateAccessToken(
                    accessToken = parsed.accessToken,
                    expiresAtMs = parsed.expiresAtMs,
                    refreshToken = parsed.refreshToken
                )
                return parsed.accessToken
            }
            Log.w(TAG, "Spotify token refresh returned unparseable payload")
            return null
        }

        Log.w(TAG, "Spotify token refresh failed: HTTP ${response.code}")
        return null
    }

    suspend fun fetchPlaybackState(): MediaPlaybackState {
        if (!tokenStore.isConfigured) {
            return unconfiguredState()
        }

        val response = executeAuthenticated(
            method = "GET",
            url = "$API_BASE/me/player?additional_types=track,episode"
        ) ?: return authErrorState()

        return when {
            response.code == HTTP_NETWORK_ERROR -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = false,
                statusHint = "Network error"
            )
            response.code == HttpURLConnection.HTTP_NO_CONTENT -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = true,
                isPlaying = false,
                statusHint = "No active player"
            )
            response.code in 200..299 -> SpotifyParsers.parsePlaybackStateJson(response.body)
            response.code == HttpURLConnection.HTTP_UNAUTHORIZED -> authErrorState()
            response.code == HttpURLConnection.HTTP_FORBIDDEN -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = false,
                statusHint = "Spotify Premium required"
            )
            response.code == HTTP_TOO_MANY_REQUESTS -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = false,
                statusHint = "Rate limited"
            )
            else -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = false,
                statusHint = "Spotify error (${response.code})"
            )
        }
    }

    suspend fun fetchDevices(): List<SpotifyDeviceInfo> {
        if (!tokenStore.isConfigured) return emptyList()

        val response = executeAuthenticated(
            method = "GET",
            url = "$API_BASE/me/player/devices"
        ) ?: return emptyList()

        return if (response.code in 200..299) {
            SpotifyParsers.parseDevicesJson(response.body)
        } else {
            Log.w(TAG, "Failed to fetch Spotify devices: HTTP ${response.code}")
            emptyList()
        }
    }

    suspend fun transferPlayback(deviceId: String, play: Boolean = true): Boolean {
        if (deviceId.isBlank() || !tokenStore.isConfigured) return false

        val payload = JSONObject()
            .put("device_ids", JSONArray().put(deviceId))
            .put("play", play)
            .toString()

        val response = executeAuthenticated(
            method = "PUT",
            url = "$API_BASE/me/player",
            jsonBody = payload
        ) ?: return false

        return response.code in 200..299
    }

    suspend fun sendCommand(
        command: MediaCommand,
        currentState: MediaPlaybackState
    ): MediaPlaybackState {
        if (command == MediaCommand.REQUEST_STATE) {
            return fetchPlaybackState()
        }
        if (!tokenStore.isConfigured) {
            return unconfiguredState()
        }

        val currentVolume = if (currentState.volumePercent in 0..100) {
            currentState.volumePercent
        } else {
            DEFAULT_VOLUME_PERCENT
        }

        var targetVolume: Int? = null
        val (method, url) = when (command) {
            MediaCommand.PLAY_PAUSE -> {
                if (currentState.isPlaying) {
                    "PUT" to "$API_BASE/me/player/pause"
                } else {
                    "PUT" to "$API_BASE/me/player/play"
                }
            }
            MediaCommand.NEXT -> "POST" to "$API_BASE/me/player/next"
            MediaCommand.PREVIOUS -> "POST" to "$API_BASE/me/player/previous"
            MediaCommand.VOLUME_UP -> {
                val vol = (currentVolume + VOLUME_STEP).coerceIn(0, 100)
                targetVolume = vol
                "PUT" to "$API_BASE/me/player/volume?volume_percent=$vol"
            }
            MediaCommand.VOLUME_DOWN -> {
                val vol = (currentVolume - VOLUME_STEP).coerceIn(0, 100)
                targetVolume = vol
                "PUT" to "$API_BASE/me/player/volume?volume_percent=$vol"
            }
            MediaCommand.REQUEST_STATE -> return fetchPlaybackState()
        }

        val response = executeAuthenticated(method = method, url = url)
            ?: return authErrorState()

        return when {
            response.code in 200..299 -> {
                val optimistic = buildOptimisticState(command, currentState, targetVolume)
                delay(POST_COMMAND_REFRESH_DELAY_MS)
                val refreshed = fetchPlaybackState()
                if (refreshed.isAvailable) {
                    refreshed
                } else {
                    optimistic
                }
            }
            response.code == HTTP_NETWORK_ERROR -> currentState.copy(
                source = MediaSource.SPOTIFY_DIRECT,
                statusHint = "Network error"
            )
            response.code == HttpURLConnection.HTTP_UNAUTHORIZED -> authErrorState()
            response.code == HttpURLConnection.HTTP_NOT_FOUND -> MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = true,
                isPlaying = false,
                statusHint = "No active player"
            )
            response.code == HttpURLConnection.HTTP_FORBIDDEN -> currentState.copy(
                source = MediaSource.SPOTIFY_DIRECT,
                statusHint = "Action not allowed"
            )
            else -> currentState.copy(
                source = MediaSource.SPOTIFY_DIRECT,
                statusHint = "Spotify error (${response.code})"
            )
        }
    }

    private fun buildOptimisticState(
        command: MediaCommand,
        currentState: MediaPlaybackState,
        targetVolume: Int?
    ): MediaPlaybackState = when (command) {
        MediaCommand.PLAY_PAUSE -> currentState.copy(
            isPlaying = !currentState.isPlaying,
            source = MediaSource.SPOTIFY_DIRECT,
            isAvailable = true,
            statusHint = null
        )
        MediaCommand.VOLUME_UP, MediaCommand.VOLUME_DOWN -> currentState.copy(
            volumePercent = targetVolume ?: currentState.volumePercent,
            source = MediaSource.SPOTIFY_DIRECT,
            isAvailable = true,
            statusHint = null
        )
        MediaCommand.NEXT, MediaCommand.PREVIOUS, MediaCommand.REQUEST_STATE -> currentState.copy(
            source = MediaSource.SPOTIFY_DIRECT,
            isAvailable = true,
            statusHint = null
        )
    }

    private suspend fun executeAuthenticated(
        method: String,
        url: String,
        jsonBody: String? = null
    ): HttpResponse? {
        val token = refreshTokenIfNeeded(force = false) ?: return null
        val first = executeHttp(
            method = method,
            url = url,
            accessToken = token,
            body = jsonBody,
            contentType = if (jsonBody != null) "application/json" else null
        )
        if (first.code == HttpURLConnection.HTTP_UNAUTHORIZED) {
            val refreshed = refreshTokenIfNeeded(force = true) ?: return first
            return executeHttp(
                method = method,
                url = url,
                accessToken = refreshed,
                body = jsonBody,
                contentType = if (jsonBody != null) "application/json" else null
            )
        }
        return first
    }

    private suspend fun executeHttp(
        method: String,
        url: String,
        accessToken: String?,
        body: String? = null,
        contentType: String? = null
    ): HttpResponse = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/json")
                if (accessToken != null) {
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                if (contentType != null) {
                    setRequestProperty("Content-Type", contentType)
                }

                if (method == "POST" || method == "PUT") {
                    doOutput = true
                    if (body != null) {
                        val bytes = body.toByteArray(StandardCharsets.UTF_8)
                        setFixedLengthStreamingMode(bytes.size)
                        outputStream.use { it.write(bytes) }
                    } else {
                        setFixedLengthStreamingMode(0)
                        outputStream.use { }
                    }
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseBody = readStream(stream)
            HttpResponse(code = code, body = responseBody)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Spotify HTTP $method $url failed: ${e.message}")
            HttpResponse(code = HTTP_NETWORK_ERROR, body = e.message.orEmpty())
        } finally {
            connection?.disconnect()
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
            reader.readText()
        }
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun unconfiguredState(): MediaPlaybackState = MediaPlaybackState(
        source = MediaSource.SPOTIFY_DIRECT,
        isAvailable = false,
        statusHint = "Set up Spotify on phone"
    )

    private fun authErrorState(): MediaPlaybackState = MediaPlaybackState(
        source = MediaSource.SPOTIFY_DIRECT,
        isAvailable = false,
        statusHint = "Reconnect Spotify on phone"
    )

    private data class HttpResponse(
        val code: Int,
        val body: String
    )

    companion object {
        private const val TAG = "SpotifyConnectClient"
        private const val API_BASE = "https://api.spotify.com/v1"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        private const val TOKEN_REFRESH_BUFFER_MS = 60_000L
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000
        private const val POST_COMMAND_REFRESH_DELAY_MS = 250L
        private const val VOLUME_STEP = 10
        private const val DEFAULT_VOLUME_PERCENT = 50
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_NETWORK_ERROR = -1
    }
}
