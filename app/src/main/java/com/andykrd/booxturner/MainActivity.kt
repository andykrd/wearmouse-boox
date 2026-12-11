package com.andykrd.booxturner

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.SwipeToDismissBox
import androidx.wear.compose.material.Text
import com.andykrd.booxturner.bluetooth.ConnectionState
import com.andykrd.booxturner.bluetooth.HidDeviceManager
import com.andykrd.booxturner.data.DeviceProfile
import com.andykrd.booxturner.data.DeviceProfileStore
import com.andykrd.booxturner.data.TurnerPreferences
import com.andykrd.booxturner.media.WatchMediaCoordinator
import com.andykrd.booxturner.model.AutoSleepTracker
import com.andykrd.booxturner.model.BackButtonMode
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.MusicButtonAction
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.TurnerSettings
import com.andykrd.booxturner.model.resolvePageAction
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.TapZoneLayout
import com.andykrd.booxturner.tile.BooxTileService
import com.andykrd.booxturner.ui.DevicesScreen
import com.andykrd.booxturner.ui.HapticHelper
import com.andykrd.booxturner.ui.MediaScreen
import com.andykrd.booxturner.ui.ReaderScreen
import com.andykrd.booxturner.ui.SettingsScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppScreen {
    READER,
    SETTINGS,
    DEVICES,
    MEDIA
}

class MainActivity : ComponentActivity() {

    private lateinit var preferences: TurnerPreferences
    private lateinit var profileStore: DeviceProfileStore
    private lateinit var hidManager: HidDeviceManager
    private lateinit var mediaCoordinator: WatchMediaCoordinator
    private lateinit var hapticHelper: HapticHelper
    private val autoSleepTracker = AutoSleepTracker(SystemClock.elapsedRealtime())

