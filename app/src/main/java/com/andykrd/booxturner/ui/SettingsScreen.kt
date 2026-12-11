package com.andykrd.booxturner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import androidx.wear.tooling.preview.devices.WearDevices
import com.andykrd.booxturner.R
import com.andykrd.booxturner.model.BackButtonMode
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.KeyPreset
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.ReaderBackground
import com.andykrd.booxturner.model.TurnerSettings

@Composable
fun SettingsScreen(
    settings: TurnerSettings,
    isConnected: Boolean,
    activeDeviceName: String? = null,
    onUpdateSettings: ((TurnerSettings) -> TurnerSettings) -> Unit,
    onTestTurn: (PageDirection) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenWatchOrientation: () -> Unit = {},
    onOpenButtonsSettings: () -> Unit = {},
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
                ListHeader {
                    Text(
                        text = if (!activeDeviceName.isNullOrBlank()) "Profile · $activeDeviceName" else "Settings",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { current ->
                            val nextMode = current.controlMode.next()
                            val nextBack = if (nextMode == ControlMode.BUTTONS_ONLY && current.backButtonMode == BackButtonMode.OFF) {
                                BackButtonMode.SINGLE_NEXT_DOUBLE_PREV
                            } else {
                                current.backButtonMode
                            }
                            current.copy(controlMode = nextMode, backButtonMode = nextBack)
                        }
                    },
                    label = { Text("Control mode", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text(settings.controlMode.label, color = Color(0xFF38BDF8)) },
                    icon = { Icon(painterResource(R.drawable.ic_touch), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(tapZoneLayout = it.tapZoneLayout.next()) }
                    },
                    label = { Text("Tap layout", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text(settings.tapZoneLayout.label, color = Color(0xFF38BDF8)) },
                    icon = { Icon(painterResource(R.drawable.ic_layout), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenWatchOrientation,
                    label = { Text("Watch orientation", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text("System wrist & shade", color = Color(0xFF94A3B8)) },
                    icon = { Icon(painterResource(R.drawable.ic_settings), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(keyPreset = it.keyPreset.next()) }
                    },
                    label = { Text("Boox keys", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text(settings.keyPreset.labelFor(settings.swapKeys), color = Color(0xFF38BDF8)) },
                    icon = { Icon(painterResource(R.drawable.ic_keyboard), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.swapKeys,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(swapKeys = checked) }
                    },
                    label = { Text("Swap Boox keys") },
                    secondaryLabel = { Text("Flip Vol/Pg/Arrow keys") },
                    toggleControl = { Switch(checked = settings.swapKeys) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactChip(
                        modifier = Modifier.weight(1f),
                        enabled = isConnected,
                        onClick = { onTestTurn(PageDirection.PREVIOUS) },
                        label = { Text("‹ Prev", fontSize = 11.sp) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1F2937))
                    )
                    CompactChip(
                        modifier = Modifier.weight(1f),
                        enabled = isConnected,
                        onClick = { onTestTurn(PageDirection.NEXT) },
                        label = { Text("Next ›", fontSize = 11.sp) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1F2937))
                    )
                }
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.invertDirection,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(invertDirection = checked) }
                    },
                    label = { Text("Invert swipes") },
                    secondaryLabel = { Text("← Next · → Prev (swipes/bezel)") },
                    toggleControl = { Switch(checked = settings.invertDirection) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.rotaryEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(rotaryEnabled = checked) }
                    },
                    label = { Text("Rotary bezel") },
                    secondaryLabel = { Text("Turn pages by bezel") },
                    toggleControl = { Switch(checked = settings.rotaryEnabled) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(backButtonMode = it.backButtonMode.next()) }
                    },
                    label = { Text("Back button", fontWeight = FontWeight.Medium) },
                    secondaryLabel = {
                        Text(
                            text = settings.backButtonMode.label,
                            color = if (settings.backButtonMode == BackButtonMode.OFF) {
                                Color(0xFF94A3B8)
                            } else {
                                Color(0xFF38BDF8)
                            }
                        )
                    },
                    icon = { Icon(painterResource(R.drawable.ic_keyboard), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenButtonsSettings,
                    label = { Text("Buttons & gestures", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text("System Back key setup", color = Color(0xFF94A3B8)) },
                    icon = { Icon(painterResource(R.drawable.ic_settings), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.hapticEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(hapticEnabled = checked) }
                    },
                    label = { Text("Vibration") },
                    secondaryLabel = { Text("Tick / double-tick") },
                    toggleControl = { Switch(checked = settings.hapticEnabled) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.keepScreenOn,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(keepScreenOn = checked) }
                    },
                    label = { Text("Keep screen on") },
                    toggleControl = { Switch(checked = settings.keepScreenOn) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(autoSleepTimeout = it.autoSleepTimeout.next()) }
                    },
                    label = { Text("Auto-sleep", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text(settings.autoSleepTimeout.label, color = Color(0xFF38BDF8)) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.autoHideHud,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(autoHideHud = checked) }
                    },
                    label = { Text("Auto-hide UI") },
                    secondaryLabel = { Text("Swipe up to reveal") },
                    toggleControl = { Switch(checked = settings.autoHideHud) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.stealthBlackout,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(stealthBlackout = checked) }
                    },
                    label = { Text("Stealth black") },
                    secondaryLabel = { Text("Fade to OLED black (12s)") },
                    toggleControl = { Switch(checked = settings.stealthBlackout) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(readerBackground = it.readerBackground.next()) }
                    },
                    label = { Text("Theme & art", fontWeight = FontWeight.Medium) },
                    secondaryLabel = {
                        val label = if (settings.readerBackground == ReaderBackground.SIMPLE) {
                            "${settings.readerBackground.label} · ${settings.simpleThemeColor.label}"
                        } else {
                            settings.readerBackground.label
                        }
                        Text(label, color = Color(0xFF38BDF8))
                    },
                    icon = { Icon(painterResource(R.drawable.ic_theme_palette), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            if (settings.readerBackground == ReaderBackground.SIMPLE) {
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onUpdateSettings { it.copy(simpleThemeColor = it.simpleThemeColor.next()) }
                        },
                        label = { Text("Simple color", fontWeight = FontWeight.Medium) },
                        secondaryLabel = { Text(settings.simpleThemeColor.label, color = Color(0xFF38BDF8)) },
                        icon = { Icon(painterResource(R.drawable.ic_visibility), contentDescription = null) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                    )
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateSettings { it.copy(musicButtonAction = it.musicButtonAction.next()) }
                    },
                    label = { Text("Music button ♪", fontWeight = FontWeight.Medium) },
                    secondaryLabel = { Text(settings.musicButtonAction.label, color = Color(0xFF1DB954)) },
                    icon = { Icon(painterResource(R.drawable.ic_music_note), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenMedia,
                    label = { Text("Phone player") },
                    icon = { Icon(painterResource(R.drawable.ic_music_note), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.dimScreen,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(dimScreen = checked) }
                    },
                    label = { Text("Night dim") },
                    secondaryLabel = { Text("Min brightness") },
                    toggleControl = { Switch(checked = settings.dimScreen) },
                    colors = ToggleChipDefaults.toggleChipColors(
                        uncheckedStartBackgroundColor = Color(0xFF111827),
                        uncheckedEndBackgroundColor = Color(0xFF111827)
                    )
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenDevices,
                    label = { Text("Bluetooth devices") },
                    icon = { Icon(painterResource(R.drawable.ic_bluetooth), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }
        }
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true, name = "Settings")
@Composable
fun SettingsScreenPreview() {
    MaterialTheme {
        SettingsScreen(
            settings = TurnerSettings(controlMode = ControlMode.SWIPES, keyPreset = KeyPreset.VOLUME),
            isConnected = true,
            activeDeviceName = "Go7",
            onUpdateSettings = {},
            onTestTurn = {},
            onOpenDevices = {},
            onOpenMedia = {},
            onBack = {}
        )
    }
}
