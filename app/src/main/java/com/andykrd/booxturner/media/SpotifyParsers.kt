package com.andykrd.booxturner.media

import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.SpotifyDeviceInfo
import org.json.JSONObject

data class SpotifyTokenResult(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtMs: Long
)

object SpotifyParsers {
    private const val DEFAULT_TOKEN_EXPIRY_SECONDS = 3600L

    fun parsePlaybackStateJson(json: String): MediaPlaybackState {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) {
            return MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = true,
                isPlaying = false,
                statusHint = "No active player"
            )
        }

        return try {
            val root = JSONObject(trimmed)
            val isPlaying = root.optBoolean("is_playing", false)
            val playingType = root.optNonNullString("currently_playing_type")

            val deviceObj = root.optJSONObject("device")
            val deviceName = deviceObj?.optNonNullString("name").orEmpty()
            val volumePercent = deviceObj?.optNullableInt("volume_percent")?.coerceIn(0, 100) ?: -1

            val itemObj = root.optJSONObject("item")
            val title = itemObj?.optNonNullString("name").orEmpty()
            val artist = extractArtist(itemObj)

            val statusHint = when {
                itemObj != null && title.isNotEmpty() -> null
                playingType.equals("episode", ignoreCase = true) -> "Podcast episode"
                playingType.equals("ad", ignoreCase = true) -> "Advertisement"
                deviceName.isEmpty() && !isPlaying -> "No active player"
                else -> null
            }

            MediaPlaybackState(
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                volumePercent = volumePercent,
                activeDeviceName = deviceName,
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = true,
                statusHint = statusHint
            )
        } catch (_: Exception) {
            MediaPlaybackState(
                source = MediaSource.SPOTIFY_DIRECT,
                isAvailable = false,
                isPlaying = false,
                statusHint = "Invalid Spotify response"
            )
        }
    }

    fun parseDevicesJson(json: String): List<SpotifyDeviceInfo> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()

        return try {
            val root = JSONObject(trimmed)
            val devicesArray = root.optJSONArray("devices") ?: return emptyList()
            val result = ArrayList<SpotifyDeviceInfo>(devicesArray.length())

            for (i in 0 until devicesArray.length()) {
                val obj = devicesArray.optJSONObject(i) ?: continue
                val id = obj.optNonNullString("id")
                val name = obj.optNonNullString("name")
                if (id.isEmpty() || name.isEmpty()) continue

                val type = obj.optNonNullString("type").ifEmpty { "Unknown" }
                val isActive = obj.optBoolean("is_active", false)
                val volumePercent = obj.optNullableInt("volume_percent")?.coerceIn(0, 100)

                result.add(
                    SpotifyDeviceInfo(
                        id = id,
                        name = name,
                        type = type,
                        isActive = isActive,
                        volumePercent = volumePercent
                    )
                )
            }

            result.sortedWith(
                compareBy<SpotifyDeviceInfo>(
                    { if (it.isActive) 0 else 1 },
                    { deviceTypePriority(it.type) },
                    { it.name.lowercase() }
                )
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseTokenResponseJson(json: String, nowMs: Long): SpotifyTokenResult? {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return null

        return try {
            val root = JSONObject(trimmed)
            val accessToken = root.optNonNullString("access_token")
            if (accessToken.isEmpty()) return null

            val refreshToken = root.optNonNullString("refresh_token").ifEmpty { null }
            val expiresInSeconds = root.optNullableLong("expires_in")
                ?.takeIf { it > 0L }
                ?: DEFAULT_TOKEN_EXPIRY_SECONDS

            SpotifyTokenResult(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMs = nowMs + expiresInSeconds * 1000L
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractArtist(itemObj: JSONObject?): String {
        if (itemObj == null) return ""
        val artistsArray = itemObj.optJSONArray("artists")
        if (artistsArray != null && artistsArray.length() > 0) {
            val names = ArrayList<String>(artistsArray.length())
            for (i in 0 until artistsArray.length()) {
                val artistName = artistsArray.optJSONObject(i)?.optNonNullString("name").orEmpty()
                if (artistName.isNotEmpty()) {
                    names.add(artistName)
                }
            }
            if (names.isNotEmpty()) {
                return names.joinToString(", ")
            }
        }
        return itemObj.optJSONObject("show")?.optNonNullString("name").orEmpty()
    }

    private fun deviceTypePriority(type: String): Int {
        val normalized = type.lowercase()
        return when {
            normalized.contains("speaker") ||
                normalized.contains("cast") ||
                normalized == "avr" ||
                normalized == "audiodongle" -> 0
            normalized == "tv" ||
                normalized == "stb" ||
                normalized == "gameconsole" ||
                normalized == "automobile" -> 1
            else -> 2
        }
    }

    private fun JSONObject.optNonNullString(key: String): String =
        if (isNull(key)) "" else optString(key, "").trim()

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (isNull(key)) return null
        return when (val value = opt(key)) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (isNull(key)) return null
        return when (val value = opt(key)) {
            is Number -> value.toLong()
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    }
}