    private var hasBtPermissions by mutableStateOf(false)
    private var currentScreen by mutableStateOf(AppScreen.READER)
    private var lastActivityTick by mutableLongStateOf(0L)
    private var externalTurnEvent by mutableStateOf<Pair<Long, PageDirection>?>(null)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = requiredBluetoothPermissions().all { perm ->
            results[perm] == true ||
                ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }
        hasBtPermissions = granted
        if (granted) {
            startHidAutoConnect()
        }
    }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Discoverability handled by system dialog */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        preferences = TurnerPreferences(this)
        profileStore = DeviceProfileStore(this)
        hapticHelper = HapticHelper(this)
        mediaCoordinator = WatchMediaCoordinator(this)
        mediaCoordinator.start()

        hidManager = HidDeviceManager(this) { address, name ->
            onBluetoothDeviceConnected(address, name)
        }

        hasBtPermissions = checkBluetoothPermissions()
        if (hasBtPermissions) {
            startHidAutoConnect()
        } else {
            requestBluetoothPermissions()
        }

        setContent {
            MaterialTheme {
                BooxTurnerApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
        lastActivityTick++
        hasBtPermissions = checkBluetoothPermissions()
        if (hasBtPermissions) {
            hidManager.refreshBondedDevices()
            hidManager.ensureConnected(preferences.settings.value.lastDeviceAddress)
        }
        mediaCoordinator.refresh()
    }

    override fun onDestroy() {
        mediaCoordinator.stop()
        hidManager.stop()
        super.onDestroy()
    }

    private fun onBluetoothDeviceConnected(address: String, name: String) {
        val existingProfile = profileStore.getProfile(address)
        if (existingProfile != null) {
            preferences.update { current ->
                current.copy(
                    controlMode = existingProfile.controlMode,
                    keyPreset = existingProfile.keyPreset,
                    swapKeys = existingProfile.swapKeys,
                    invertDirection = existingProfile.invertDirection,
                    rotaryEnabled = existingProfile.rotaryEnabled,
                    tapZoneLayout = existingProfile.tapZoneLayout,
                    lastDeviceAddress = address,
                    lastDeviceName = name
                )
            }
        } else {
            preferences.update { current ->
                current.copy(lastDeviceAddress = address, lastDeviceName = name)
            }
            saveCurrentProfileForDevice(address, name, preferences.settings.value)
        }
        BooxTileService.requestUpdate(this)
    }

    private fun saveCurrentProfileForDevice(address: String, name: String, settings: TurnerSettings) {
        profileStore.saveProfile(
            DeviceProfile(
                address = address,
                deviceName = name,
                controlMode = settings.controlMode,
                keyPreset = settings.keyPreset,
                invertDirection = settings.invertDirection,
                rotaryEnabled = settings.rotaryEnabled,
                tapZoneLayout = settings.tapZoneLayout,
                swapKeys = settings.swapKeys
            )
        )
    }

    @Composable
    private fun BooxTurnerApp() {
        if (!hasBtPermissions) {
            PermissionPromptScreen(onGrantClick = { requestBluetoothPermissions() })
            return
        }

        val settings by preferences.settings.collectAsStateWithLifecycle()
        val hidState by hidManager.state.collectAsStateWithLifecycle()
        val playbackState by mediaCoordinator.playbackState.collectAsStateWithLifecycle()
        val isPhoneReachable by mediaCoordinator.isPhoneReachable.collectAsStateWithLifecycle()
        val albumArtBytes by mediaCoordinator.albumArtBytes.collectAsStateWithLifecycle()

        // Keep screen on (with auto-sleep inactivity timeout) & night dim brightness on Reader screen
        LaunchedEffect(
            currentScreen,
            settings.keepScreenOn,
            settings.autoSleepTimeout,
            settings.dimScreen,
            lastActivityTick
        ) {
            val isReader = currentScreen == AppScreen.READER
            val lp = window.attributes
            lp.screenBrightness = if (isReader && settings.dimScreen) {
                0.02f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp

            while (true) {
                val keepOn = autoSleepTracker.shouldKeepScreenOn(
                    isReaderScreen = isReader,
                    keepScreenOnSetting = settings.keepScreenOn,
                    timeout = settings.autoSleepTimeout,
                    nowMs = SystemClock.elapsedRealtime()
                )
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                if (!isReader || !settings.keepScreenOn || !keepOn) break
                delay(15_000L)
            }
        }

        BackHandler(enabled = currentScreen != AppScreen.READER) {
            if (currentScreen == AppScreen.DEVICES) {
                hidManager.stopDiscovery()
            }
            currentScreen = AppScreen.READER
        }

        val updateSettingsAndProfile: ((TurnerSettings) -> TurnerSettings) -> Unit = { transform ->
            preferences.update(transform)
            val updated = preferences.settings.value
            val conn = hidState.connectionState
            if (conn is ConnectionState.Connected) {
                saveCurrentProfileForDevice(conn.address, conn.name, updated)
            } else if (!updated.lastDeviceAddress.isNullOrBlank()) {
                saveCurrentProfileForDevice(
                    address = updated.lastDeviceAddress,
                    name = updated.lastDeviceName ?: updated.lastDeviceAddress,
                    settings = updated
                )
            }
            BooxTileService.requestUpdate(this)
        }

        val handleTurnPage: (PageDirection, Boolean) -> Boolean = { direction, suppressHaptic ->
            autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
            lastActivityTick++
            val action = resolvePageAction(
                direction = direction,
                preset = settings.keyPreset,
                inverted = settings.swapKeys
            )
            val sent = hidManager.sendAction(action)
            if (settings.hapticEnabled) {
                if (sent) {
                    if (!suppressHaptic) {
                        hapticHelper.vibrateTurn(direction)
                    }
                } else {
                    hapticHelper.vibrateWarning()
                }
            }
            sent
        }

        val uiScope = rememberCoroutineScope()
        var pendingBackNextJob by remember { mutableStateOf<Job?>(null) }

        BackHandler(enabled = currentScreen == AppScreen.READER && settings.backButtonMode != BackButtonMode.OFF) {
            when (settings.backButtonMode) {
                BackButtonMode.OFF -> Unit

                BackButtonMode.NEXT_ONLY -> {
                    handleTurnPage(PageDirection.NEXT, false)
                    externalTurnEvent = SystemClock.elapsedRealtime() to PageDirection.NEXT
                }

                BackButtonMode.SINGLE_NEXT_DOUBLE_PREV -> {
                    val existing = pendingBackNextJob
                    if (existing != null && existing.isActive) {
                        existing.cancel()
                        pendingBackNextJob = null
                        handleTurnPage(PageDirection.PREVIOUS, false)
                        externalTurnEvent = SystemClock.elapsedRealtime() to PageDirection.PREVIOUS
                    } else {
                        pendingBackNextJob = uiScope.launch {
                            delay(240L)
                            pendingBackNextJob = null
                            handleTurnPage(PageDirection.NEXT, false)
                            externalTurnEvent = SystemClock.elapsedRealtime() to PageDirection.NEXT
                        }
                    }
                }
            }
        }

        val openMediaAction: () -> Unit = {
            if (settings.musicButtonAction == MusicButtonAction.OPEN_SPOTIFY && launchNativeSpotify()) {
                // Launched native Spotify app; swiping back returns straight to Boox Turner Reader
            } else {
                mediaCoordinator.refresh()
                currentScreen = AppScreen.MEDIA
            }
        }

        val dispatchQuickMediaCommand: (MediaCommand) -> Unit = { cmd ->
            autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
            lastActivityTick++
            val usePhoneCompanion = isPhoneReachable &&
                (settings.musicButtonAction == MusicButtonAction.PHONE_PLAYER ||
                    playbackState.isAvailable)
            if (usePhoneCompanion) {
                mediaCoordinator.sendCommand(cmd)
            } else {
                mediaCoordinator.sendLocalWatchCommand(cmd)
            }
            if (settings.hapticEnabled) hapticHelper.vibrateTurn(PageDirection.NEXT)
        }

        val renderReader: @Composable () -> Unit = {
            ReaderScreen(
                connectionState = hidState.connectionState,
                settings = settings,
                isMediaPlaying = playbackState.isPlaying,
                mediaTitle = playbackState.title,
                mediaArtist = playbackState.artist,
                albumArtBytes = albumArtBytes,
                externalTurnEvent = externalTurnEvent,
                onTurnPage = handleTurnPage,
                onMediaPlayPause = { dispatchQuickMediaCommand(MediaCommand.PLAY_PAUSE) },
                onMediaNextTrack = { dispatchQuickMediaCommand(MediaCommand.NEXT) },
                onSelectBackground = { newBg, newSimpleColor ->
                    autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
                    lastActivityTick++
                    updateSettingsAndProfile {
                        it.copy(
                            readerBackground = newBg,
                            simpleThemeColor = newSimpleColor
                        )
                    }
                    if (settings.hapticEnabled) hapticHelper.vibrateTurn(PageDirection.NEXT)
                },
                onCycleLayout = {
                    autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
                    lastActivityTick++
                    updateSettingsAndProfile { current ->
                        val fromNonTapMode = current.controlMode == ControlMode.SWIPES ||
                            current.controlMode == ControlMode.BUTTONS_ONLY
                        val nextLayout = if (fromNonTapMode) {
                            TapZoneLayout.ALL_NEXT
                        } else {
                            current.tapZoneLayout.nextQuickLayout()
                        }
                        current.copy(
                            controlMode = if (fromNonTapMode) {
                                ControlMode.BOTH
                            } else {
                                current.controlMode
                            },
                            tapZoneLayout = nextLayout
                        )
                    }
                    if (settings.hapticEnabled) hapticHelper.vibrateTurn(PageDirection.NEXT)
                },
                onOpenDevices = {
                    hidManager.refreshBondedDevices()
                    currentScreen = AppScreen.DEVICES
                },
                onOpenMedia = openMediaAction,
                onOpenSettings = {
                    currentScreen = AppScreen.SETTINGS
                }
            )
        }

        if (currentScreen == AppScreen.READER) {
            renderReader()
        } else {
            val dismissState = key(currentScreen) { rememberSwipeToDismissBoxState() }
            SwipeToDismissBox(
                state = dismissState,
                onDismissed = {
                    if (currentScreen == AppScreen.DEVICES) {
                        hidManager.stopDiscovery()
                    }
                    currentScreen = AppScreen.READER
                }
            ) { isBackground ->
                if (isBackground) {
                    renderReader()
                } else {
                    when (currentScreen) {
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            isConnected = hidState.connectionState is ConnectionState.Connected,
                            activeDeviceName = (hidState.connectionState as? ConnectionState.Connected)?.name,
                            onUpdateSettings = updateSettingsAndProfile,
                            onTestTurn = { handleTurnPage(it, false) },
                            onOpenDevices = {
                                hidManager.refreshBondedDevices()
                                currentScreen = AppScreen.DEVICES
                            },
                            onOpenMedia = {
                                mediaCoordinator.refresh()
                                currentScreen = AppScreen.MEDIA
                            },
                            onOpenWatchOrientation = { openSystemOrientationSettings() },
                            onOpenButtonsSettings = { openButtonsGesturesSettings() },
                            onBack = { currentScreen = AppScreen.READER }
                        )

                        AppScreen.DEVICES -> DevicesScreen(
                            hidState = hidState,
                            onConnect = { address -> hidManager.connectByAddress(address) },
                            onDisconnect = { hidManager.disconnect() },
                            onPair = { address -> hidManager.pairDevice(address) },
                            onMakeDiscoverable = { requestDiscoverable() },
                            onToggleScan = {
                                if (hidState.isDiscovering) {
                                    hidManager.stopDiscovery()
                                } else {
                                    hidManager.startDiscovery()
                                }
                            },
                            onBack = {
                                hidManager.stopDiscovery()
                                currentScreen = AppScreen.READER
                            }
                        )

                        AppScreen.MEDIA -> MediaScreen(
                            playbackState = playbackState,
                            albumArtBytes = albumArtBytes,
                            isPhoneReachable = isPhoneReachable,
                            onOpenNativeSpotify = { launchNativeSpotify() },
                            onCommand = { cmd ->
                                autoSleepTracker.recordActivity(SystemClock.elapsedRealtime())
                                mediaCoordinator.sendCommand(cmd)
                            },
                            onBack = { currentScreen = AppScreen.READER }
                        )

                        AppScreen.READER -> renderReader()
                    }
                }
            }
        }
    }

    private fun launchNativeSpotify(): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(SPOTIFY_PACKAGE) ?: return false
        return try {
            startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun openSystemOrientationSettings() {
        val candidates = listOf(
            Intent(SAMSUNG_ORIENTATION_ACTION),
            Intent(SAMSUNG_GENERAL_SETTINGS_ACTION),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            val launched = runCatching {
                startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }

    private fun openButtonsGesturesSettings() {
        val candidates = listOf(
            Intent(SAMSUNG_BUTTONS_GESTURES_ACTION),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            val launched = runCatching {
                startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }

    companion object {
        private const val SPOTIFY_PACKAGE = "com.spotify.music"
        private const val SAMSUNG_ORIENTATION_ACTION =
            "com.samsung.android.clockwork.settings.ACTION_MSG_ID_SHOW_ORIENTATION"
        private const val SAMSUNG_GENERAL_SETTINGS_ACTION =
            "com.samsung.android.clockwork.settings.action.SHOW_GENERAL_SETTING"
        private const val SAMSUNG_BUTTONS_GESTURES_ACTION =
            "android.settings.BUTTONS_GESTURES_SETTINGS"
    }

    private fun startHidAutoConnect() {
        hidManager.start(autoConnectAddress = preferences.settings.value.lastDeviceAddress)
    }

    private fun requestDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        }
        discoverableLauncher.launch(intent)
    }

    private fun requiredBluetoothPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            emptyList()
        }

    private fun checkBluetoothPermissions(): Boolean =
        requiredBluetoothPermissions().all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }

    private fun requestBluetoothPermissions() {
        val missing = requiredBluetoothPermissions().filter { perm ->
            ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            hasBtPermissions = true
            startHidAutoConnect()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

@Composable
private fun PermissionPromptScreen(onGrantClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Bluetooth permission is needed to connect to Onyx Boox",
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Chip(
            onClick = onGrantClick,
            label = { Text("Allow Bluetooth") }
        )
    }
}
