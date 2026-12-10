package com.andykrd.booxturner.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.tooling.preview.devices.WearDevices
import com.andykrd.booxturner.R
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.RotaryStepAccumulator
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.SpotifyDeviceInfo

@Composable
fun MediaScreen(
    playbackState: MediaPlaybackState,
    albumArtBytes: ByteArray? = null,
    activeSource: MediaSource,
    isPhoneReachable: Boolean,
    isSpotifyConfigured: Boolean,
    spotifyDevices: List<SpotifyDeviceInfo>,
    onToggleSource: () -> Unit,
    onOpenNativeSpotify: () -> Unit,
    onCommand: (MediaCommand) -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectSpotifyDevice: (String) -> Unit,
    onBack: () -> Unit
) {
    var showSpeakers by remember { mutableStateOf(false) }

    if (showSpeakers && activeSource == MediaSource.SPOTIFY_DIRECT) {
        SpotifyDevicesOverlay(
            devices = spotifyDevices,
            onRefresh = onRefreshDevices,
            onSelect = { id ->
                onSelectSpotifyDevice(id)
                showSpeakers = false
            },
            onBack = { showSpeakers = false }
        )
        return
    }

    val focusRequester = remember { FocusRequester() }
    val rotaryAccumulator = remember { RotaryStepAccumulator(thresholdPx = 44f, cooldownMs = 180L) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val accentColor = if (activeSource == MediaSource.SPOTIFY_DIRECT) {
        Color(0xFF1DB954)
    } else {
        Color(0xFF38BDF8)
    }

    val albumArtBitmap = remember(albumArtBytes) {
        albumArtBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onRotaryScrollEvent { event ->
                val step = rotaryAccumulator.onScroll(event.verticalScrollPixels, event.uptimeMillis)
                when (step) {
                    PageDirection.NEXT -> onCommand(MediaCommand.VOLUME_UP)
                    PageDirection.PREVIOUS -> onCommand(MediaCommand.VOLUME_DOWN)
                    null -> Unit
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable()
    ) {
        // Blurred album art backdrop (Spotify-style glow)
        if (albumArtBitmap != null && activeSource == MediaSource.PHONE) {
            Image(
                bitmap = albumArtBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(18.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.52f),
                                Color.Black.copy(alpha = 0.78f),
                                Color.Black.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
        // Top row: Back to Reader + Phone/Spotify badge
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC111827))
                    .border(1.dp, Color(0xFF283548), RoundedCornerShape(50))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "Back",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Read", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC111827))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable(onClick = if (isSpotifyConfigured) onToggleSource else onOpenNativeSpotify)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                activeSource == MediaSource.PHONE && isPhoneReachable -> Color(0xFF22C55E)
                                activeSource == MediaSource.SPOTIFY_DIRECT && isSpotifyConfigured -> Color(0xFF1DB954)
                                else -> Color(0xFF64748B)
                            }
                        )
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isSpotifyConfigured) activeSource.shortLabel else "Spotify ↗",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Center: Track info + transport controls
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val titleText = playbackState.title.ifBlank {
                when {
                    activeSource == MediaSource.SPOTIFY_DIRECT && !isSpotifyConfigured -> "Sync Spotify"
                    !playbackState.statusHint.isNullOrBlank() -> playbackState.statusHint!!
                    activeSource == MediaSource.PHONE && !isPhoneReachable -> "Open S26U App"
                    else -> "Nothing playing"
                }
            }
            val subtitleText = buildString {
                if (playbackState.artist.isNotBlank()) append(playbackState.artist)
                if (playbackState.activeDeviceName.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(playbackState.activeDeviceName)
                }
                if (isEmpty() && activeSource == MediaSource.SPOTIFY_DIRECT && !isSpotifyConfigured) {
                    append("Use Phone Companion")
                }
            }

            Text(
                text = titleText,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            if (subtitleText.isNotBlank()) {
                Text(
                    text = subtitleText,
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transport row: Prev | Play/Pause | Next
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircleIconButton(
                    iconRes = R.drawable.ic_skip_prev,
                    contentDesc = "Previous track",
                    sizeDp = 38,
                    bgColor = Color(0xFF151C28),
                    iconTint = Color(0xFFE2E8F0),
                    onClick = { onCommand(MediaCommand.PREVIOUS) }
                )

                CircleIconButton(
                    iconRes = if (playbackState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    contentDesc = if (playbackState.isPlaying) "Pause" else "Play",
                    sizeDp = 50,
                    bgColor = accentColor,
                    iconTint = Color.Black,
                    onClick = { onCommand(MediaCommand.PLAY_PAUSE) }
                )

                CircleIconButton(
                    iconRes = R.drawable.ic_skip_next,
                    contentDesc = "Next track",
                    sizeDp = 38,
                    bgColor = Color(0xFF151C28),
                    iconTint = Color(0xFFE2E8F0),
                    onClick = { onCommand(MediaCommand.NEXT) }
                )
            }
        }

        // Bottom row: Volume - / % / + (and Speakers button in Spotify Direct)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircleIconButton(
                iconRes = R.drawable.ic_volume_down,
                contentDesc = "Volume down",
                sizeDp = 30,
                bgColor = Color(0xFF111827),
                iconTint = Color(0xFFCBD5E1),
                onClick = { onCommand(MediaCommand.VOLUME_DOWN) }
            )

            if (activeSource == MediaSource.SPOTIFY_DIRECT && isSpotifyConfigured) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF111827))
                        .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(50))
                        .clickable {
                            onRefreshDevices()
                            showSpeakers = true
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_speaker),
                        contentDescription = "Speakers",
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (playbackState.volumePercent >= 0) "${playbackState.volumePercent}%" else "Cast",
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.sp
                    )
                }
            } else {
                Text(
                    text = if (playbackState.volumePercent >= 0) "${playbackState.volumePercent}%" else "Vol",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            CircleIconButton(
                iconRes = R.drawable.ic_volume_up,
                contentDesc = "Volume up",
                sizeDp = 30,
                bgColor = Color(0xCC111827),
                iconTint = Color(0xFFCBD5E1),
                onClick = { onCommand(MediaCommand.VOLUME_UP) }
            )
        }
        }
    }
}

