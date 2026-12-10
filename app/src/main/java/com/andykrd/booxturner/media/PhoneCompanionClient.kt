package com.andykrd.booxturner.media

import android.content.Context
import android.util.Log
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaProtocol
import com.andykrd.booxturner.shared.MediaSource
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class PhoneCompanionClient(
    context: Context,
    private val onSpotifyConfigReceived: (
        clientId: String,
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long
    ) -> Unit = { _, _, _, _ -> }
) {
    private val appContext = context.applicationContext
    private val messageClient = Wearable.getMessageClient(appContext)
    private val dataClient = Wearable.getDataClient(appContext)
    private val nodeClient = Wearable.getNodeClient(appContext)

    private val _playbackState = MutableStateFlow(
        MediaPlaybackState(
            source = MediaSource.PHONE,
            isAvailable = false,
            statusHint = "Connecting to phone..."
        )
    )
    val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

    private val _isPhoneReachable = MutableStateFlow(false)
    val isPhoneReachable: StateFlow<Boolean> = _isPhoneReachable.asStateFlow()

    private val _albumArtBytes = MutableStateFlow<ByteArray?>(null)
    val albumArtBytes: StateFlow<ByteArray?> = _albumArtBytes.asStateFlow()

    private var scope: CoroutineScope? = null
    private var started = false

    private val dataListener = DataClient.OnDataChangedListener { dataEvents: DataEventBuffer ->
        for (event in dataEvents) {
            when (event.type) {
                DataEvent.TYPE_CHANGED -> handleDataItem(event.dataItem)
                DataEvent.TYPE_DELETED -> handleDataItemDeleted(event.dataItem)
            }
        }
    }

    @Synchronized
    fun start() {
        if (started) return
        started = true

        val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = sessionScope
        dataClient.addListener(dataListener)

        sessionScope.launch {
            readInitialDataItems()
            val reachable = refreshNodes()
            if (reachable) {
                sendCommand(MediaCommand.REQUEST_STATE)
            }
        }
    }

    @Synchronized
    fun stop() {
        if (!started) return
        started = false
        dataClient.removeListener(dataListener)
        scope?.cancel()
        scope = null
    }

    suspend fun refreshState() {
        readInitialDataItems()
        val reachable = refreshNodes()
        if (reachable) {
            sendCommand(MediaCommand.REQUEST_STATE)
        }
    }

    suspend fun sendCommand(command: MediaCommand): Boolean {
        val nodes = try {
            nodeClient.connectedNodes.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query connected Wear nodes", e)
            emptyList()
        }

        val reachable = nodes.isNotEmpty()
        _isPhoneReachable.value = reachable
        if (!reachable) {
            _playbackState.value = _playbackState.value.copy(
                source = MediaSource.PHONE,
                isAvailable = false,
                statusHint = "Phone not connected"
            )
            return false
        }

        val payload = MediaProtocol.encodeCommand(command)
        var delivered = false
        for (node in nodes) {
            try {
                messageClient.sendMessage(
                    node.id,
                    MediaProtocol.PATH_MEDIA_COMMAND,
                    payload
                ).await()
                delivered = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send ${command.wireName} to ${node.displayName}", e)
            }
        }
        return delivered
    }

    private suspend fun refreshNodes(): Boolean {
        val reachable = try {
            nodeClient.connectedNodes.await().isNotEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check connected Wear nodes", e)
            false
        }

        _isPhoneReachable.value = reachable
        if (!reachable && _playbackState.value.title.isBlank()) {
            _playbackState.value = _playbackState.value.copy(
                source = MediaSource.PHONE,
                isAvailable = false,
                statusHint = "Phone not connected"
            )
        }
        return reachable
    }

    private suspend fun readInitialDataItems() {
        val buffer = try {
            dataClient.dataItems.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read initial Wear DataItems", e)
            return
        }

        try {
            for (item in buffer) {
                handleDataItem(item)
            }
        } finally {
            buffer.release()
        }
    }

    private fun handleDataItem(item: DataItem) {
        val path = item.uri.path ?: return
        val dataMap = try {
            DataMapItem.fromDataItem(item).dataMap
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode DataMap for $path", e)
            return
        }

        when (path) {
            MediaProtocol.PATH_MEDIA_STATE -> {
                val title = (dataMap.getString(MediaProtocol.KEY_TITLE) ?: "").trim()
                val artist = (dataMap.getString(MediaProtocol.KEY_ARTIST) ?: "").trim()
                val isPlaying = dataMap.getBoolean(MediaProtocol.KEY_IS_PLAYING, false)
                val volumePercent = dataMap.getInt(MediaProtocol.KEY_VOLUME_PERCENT, -1)
                val playerPackage = (dataMap.getString(MediaProtocol.KEY_PLAYER_PACKAGE) ?: "").trim()
                val artBytes = dataMap.getByteArray(MediaProtocol.KEY_ALBUM_ART)
                _albumArtBytes.value = artBytes?.takeIf { it.isNotEmpty() }

                val statusHint = if (title.isEmpty() && !isPlaying) {
                    "Nothing playing on phone"
                } else {
                    null
                }

                _playbackState.value = MediaPlaybackState(
                    title = title,
                    artist = artist,
                    isPlaying = isPlaying,
                    volumePercent = volumePercent.takeIf { it in 0..100 } ?: -1,
                    activeDeviceName = formatPlayerLabel(playerPackage),
                    source = MediaSource.PHONE,
                    isAvailable = true,
                    statusHint = statusHint
                )
            }

            MediaProtocol.PATH_SPOTIFY_CONFIG -> {
                val clientId = (dataMap.getString(MediaProtocol.KEY_SPOTIFY_CLIENT_ID) ?: "").trim()
                val accessToken = (dataMap.getString(MediaProtocol.KEY_SPOTIFY_ACCESS_TOKEN) ?: "").trim()
                val refreshToken = (dataMap.getString(MediaProtocol.KEY_SPOTIFY_REFRESH_TOKEN) ?: "").trim()
                val expiresAtMs = dataMap.getLong(MediaProtocol.KEY_SPOTIFY_EXPIRES_AT, 0L)

                onSpotifyConfigReceived(clientId, accessToken, refreshToken, expiresAtMs)
            }
        }
    }

    private fun handleDataItemDeleted(item: DataItem) {
        val path = item.uri.path ?: return
        if (path == MediaProtocol.PATH_SPOTIFY_CONFIG) {
            onSpotifyConfigReceived("", "", "", 0L)
        }
    }

    private fun formatPlayerLabel(playerPackage: String): String {
        if (playerPackage.isEmpty()) return "Phone"
        val lower = playerPackage.lowercase()
        return when {
            lower.contains("spotify") -> "Spotify"
            lower.contains("youtube.music") -> "YT Music"
            lower.contains("youtube") -> "YouTube"
            lower.contains("soundcloud") -> "SoundCloud"
            lower.contains("audible") -> "Audible"
            lower.contains("yandex.music") -> "Yandex Music"
            lower.contains("apple.android.music") -> "Apple Music"
            lower.contains("podcast") -> "Podcasts"
            lower.contains("telegram") -> "Telegram"
            playerPackage.contains('.') -> "Phone"
            else -> playerPackage
        }
    }

    companion object {
        private const val TAG = "PhoneCompanionClient"
    }
}
