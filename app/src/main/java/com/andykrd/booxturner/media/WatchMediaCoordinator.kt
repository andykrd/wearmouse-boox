package com.andykrd.booxturner.media

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Watch-side media coordinator backed by the S26 Ultra Phone Companion over Wear OS Data Layer.
 * Works with Spotify, Chromecast, YouTube Music, audiobooks, or any active phone media session
 * without requiring any Spotify Developer API keys or OAuth.
 */
class WatchMediaCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val phoneClient = PhoneCompanionClient(appContext)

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

    /**
     * Dispatches a local Wear OS media key event to the active watch player (e.g. Watch Spotify)
     * when the user selects Open Spotify mode instead of Phone Companion.
     */
    fun sendLocalWatchCommand(command: MediaCommand) {
        val scope = sessionScope ?: return
        scope.launch {
            when (command) {
                MediaCommand.PLAY_PAUSE -> dispatchLocalMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                MediaCommand.NEXT -> dispatchLocalMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                MediaCommand.PREVIOUS -> dispatchLocalMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                MediaCommand.VOLUME_UP -> audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    0
                )
                MediaCommand.VOLUME_DOWN -> audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    0
                )
                MediaCommand.REQUEST_STATE -> Unit
            }
        }
    }

    private suspend fun dispatchLocalMediaKey(keyCode: Int) {
        val downTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        delay(25L)
        val upTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(downTime, upTime, KeyEvent.ACTION_UP, keyCode, 0))
    }

    fun refresh() {
        val scope = sessionScope ?: return
        scope.launch {
            phoneClient.refreshState()
        }
    }
}
