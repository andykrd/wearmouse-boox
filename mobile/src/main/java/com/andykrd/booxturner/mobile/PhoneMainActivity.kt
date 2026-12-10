package com.andykrd.booxturner.mobile

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val BgDark = Color(0xFF0B0F17)
private val CardBg = Color(0xFF131A26)
private val CardBorder = Color(0xFF232F42)
private val AccentBlue = Color(0xFF38BDF8)
private val AccentOnBlue = Color(0xFF062030)
private val StatusGreen = Color(0xFF22C55E)
private val StatusAmber = Color(0xFFF59E0B)
private val StatusError = Color(0xFFF43F5E)
private val TextPrimary = Color(0xFFF1F5F9)
private val TextSecondary = Color(0xFF94A3B8)
private val SurfaceSubtle = Color(0xFF1B2435)

private val CompanionColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = AccentOnBlue,
    secondary = Color(0xFF7DD3FC),
    background = BgDark,
    onBackground = TextPrimary,
    surface = CardBg,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder
)

sealed interface SpotifySyncUiState {
    data class Idle(val lastSummary: String?) : SpotifySyncUiState
    data object Authorizing : SpotifySyncUiState
    data class Synced(val message: String) : SpotifySyncUiState
    data class Error(val message: String) : SpotifySyncUiState
}

class PhoneMainActivity : ComponentActivity() {

    private val connectedWatchNames = MutableStateFlow<List<String>>(emptyList())
    private val checkingWatchNodes = MutableStateFlow(false)
    private val notificationAccessGranted = MutableStateFlow(false)
    private val batteryUnrestricted = MutableStateFlow(false)
    private val spotifySyncState = MutableStateFlow<SpotifySyncUiState>(SpotifySyncUiState.Idle(null))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        spotifySyncState.value = SpotifySyncUiState.Idle(
            PhoneSpotifyAuthHelper.getLastSyncSummary(this)
        )
        handleIncomingIntent(intent)

        val initialClientId = PhoneSpotifyAuthHelper.getSavedClientId(this)

