package com.andykrd.booxturner.shared

import java.nio.charset.StandardCharsets

/**
 * Shared Wear OS Data Layer paths and wire protocol between :mobile (S26 Ultra) and :app (Watch 7).
 * Both APKs MUST share applicationId = "com.andykrd.booxturner" and the same signing certificate.
 */
object MediaProtocol {
    const val PATH_MEDIA_COMMAND = "/booxturner/media/command"
    const val PATH_MEDIA_STATE = "/booxturner/media/state"
    const val PATH_SPOTIFY_CONFIG = "/booxturner/spotify/config"

    const val KEY_TITLE = "title"
    const val KEY_ARTIST = "artist"
    const val KEY_IS_PLAYING = "is_playing"
    const val KEY_VOLUME_PERCENT = "volume_percent"
    const val KEY_PLAYER_PACKAGE = "player_package"
    const val KEY_UPDATED_AT = "updated_at"

    const val KEY_SPOTIFY_CLIENT_ID = "spotify_client_id"
    const val KEY_SPOTIFY_REFRESH_TOKEN = "spotify_refresh_token"
    const val KEY_SPOTIFY_ACCESS_TOKEN = "spotify_access_token"
    const val KEY_SPOTIFY_EXPIRES_AT = "spotify_expires_at"

    fun encodeCommand(command: MediaCommand): ByteArray =
        command.wireName.toByteArray(StandardCharsets.UTF_8)

    fun decodeCommand(bytes: ByteArray?): MediaCommand? {
        if (bytes == null || bytes.isEmpty()) return null
        val text = String(bytes, StandardCharsets.UTF_8).trim()
        return MediaCommand.entries.firstOrNull { it.wireName == text }
    }
}

enum class MediaCommand(val wireName: String) {
    PLAY_PAUSE("PLAY_PAUSE"),
    NEXT("NEXT"),
    PREVIOUS("PREVIOUS"),
    VOLUME_UP("VOLUME_UP"),
    VOLUME_DOWN("VOLUME_DOWN"),
    REQUEST_STATE("REQUEST_STATE")
}

enum class MediaSource(val label: String, val shortLabel: String) {
    PHONE("Phone (S26U)", "Phone"),
    WATCH_LOCAL("Watch Spotify", "Watch"),
    SPOTIFY_DIRECT("Spotify API", "API");

    fun next(): MediaSource = entries[(ordinal + 1) % entries.size]
}

data class MediaPlaybackState(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val volumePercent: Int = -1,
    val activeDeviceName: String = "",
    val source: MediaSource = MediaSource.PHONE,
    val isAvailable: Boolean = false,
    val statusHint: String? = null
)

data class SpotifyDeviceInfo(
    val id: String,
    val name: String,
    val type: String,
    val isActive: Boolean,
    val volumePercent: Int?
)
