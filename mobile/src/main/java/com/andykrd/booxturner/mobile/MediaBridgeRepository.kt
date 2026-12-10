package com.andykrd.booxturner.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.util.Log
import android.view.KeyEvent
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaProtocol
import com.andykrd.booxturner.shared.MediaSource
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

/**
 * Central state holder and Wear OS Data Layer bridge between the phone's active MediaSession
 * and the paired Galaxy Watch 7 app.
 */
object MediaBridgeRepository {

    private const val TAG = "MediaBridgeRepo"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _playbackState = MutableStateFlow(MediaPlaybackState())
    val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

    private val _activePackageName = MutableStateFlow("")
    val activePackageName: StateFlow<String> = _activePackageName.asStateFlow()

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    @Volatile
    private var cachedArtKey: String = ""

    @Volatile
    private var cachedArtBytes: ByteArray? = null

    @Volatile
    private var loadingArtKey: String = ""

    internal data class SessionCandidate(
        val packageName: String,
        val playbackState: Int,
        val hasMetadata: Boolean
    )

    /**
     * Pure scoring selector that chooses the best active MediaSession index.
     * Prefers actively playing/buffering sessions, then Spotify/Cast/music sessions,
     * then sessions with track metadata, preserving system recency order on ties.
     */
    internal fun selectPreferredIndex(candidates: List<SessionCandidate>): Int {
        if (candidates.isEmpty()) return -1

        var bestIndex = 0
        var bestScore = Int.MIN_VALUE

        candidates.forEachIndexed { index, candidate ->
            var score = when (candidate.playbackState) {
                PlaybackState.STATE_PLAYING -> 1000
                PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING -> 800
                PlaybackState.STATE_PAUSED -> 400
                PlaybackState.STATE_CONNECTING -> 300
                PlaybackState.STATE_STOPPED -> 100
                else -> 0
            }

            val pkg = candidate.packageName.lowercase()
            score += when {
                pkg.contains("spotify") -> 120
                pkg.contains("cast") ||
                    pkg.contains("chromecast") ||
                    pkg.contains("youtube.music") ||
                    pkg.contains("apple.android.music") ||
                    pkg.contains("tidal") ||
                    pkg.contains("soundcloud") ||
                    pkg.contains("audible") ||
                    pkg.contains("pocketcasts") ||
                    pkg.contains("podcast") ||
                    pkg.contains("music") -> 80
                else -> 0
            }

            if (candidate.hasMetadata) {
                score += 50
            }

            if (score > bestScore) {
                bestScore = score
                bestIndex = index
            }
        }

        return bestIndex
    }

    /**
     * Selects the preferred [MediaController] from active phone sessions.
     */
    fun selectPreferredController(controllers: List<MediaController>): MediaController? {
        if (controllers.isEmpty()) return null
        val candidates = controllers.map { controller ->
            val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
            val metadata = controller.metadata
            val hasMetadata = !metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
                !metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
            SessionCandidate(
                packageName = controller.packageName.orEmpty(),
                playbackState = state,
                hasMetadata = hasMetadata
            )
        }
        val bestIndex = selectPreferredIndex(candidates)
        return controllers.getOrNull(bestIndex)
    }

    fun setServiceConnected(connected: Boolean, context: Context? = null) {
        _isServiceConnected.value = connected
        if (!connected) {
            activeController = null
            _activePackageName.value = ""
            val unavailable = MediaPlaybackState(
                source = MediaSource.PHONE,
                isAvailable = false,
                statusHint = "Enable Notification Access on phone"
            )
            _playbackState.value = unavailable
            if (context != null) {
                pushStateToWatch(context, unavailable, "")
            }
        }
    }

    fun updateFromController(context: Context, controller: MediaController?) {
        activeController = controller

        val appContext = context.applicationContext
        val metadata = controller?.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }
            ?: ""

        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?.takeIf { it.isNotBlank() }
            ?: ""

        val pbState = controller?.playbackState?.state ?: PlaybackState.STATE_NONE
        val isPlaying = pbState == PlaybackState.STATE_PLAYING ||
            pbState == PlaybackState.STATE_BUFFERING