        setContent {
            MaterialTheme(colorScheme = CompanionColorScheme) {
                val playbackState by MediaBridgeRepository.playbackState.collectAsStateWithLifecycle()
                val serviceConnected by MediaBridgeRepository.isServiceConnected.collectAsStateWithLifecycle()
                val watchNames by connectedWatchNames.collectAsStateWithLifecycle()
                val isCheckingNodes by checkingWatchNodes.collectAsStateWithLifecycle()
                val hasNotifAccess by notificationAccessGranted.collectAsStateWithLifecycle()
                val isBatteryUnrestricted by batteryUnrestricted.collectAsStateWithLifecycle()
                val syncState by spotifySyncState.collectAsStateWithLifecycle()

                CompanionScreen(
                    watchNames = watchNames,
                    isCheckingWatch = isCheckingNodes,
                    hasNotificationAccess = hasNotifAccess,
                    isListenerConnected = serviceConnected,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    playbackState = playbackState,
                    initialSpotifyClientId = initialClientId,
                    spotifySyncState = syncState,
                    onRefreshStatus = { refreshEnvironmentStatus() },
                    onOpenNotificationSettings = { openNotificationAccessSettings() },
                    onOpenBatterySettings = { openBatteryOptimizationSettings() },
                    onMediaCommand = { command ->
                        MediaBridgeRepository.executeCommand(applicationContext, command)
                    },
                    onSaveClientId = { id ->
                        PhoneSpotifyAuthHelper.saveClientId(applicationContext, id)
                    },
                    onAuthorizeSpotify = { clientId ->
                        startSpotifyAuthorization(clientId)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshEnvironmentStatus()
    }

    private fun refreshEnvironmentStatus() {
        val enabled = MediaBridgeListenerService.isNotificationAccessEnabled(this)
        notificationAccessGranted.value = enabled
        val pm = getSystemService(PowerManager::class.java)
        batteryUnrestricted.value = pm?.isIgnoringBatteryOptimizations(packageName) == true
        if (enabled) {
            MediaBridgeListenerService.refreshActiveSessionNow()
        }

        lifecycleScope.launch {
            checkingWatchNodes.value = true
            val nodes = runCatching {
                Wearable.getNodeClient(applicationContext).connectedNodes.await()
                    .map { it.displayName.ifBlank { it.id } }
            }.getOrDefault(emptyList())
            connectedWatchNames.value = nodes
            checkingWatchNodes.value = false
        }
    }

    private fun openNotificationAccessSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun openBatteryOptimizationSettings() {
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        val launched = runCatching {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching { startActivity(appDetails) }
        }
    }

    private fun startSpotifyAuthorization(clientId: String) {
        val trimmed = clientId.trim()
        if (trimmed.isEmpty()) {
            spotifySyncState.value = SpotifySyncUiState.Error("Enter your Spotify Client ID first.")
            return
        }

        runCatching {
            val authIntent = PhoneSpotifyAuthHelper.createAuthIntent(this, trimmed)
            spotifySyncState.value = SpotifySyncUiState.Authorizing
            startActivity(authIntent)
        }.onFailure { err ->
            spotifySyncState.value = SpotifySyncUiState.Error(
                err.message ?: "Unable to launch browser for Spotify login."
            )
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (!PhoneSpotifyAuthHelper.isSpotifyCallbackUri(uri)) return

        spotifySyncState.value = SpotifySyncUiState.Authorizing
        lifecycleScope.launch {
            val result = PhoneSpotifyAuthHelper.handleCallbackUri(applicationContext, uri)
            spotifySyncState.value = result.fold(
                onSuccess = {
                    val summary = PhoneSpotifyAuthHelper.getLastSyncSummary(applicationContext)
                        ?: "Synced to Watch"
                    SpotifySyncUiState.Synced(summary)
                },
                onFailure = { err ->
                    SpotifySyncUiState.Error(err.message ?: "Spotify token sync failed.")
                }
            )
        }
    }
}

@Composable
private fun CompanionScreen(
    watchNames: List<String>,
    isCheckingWatch: Boolean,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    playbackState: MediaPlaybackState,
    initialSpotifyClientId: String,
    spotifySyncState: SpotifySyncUiState,
    onRefreshStatus: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onMediaCommand: (MediaCommand) -> Unit,
    onSaveClientId: (String) -> Unit,
    onAuthorizeSpotify: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(
                watchNames = watchNames,
                isCheckingWatch = isCheckingWatch,
                onRefreshStatus = onRefreshStatus
            )

            NotificationAccessCard(
                hasNotificationAccess = hasNotificationAccess,
                isListenerConnected = isListenerConnected,
                onOpenSettings = onOpenNotificationSettings
            )

            BatteryStabilityCard(
                isUnrestricted = isBatteryUnrestricted,
                onOpenBatterySettings = onOpenBatterySettings
            )

            NowPlayingBridgeCard(
                playbackState = playbackState,
                onMediaCommand = onMediaCommand
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HeaderSection(
    watchNames: List<String>,
    isCheckingWatch: Boolean,
    onRefreshStatus: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Boox Turner Companion",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Phone Media Bridge & Watch Sync",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }

            OutlinedButton(
                onClick = onRefreshStatus,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentBlue)
            ) {
                Text(
                    text = if (isCheckingWatch) "Checking…" else "Refresh",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        val connected = watchNames.isNotEmpty()
        val dotColor = if (connected) StatusGreen else StatusAmber
        val statusLabel = when {
            isCheckingWatch && !connected -> "Checking connected Wear OS watches…"
            connected -> "Watch connected: ${watchNames.joinToString(", ")}"
            else -> "No Watch connected via Wear OS Data Layer"
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CardBg)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = statusLabel,
                color = if (connected) TextPrimary else TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NotificationAccessCard(
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    onOpenSettings: () -> Unit
) {
    CompanionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Notification Access",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            StatusBadge(
                text = if (hasNotificationAccess) "Active" else "Required",
                color = if (hasNotificationAccess) StatusGreen else StatusAmber
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val description = when {
            hasNotificationAccess && isListenerConnected ->
                "MediaSession bridge is active. Live track info and Watch media controls are enabled."
            hasNotificationAccess ->
                "Permission granted. Waiting for Android to bind the notification listener service."
            else ->
                "Grant Notification Access so Galaxy Watch 7 can read Now Playing metadata and control Spotify, Cast, or phone playback."
        }

        Text(
            text = description,
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        if (!hasNotificationAccess) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusAmber,
                    contentColor = Color(0xFF1A1100)
                )
            ) {
                Text(
                    text = "Grant Access",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BatteryStabilityCard(
    isUnrestricted: Boolean,
    onOpenBatterySettings: () -> Unit
) {
    CompanionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Background Stability",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            StatusBadge(
                text = if (isUnrestricted) "Unrestricted" else "Optimized",
                color = if (isUnrestricted) StatusGreen else StatusAmber
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isUnrestricted) {
                "Unrestricted battery is enabled so Watch controls stay responsive while casting Spotify to Chromecast with screen off."
            } else {
                "Set Boox Turner Companion (and Spotify) to Unrestricted battery so Android Doze doesn't drop Chromecast controls after 5 min."
            },
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        if (!isUnrestricted) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenBatterySettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusAmber),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAmber)
            ) {
                Text(text = "Open Battery Settings", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NowPlayingBridgeCard(
    playbackState: MediaPlaybackState,
    onMediaCommand: (MediaCommand) -> Unit
) {
    CompanionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Now Playing Bridge",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )

            val chipLabel = when {
                playbackState.isPlaying -> "Playing"
                playbackState.title.isNotBlank() -> "Paused"
                else -> "Idle"
            }
            val chipColor = when {
                playbackState.isPlaying -> AccentBlue
                playbackState.title.isNotBlank() -> TextSecondary
                else -> CardBorder
            }
            StatusBadge(text = chipLabel, color = chipColor)
        }

        Spacer(modifier = Modifier.height(12.dp))

        val title = playbackState.title.ifBlank { "No active track" }
        val artist = playbackState.artist.ifBlank {
            playbackState.statusHint ?: "Start Spotify or any media player on your phone"
        }

        Text(
            text = title,
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = artist,
            color = TextSecondary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (playbackState.activeDeviceName.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Source: ${playbackState.activeDeviceName}",
                color = AccentBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = CardBorder)
        Spacer(modifier = Modifier.height(12.dp))

        // Volume controls row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val volLabel = if (playbackState.volumePercent in 0..100) {
                "Volume: ${playbackState.volumePercent}%"
            } else {
                "Volume: —"
            }
            Text(
                text = volLabel,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onMediaCommand(MediaCommand.VOLUME_DOWN) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SurfaceSubtle,
                        contentColor = TextPrimary
                    )
                ) {
                    Text(text = "Vol −", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                FilledTonalButton(
                    onClick = { onMediaCommand(MediaCommand.VOLUME_UP) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SurfaceSubtle,
                        contentColor = TextPrimary
                    )
                ) {
                    Text(text = "Vol +", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Transport controls row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onMediaCommand(MediaCommand.PREVIOUS) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
            ) {
                Text(text = "Prev", fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = { onMediaCommand(MediaCommand.PLAY_PAUSE) },
                modifier = Modifier.weight(1.3f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = AccentOnBlue
                )
            ) {
                Text(
                    text = if (playbackState.isPlaying) "Pause" else "Play",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { onMediaCommand(MediaCommand.NEXT) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
            ) {
                Text(text = "Next", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun SpotifySyncCard(
    initialClientId: String,
    syncState: SpotifySyncUiState,
    onSaveClientId: (String) -> Unit,
    onAuthorizeSpotify: (String) -> Unit
) {
    var clientId by rememberSaveable { mutableStateOf(initialClientId) }

    CompanionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Spotify Direct Sync (Optional)",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (syncState is SpotifySyncUiState.Synced) {
                StatusBadge(text = "Synced", color = StatusGreen)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Authorize Spotify PKCE on your phone to push tokens to Watch 7 for standalone Spotify Connect playback.",
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = clientId,
            onValueChange = { updated ->
                clientId = updated
                onSaveClientId(updated)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Spotify Client ID") },
            placeholder = { Text("Paste app Client ID from Spotify Dashboard") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentBlue,
                unfocusedBorderColor = CardBorder,
                focusedLabelColor = AccentBlue,
                unfocusedLabelColor = TextSecondary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = AccentBlue,
                focusedContainerColor = SurfaceSubtle,
                unfocusedContainerColor = SurfaceSubtle
            )
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Redirect URI: ${PhoneSpotifyAuthHelper.REDIRECT_URI}",
            color = TextSecondary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(14.dp))

        val isBusy = syncState is SpotifySyncUiState.Authorizing
        Button(
            onClick = { onAuthorizeSpotify(clientId) },
            enabled = !isBusy && clientId.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentBlue,
                contentColor = AccentOnBlue,
                disabledContainerColor = SurfaceSubtle,
                disabledContentColor = TextSecondary
            )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = AccentBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Authorizing & Syncing…", fontWeight = FontWeight.SemiBold)
            } else {
                Text(text = "Authorize & Sync to Watch", fontWeight = FontWeight.SemiBold)
            }
        }

        val statusText: String?
        val statusColor: Color
        when (syncState) {
            is SpotifySyncUiState.Idle -> {
                statusText = syncState.lastSummary
                statusColor = TextSecondary
            }
            is SpotifySyncUiState.Authorizing -> {
                statusText = "Waiting for Spotify callback…"
                statusColor = AccentBlue
            }
            is SpotifySyncUiState.Synced -> {
                statusText = syncState.message
                statusColor = StatusGreen
            }
            is SpotifySyncUiState.Error -> {
                statusText = syncState.message
                statusColor = StatusError
            }
        }

        if (!statusText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun CompanionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (color == CardBorder) TextSecondary else color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
