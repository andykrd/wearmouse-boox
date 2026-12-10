package com.andykrd.booxturner.media

import android.content.Context
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Watch-side media coordinator backed by the S26 Ultra Phone Companion over Wear OS Data Layer.
 * Works with Spotify, Chromecast, YouTube Music, audiobooks, or any active phone media session
 * without requiring any Spotify Developer API keys or OAuth.
 */
class WatchMediaCoordinator(context: Context) {
    private val phoneClient = PhoneCompanionClient(context.applicationContext)

    val playbackState: StateFlow<MediaPlaybackState> = phoneClient.playbackState
    val isPhoneReachable: StateFlow<Boolean> = phoneClient.isPhoneReachable
    val albumArtBytes: StateFlow<ByteArray?> = phoneClient.albumArtBytes

    @Volatile
    private var sessionScope: CoroutineScope? = null

    @Volatile
    private var started = false

    @Synchronized
    fun start() {
        if (started) return
        started = true
        sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        phoneClient.start()
    }

    @Synchronized
    fun stop() {
        if (!started) return
        started = false
        phoneClient.stop()
        sessionScope?.cancel()
        sessionScope = null
    }

    fun sendCommand(command: MediaCommand) {
        val scope = sessionScope ?: return
        scope.launch {
            phoneClient.sendCommand(command)
        }
    }

    fun refresh() {
        val scope = sessionScope ?: return
        scope.launch {
            phoneClient.refreshState()
        }
    }
}