        val volumePercent = readCurrentVolumePercent(appContext, controller)
        val playerPackage = controller?.packageName.orEmpty()
        val deviceName = resolveActiveDeviceLabel(appContext, controller, playerPackage)

        val state = MediaPlaybackState(
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            volumePercent = volumePercent,
            activeDeviceName = deviceName,
            source = MediaSource.PHONE,
            isAvailable = controller != null || _isServiceConnected.value,
            statusHint = when {
                !_isServiceConnected.value -> "Enable Notification Access on phone"
                controller == null -> "No active media session"
                else -> null
            }
        )

        val artKey = "$title|$artist"
        val isNewTrack = artKey != cachedArtKey
        val inlineArt = encodeAlbumArtThumbnail(metadata)
            ?: if (title.isNotBlank() && playerPackage.isNotBlank()) {
                MediaBridgeListenerService.extractNotificationLargeIcon(appContext, playerPackage)
                    ?.let { compressAlbumArtBitmap(it, recycleSource = false) }
            } else {
                null
            }
        val artBytes: ByteArray? = when {
            title.isBlank() -> {
                cachedArtKey = ""
                cachedArtBytes = null
                loadingArtKey = ""
                null
            }
            inlineArt != null -> {
                cachedArtKey = artKey
                cachedArtBytes = inlineArt
                loadingArtKey = ""
                inlineArt
            }
            isNewTrack -> {
                // Track changed and art isn't ready yet: clear stale cover immediately
                // and try fetching from ALBUM_ART_URI / ART_URI (including spotify:image: URIs).
                cachedArtKey = artKey
                cachedArtBytes = null
                val artUri = resolveAlbumArtUrl(extractAlbumArtUri(metadata))
                if (!artUri.isNullOrBlank()) {
                    fetchAlbumArtFromUriAsync(appContext, artKey, artUri, state, playerPackage)
                }
                null
            }
            cachedArtBytes == null -> {
                val artUri = resolveAlbumArtUrl(extractAlbumArtUri(metadata))
                if (!artUri.isNullOrBlank() && loadingArtKey != artKey) {
                    fetchAlbumArtFromUriAsync(appContext, artKey, artUri, state, playerPackage)
                }
                null
            }
            else -> cachedArtBytes
        }