@Composable
private fun CircleIconButton(
    iconRes: Int,
    contentDesc: String,
    sizeDp: Int,
    bgColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDesc,
            tint = iconTint,
            modifier = Modifier.size((sizeDp * 0.52f).dp)
        )
    }
}

@Composable
private fun SpotifyDevicesOverlay(
    devices: List<SpotifyDeviceInfo>,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                CompactChip(
                    onClick = onBack,
                    label = { Text("Player", fontSize = 12.sp) },
                    icon = { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1E293B))
                )
            }

            item {
                CompactChip(
                    onClick = onRefresh,
                    label = { Text("Refresh speakers", fontSize = 11.sp) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            if (devices.isEmpty()) {
                item {
                    Text(
                        text = "No Spotify Connect devices found",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                items(devices, key = { it.id }) { dev ->
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(dev.id) },
                        label = {
                            Text(
                                text = dev.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (dev.isActive) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = if (dev.isActive) "${dev.type} · Active" else dev.type,
                                color = if (dev.isActive) Color(0xFF1DB954) else Color(0xFF94A3B8)
                            )
                        },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_speaker),
                                contentDescription = null,
                                tint = if (dev.isActive) Color(0xFF1DB954) else Color.White
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = if (dev.isActive) Color(0xFF0E291A) else Color(0xFF111827)
                        )
                    )
                }
            }
        }
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true, name = "Media Phone")
@Composable
fun MediaScreenPreview() {
    MaterialTheme {
        MediaScreen(
            playbackState = MediaPlaybackState(
                title = "Midnight City",
                artist = "M83",
                isPlaying = true,
                volumePercent = 65,
                activeDeviceName = "Living Room Cast",
                source = MediaSource.PHONE,
                isAvailable = true
            ),
            activeSource = MediaSource.PHONE,
            isPhoneReachable = true,
            isSpotifyConfigured = true,
            spotifyDevices = emptyList(),
            onToggleSource = {},
            onOpenNativeSpotify = {},
            onCommand = {},
            onRefreshDevices = {},
            onSelectSpotifyDevice = {},
            onBack = {}
        )
    }
}
