package com.andykrd.booxturner.media

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.SpotifyDeviceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class WatchMediaCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val tokenStore = SpotifyTokenStore(appContext)
    private val spotifyClient = SpotifyConnectClient(tokenStore)
    private val phoneClient = PhoneCompanionClient(
        context = appContext,
        onSpotifyConfigReceived = ::handleSpotifyConfig
    )

    private val _activeSource = MutableStateFlow(MediaSource.PHONE)
    val activeSource: StateFlow<MediaSource> = _activeSource.asStateFlow()

    private val _spotifyPlaybackState = MutableStateFlow(initialSpotifyState())

    private val _playbackState = MutableStateFlow(phoneClient.playbackState.value)
    val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

    private val _spotifyDevices = MutableStateFlow<List<SpotifyDeviceInfo>>(emptyList())
    val spotifyDevices: StateFlow<List<SpotifyDeviceInfo>> = _spotifyDevices.asStateFlow()

    private val _isSpotifyConfigured = MutableStateFlow(tokenStore.isConfigured)
    val isSpotifyConfigured: StateFlow<Boolean> = _isSpotifyConfigured.asStateFlow()

    val isPhoneReachable: StateFlow<Boolean> = phoneClient.isPhoneReachable

    private val spotifyCommandMutex = Mutex()

    @Volatile
    private var sessionScope: CoroutineScope? = null

    @Volatile
    private var started = false

    @Synchronized
    fun start(initialSource: MediaSource = MediaSource.PHONE) {
        if (started) {
            if (_activeSource.value != initialSource) {
                setSource(initialSource)
            }
            return
        }
        started = true

        _activeSource.value = initialSource
        _isSpotifyConfigured.value = tokenStore.isConfigured
        if (!tokenStore.isConfigured) {
            _spotifyPlaybackState.value = unconfiguredSpotifyState()
        }
        publishActivePlaybackState()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        sessionScope = scope

        phoneClient.start()

        scope.launch {
            phoneClient.playbackState.collect { phoneState ->
                if (_activeSource.value == MediaSource.PHONE) {
                    _playbackState.value = phoneState
                }
            }
        }

        scope.launch {
            tokenStore.credentials.collect { creds ->
                _isSpotifyConfigured.value = creds.isConfigured
                if (!creds.isConfigured) {
                    _spotifyDevices.value = emptyList()
                    _spotifyPlaybackState.value = unconfiguredSpotifyState()
                    if (_activeSource.value == MediaSource.SPOTIFY_DIRECT) {
                        _playbackState.value = _spotifyPlaybackState.value
                    }
                }
            }
        }

        scope.launch {
            while (isActive) {
                delay(SPOTIFY_POLL_INTERVAL_MS)
                if (_activeSource.value == MediaSource.SPOTIFY_DIRECT && tokenStore.isConfigured) {
                    fetchAndPublishSpotifyState()
                }
            }
        }

        refresh()
        if (initialSource == MediaSource.SPOTIFY_DIRECT) {
            refreshSpotifyDevices()
        }
    }

    @Synchronized
    fun stop() {
        if (!started) return
        started = false
        phoneClient.stop()
        sessionScope?.cancel()
        sessionScope = null
    }

    fun setSource(source: MediaSource) {
        _activeSource.value = source
        publishActivePlaybackState()
        refresh()
        if (source == MediaSource.SPOTIFY_DIRECT) {
            refreshSpotifyDevices()
        }
    }

    fun sendCommand(command: MediaCommand) {
        val scope = sessionScope ?: return
        val source = _activeSource.value

        scope.launch {
            when (source) {
                MediaSource.PHONE -> {
                    phoneClient.sendCommand(command)
                }
                MediaSource.WATCH_LOCAL -> {
                    executeLocalWatchCommand(command)
                    val localState = readLocalWatchState()
                    if (_activeSource.value == MediaSource.WATCH_LOCAL) {
                        _playbackState.value = localState
                    }
                }
                MediaSource.SPOTIFY_DIRECT -> {
                    spotifyCommandMutex.withLock {
                        val current = _spotifyPlaybackState.value
                        val updated = spotifyClient.sendCommand(command, current)
                        _spotifyPlaybackState.value = updated
                        if (_activeSource.value == MediaSource.SPOTIFY_DIRECT) {
                            _playbackState.value = updated
                        }
                    }
                }
            }
        }
    }

    fun refresh() {
        val scope = sessionScope ?: return
        val source = _activeSource.value

        scope.launch {
            when (source) {
                MediaSource.PHONE -> phoneClient.refreshState()
                MediaSource.WATCH_LOCAL -> {
                    val localState = readLocalWatchState()
                    if (_activeSource.value == MediaSource.WATCH_LOCAL) {
                        _playbackState.value = localState
                    }
                }
                MediaSource.SPOTIFY_DIRECT -> fetchAndPublishSpotifyState()
            }
        }
    }

    fun refreshSpotifyDevices() {
        val scope = sessionScope ?: return
        if (!tokenStore.isConfigured) {
            _spotifyDevices.value = emptyList()
            return
        }

        scope.launch {
            val devices = spotifyClient.fetchDevices()
            _spotifyDevices.value = devices
        }
    }

    fun transferToSpotifyDevice(deviceId: String) {
        val scope = sessionScope ?: return
        if (deviceId.isBlank() || !tokenStore.isConfigured) return

        scope.launch {
            spotifyCommandMutex.withLock {
                val ok = spotifyClient.transferPlayback(deviceId = deviceId, play = true)
                if (ok) {
                    delay(POST_TRANSFER_REFRESH_DELAY_MS)
                    fetchAndPublishSpotifyState()
                    _spotifyDevices.value = spotifyClient.fetchDevices()
                } else {
                    val failed = _spotifyPlaybackState.value.copy(
                        source = MediaSource.SPOTIFY_DIRECT,
                        statusHint = "Transfer failed"
                    )
                    _spotifyPlaybackState.value = failed
                    if (_activeSource.value == MediaSource.SPOTIFY_DIRECT) {
                        _playbackState.value = failed
                    }
                }
            }
        }
    }

    private suspend fun fetchAndPublishSpotifyState() {
        val state = spotifyClient.fetchPlaybackState()
        _spotifyPlaybackState.value = state
        if (_activeSource.value == MediaSource.SPOTIFY_DIRECT) {
            _playbackState.value = state
        }
    }

    private fun handleSpotifyConfig(
        clientId: String,
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long
    ) {
        if (clientId.isNotBlank() && refreshToken.isNotBlank()) {
            tokenStore.save(
                clientId = clientId,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMs = expiresAtMs
            )
            _isSpotifyConfigured.value = true
            if (!_spotifyPlaybackState.value.isAvailable) {
                _spotifyPlaybackState.value = MediaPlaybackState(
                    source = MediaSource.SPOTIFY_DIRECT,
                    isAvailable = false,
                    statusHint = "Loading Spotify..."
                )
            }
            if (started && _activeSource.value == MediaSource.SPOTIFY_DIRECT) {
                publishActivePlaybackState()
                refresh()
                refreshSpotifyDevices()
            }
        } else if (clientId.isBlank() && refreshToken.isBlank()) {
            tokenStore.clear()
            _isSpotifyConfigured.value = false
            _spotifyDevices.value = emptyList()
            _spotifyPlaybackState.value = unconfiguredSpotifyState()
            if (_activeSource.value == MediaSource.SPOTIFY_DIRECT) {
                _playbackState.value = _spotifyPlaybackState.value
            }
        }
    }

    private fun publishActivePlaybackState() {
        _playbackState.value = when (_activeSource.value) {
            MediaSource.PHONE -> phoneClient.playbackState.value
            MediaSource.WATCH_LOCAL -> readLocalWatchState()
            MediaSource.SPOTIFY_DIRECT -> _spotifyPlaybackState.value
        }
    }

    private fun executeLocalWatchCommand(command: MediaCommand) {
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

    private fun dispatchLocalMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun readLocalWatchState(): MediaPlaybackState {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = if (maxVol > 0) (curVol * 100 / maxVol).coerceIn(0, 100) else -1
        return MediaPlaybackState(
            title = "Watch Media",
            artist = "Spotify / Watch",
            isPlaying = audioManager.isMusicActive,
            volumePercent = pct,
            source = MediaSource.WATCH_LOCAL,
            isAvailable = true
        )
    }

    private fun initialSpotifyState(): MediaPlaybackState = if (tokenStore.isConfigured) {
        MediaPlaybackState(
            source = MediaSource.SPOTIFY_DIRECT,
            isAvailable = false,
            statusHint = "Loading Spotify..."
        )
    } else {
        unconfiguredSpotifyState()
    }

    private fun unconfiguredSpotifyState(): MediaPlaybackState = MediaPlaybackState(
        source = MediaSource.SPOTIFY_DIRECT,
        isAvailable = false,
        statusHint = "Set up Spotify on phone"
    )

    companion object {
        private const val SPOTIFY_POLL_INTERVAL_MS = 10_000L
        private const val POST_TRANSFER_REFRESH_DELAY_MS = 300L
    }
}