        _playbackState.value = state
        _activePackageName.value = playerPackage
        pushStateToWatch(appContext, state, playerPackage, artBytes)
    }

    fun needsAlbumArt(): Boolean = cachedArtKey.isNotBlank() && cachedArtBytes == null

    fun executeCommand(context: Context, command: MediaCommand) {
        val appContext = context.applicationContext
        val currentState = activeController?.playbackState?.state ?: PlaybackState.STATE_NONE
        if (activeController == null || currentState == PlaybackState.STATE_NONE) {
            MediaBridgeListenerService.refreshActiveSessionSync()
        }

        val controller = activeController
        val audioManager = appContext.getSystemService(AudioManager::class.java)
        val controllerHasActiveState = controller != null &&
            (controller.playbackState?.state ?: PlaybackState.STATE_NONE) != PlaybackState.STATE_NONE

        when (command) {
            MediaCommand.PLAY_PAUSE -> {
                if (controller != null && controllerHasActiveState) {
                    val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
                    if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                        controller.transportControls.pause()
                    } else {
                        controller.transportControls.play()
                    }
                } else {
                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    scheduleWakeRefresh(appContext)
                }
            }

            MediaCommand.NEXT -> {
                if (controller != null && controllerHasActiveState) {
                    controller.transportControls.skipToNext()
                } else {
                    // Do NOT fall back to AudioManager.dispatchMediaKeyEvent here: when Spotify
                    // drops its local MediaSession during Chromecast casting, a raw media key
                    // wakes Spotify locally and hijacks playback from the Cast speaker to the phone.
                    Log.d(TAG, "Skipping NEXT: no active MediaSession (avoiding Chromecast hijack)")
                    scheduleWakeRefresh(appContext)
                }
            }

            MediaCommand.PREVIOUS -> {
                if (controller != null && controllerHasActiveState) {
                    controller.transportControls.skipToPrevious()
                } else {
                    Log.d(TAG, "Skipping PREVIOUS: no active MediaSession (avoiding Chromecast hijack)")
                    scheduleWakeRefresh(appContext)
                }
            }

            MediaCommand.VOLUME_UP -> {
                adjustVolume(appContext, controller, audioManager, AudioManager.ADJUST_RAISE)
            }

            MediaCommand.VOLUME_DOWN -> {
                adjustVolume(appContext, controller, audioManager, AudioManager.ADJUST_LOWER)
            }

            MediaCommand.REQUEST_STATE -> {
                val refreshed = MediaBridgeListenerService.refreshActiveSessionSync() ?: activeController
                updateFromController(appContext, refreshed)
            }
        }
    }

    private fun scheduleWakeRefresh(appContext: Context) {
        scope.launch {
            delay(450L)
            val refreshed = MediaBridgeListenerService.refreshActiveSessionSync() ?: activeController
            if (refreshed != null) {
                updateFromController(appContext, refreshed)
            }
        }
    }

    private fun adjustVolume(
        context: Context,
        controller: MediaController?,
        audioManager: AudioManager?,
        direction: Int
    ) {
        val playbackInfo = controller?.playbackInfo
        val isRemote = playbackInfo != null &&
            playbackInfo.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE

        if (isRemote && controller != null) {
            runCatching {
                controller.adjustVolume(direction, AudioManager.FLAG_SHOW_UI)
            }.onFailure { err ->
                Log.w(TAG, "Remote controller.adjustVolume failed; falling back to STREAM_MUSIC", err)
                audioManager?.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    direction,
                    AudioManager.FLAG_SHOW_UI
                )
            }
        } else {
            val streamAdjusted = runCatching {
                if (audioManager != null) {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        direction,
                        AudioManager.FLAG_SHOW_UI
                    )
                    true
                } else {
                    false
                }
            }.getOrDefault(false)

            if (!streamAdjusted && controller != null) {
                runCatching {
                    controller.adjustVolume(direction, AudioManager.FLAG_SHOW_UI)
                }.onFailure { err ->
                    Log.w(TAG, "Fallback controller.adjustVolume failed", err)
                }
            }
        }

        // Immediately sync updated volume percentage to UI and Watch
        updateFromController(context, controller)
    }

    private fun dispatchMediaKey(audioManager: AudioManager?, keyCode: Int) {
        if (audioManager == null) return
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }.onFailure { err ->
            Log.w(TAG, "dispatchMediaKeyEvent failed for keyCode=$keyCode", err)
        }
    }

    private fun readCurrentVolumePercent(context: Context, controller: MediaController?): Int {
        val playbackInfo = controller?.playbackInfo
        if (playbackInfo != null &&
            playbackInfo.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE &&
            playbackInfo.maxVolume > 0
        ) {
            return (playbackInfo.currentVolume * 100f / playbackInfo.maxVolume)
                .roundToInt()
                .coerceIn(0, 100)
        }

        val audioManager = context.getSystemService(AudioManager::class.java) ?: return -1
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return -1
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current * 100f / max).roundToInt().coerceIn(0, 100)
    }

    private fun resolveActiveDeviceLabel(
        context: Context,
        controller: MediaController?,
        packageName: String
    ): String {
        val appLabel = if (packageName.isNotBlank()) {
            runCatching {
                val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
                context.packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(packageName)
        } else {
            ""
        }

        val isRemote = controller?.playbackInfo?.playbackType ==
            MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE

        return when {
            isRemote && appLabel.isNotBlank() -> "$appLabel (Cast)"
            isRemote -> "Cast / Remote"
            appLabel.isNotBlank() -> appLabel
            else -> MediaSource.PHONE.label
        }
    }

    private fun extractAlbumArtUri(metadata: MediaMetadata?): String? {
        if (metadata == null) return null
        return metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?.takeIf { it.isNotBlank() }
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?.takeIf { it.isNotBlank() }
    }

    /**
     * Normalizes media artwork URIs, converting Spotify's proprietary `spotify:image:<id>` scheme
     * into the public CDN HTTPS URL `https://i.scdn.co/image/<id>`.
     */
    internal fun resolveAlbumArtUrl(rawUri: String?): String? {
        val trimmed = rawUri?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("spotify:image:", ignoreCase = true)) {
            val imageId = trimmed.substringAfter("spotify:image:").trim()
            return if (imageId.isNotEmpty()) "https://i.scdn.co/image/$imageId" else null
        }
        return trimmed
    }

    internal fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 320
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 320
        return runCatching {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun encodeAlbumArtThumbnail(metadata: MediaMetadata?): ByteArray? {
        if (metadata == null) return null
        // Intentionally skip METADATA_KEY_DISPLAY_ICON (often a monochrome app/placeholder icon).
        val rawBitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: return null
        return compressAlbumArtBitmap(rawBitmap, recycleSource = false)
    }

    private fun compressAlbumArtBitmap(rawBitmap: Bitmap, recycleSource: Boolean): ByteArray? {
        return runCatching {
            val size = 320
            val scaled = if (rawBitmap.width > size || rawBitmap.height > size) {
                Bitmap.createScaledBitmap(rawBitmap, size, size, true)
            } else {
                rawBitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (scaled !== rawBitmap) scaled.recycle()
            if (recycleSource) rawBitmap.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private fun fetchAlbumArtFromUriAsync(
        appContext: Context,
        artKey: String,
        uriString: String,
        state: MediaPlaybackState,
        playerPackage: String
    ) {
        loadingArtKey = artKey
        scope.launch {
            val bytes = runCatching {
                val bitmap: Bitmap? = when {
                    uriString.startsWith("http://") || uriString.startsWith("https://") -> {
                        val conn = (URL(uriString).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 5_000
                            readTimeout = 5_000
                            instanceFollowRedirects = true
                        }
                        try {
                            if (conn.responseCode in 200..299) {
                                conn.inputStream.use { BitmapFactory.decodeStream(it) }
                            } else {
                                null
                            }
                        } finally {
                            conn.disconnect()
                        }
                    }

                    else -> {
                        appContext.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    }
                }
                bitmap?.let { compressAlbumArtBitmap(it, recycleSource = true) }
            }.onFailure { err ->
                Log.w(TAG, "Failed to load album art from URI=$uriString", err)
            }.getOrNull()

            if (loadingArtKey == artKey) {
                loadingArtKey = ""
            }
            if (bytes != null && cachedArtKey == artKey) {
                cachedArtBytes = bytes
                pushStateToWatch(appContext, _playbackState.value.ifEmptyFallback(state), playerPackage, bytes)
            }
        }
    }

    private fun MediaPlaybackState.ifEmptyFallback(fallback: MediaPlaybackState): MediaPlaybackState =
        if (title.isNotBlank()) this else fallback

    fun pushStateToWatch(
        context: Context,
        state: MediaPlaybackState,
        playerPackage: String,
        albumArtBytes: ByteArray? = cachedArtBytes
    ) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val request = PutDataMapRequest.create(MediaProtocol.PATH_MEDIA_STATE).apply {
                    dataMap.putString(MediaProtocol.KEY_TITLE, state.title)
                    dataMap.putString(MediaProtocol.KEY_ARTIST, state.artist)
                    dataMap.putBoolean(MediaProtocol.KEY_IS_PLAYING, state.isPlaying)
                    dataMap.putInt(MediaProtocol.KEY_VOLUME_PERCENT, state.volumePercent)
                    dataMap.putString(MediaProtocol.KEY_PLAYER_PACKAGE, playerPackage)
                    if (albumArtBytes != null && albumArtBytes.isNotEmpty()) {
                        dataMap.putByteArray(MediaProtocol.KEY_ALBUM_ART, albumArtBytes)
                    } else {
                        dataMap.remove(MediaProtocol.KEY_ALBUM_ART)
                    }
                    dataMap.putLong(MediaProtocol.KEY_UPDATED_AT, System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()

                Wearable.getDataClient(appContext).putDataItem(request).await()
            }.onFailure { err ->
                Log.w(TAG, "Failed to push media state to watch", err)
            }
        }
    }
}
