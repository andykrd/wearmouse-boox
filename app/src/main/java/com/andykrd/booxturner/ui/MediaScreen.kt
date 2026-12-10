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
import androidx.compose.runtime.remember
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
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.tooling.preview.devices.WearDevices
import com.andykrd.booxturner.R
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.RotaryStepAccumulator
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaPlaybackState
import com.andykrd.booxturner.shared.MediaSource

@Composable
fun MediaScreen(
    playbackState: MediaPlaybackState,
    albumArtBytes: ByteArray? = null,
    isPhoneReachable: Boolean,
    onOpenNativeSpotify: () -> Unit,
    onCommand: (MediaCommand) -> Unit,
    onBack: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val rotaryAccumulator = remember { RotaryStepAccumulator(thresholdPx = 44f, cooldownMs = 180L) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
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
        if (albumArtBitmap != null) {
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
                                Color.Black.copy(alpha = 0.48f),
                                Color.Black.copy(alpha = 0.74f),
                                Color.Black.copy(alpha = 0.90f)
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
            // Top row: Back to Reader + quick jump to native Watch Spotify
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
                        .border(1.dp, Color(0xFF1DB954).copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(onClick = onOpenNativeSpotify)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isPhoneReachable) Color(0xFF22C55E) else Color(0xFF64748B))
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Spotify ↗",
                        color = Color(0xFF1DB954),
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
                        !isPhoneReachable -> "Phone disconnected"
                        !playbackState.statusHint.isNullOrBlank() -> playbackState.statusHint!!
                        else -> "Nothing playing"
                    }
                }
                val subtitleText = buildString {
                    if (playbackState.artist.isNotBlank()) append(playbackState.artist)
                    if (playbackState.activeDeviceName.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(playbackState.activeDeviceName)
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
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircleIconButton(
                        iconRes = R.drawable.ic_skip_prev,
                        contentDesc = "Previous track",
                        sizeDp = 38,
                        bgColor = Color(0xCC151C28),
                        iconTint = Color(0xFFE2E8F0),
                        onClick = { onCommand(MediaCommand.PREVIOUS) }
                    )

                    CircleIconButton(
                        iconRes = if (playbackState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        contentDesc = if (playbackState.isPlaying) "Pause" else "Play",
                        sizeDp = 50,
                        bgColor = Color(0xFF38BDF8),
                        iconTint = Color.Black,
                        onClick = { onCommand(MediaCommand.PLAY_PAUSE) }
                    )

                    CircleIconButton(
                        iconRes = R.drawable.ic_skip_next,
                        contentDesc = "Next track",
                        sizeDp = 38,
                        bgColor = Color(0xCC151C28),
                        iconTint = Color(0xFFE2E8F0),
                        onClick = { onCommand(MediaCommand.NEXT) }
                    )
                }
            }

            // Bottom row: Volume - / % / +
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
                    bgColor = Color(0xCC111827),
                    iconTint = Color(0xFFCBD5E1),
                    onClick = { onCommand(MediaCommand.VOLUME_DOWN) }
                )

                Text(
                    text = if (playbackState.volumePercent >= 0) "${playbackState.volumePercent}%" else "Vol",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )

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
                activeDeviceName = "Spotify (Cast)",
                source = MediaSource.PHONE,
                isAvailable = true
            ),
            isPhoneReachable = true,
            onOpenNativeSpotify = {},
            onCommand = {},
            onBack = {}
        )
    }
}
