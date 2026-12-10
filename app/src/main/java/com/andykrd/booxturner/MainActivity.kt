package com.andykrd.booxturner

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import androidx.compose.runtime.mutableStateOf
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
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.andykrd.booxturner.bluetooth.ConnectionState
import com.andykrd.booxturner.bluetooth.HidDeviceManager
import com.andykrd.booxturner.data.TurnerPreferences
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.resolvePageAction
import com.andykrd.booxturner.ui.DevicesScreen
import com.andykrd.booxturner.ui.HapticHelper
import com.andykrd.booxturner.ui.ReaderScreen
import com.andykrd.booxturner.ui.SettingsScreen

private enum class AppScreen {
    READER,
    SETTINGS,
    DEVICES
}

class MainActivity : ComponentActivity() {

    private lateinit var preferences: TurnerPreferences
    private lateinit var hidManager: HidDeviceManager
    private lateinit var hapticHelper: HapticHelper

    private var hasBtPermissions by mutableStateOf(false)
    private var currentScreen by mutableStateOf(AppScreen.READER)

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
        hapticHelper = HapticHelper(this)
        hidManager = HidDeviceManager(this) { address, name ->
            preferences.update {
                it.copy(lastDeviceAddress = address, lastDeviceName = name)
            }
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
        hasBtPermissions = checkBluetoothPermissions()
        if (hasBtPermissions) {
            hidManager.refreshBondedDevices()
            hidManager.ensureConnected(preferences.settings.value.lastDeviceAddress)
        }
    }

    override fun onDestroy() {
        hidManager.stop()
        super.onDestroy()
    }

    @Composable
    private fun BooxTurnerApp() {
        if (!hasBtPermissions) {
            PermissionPromptScreen(onGrantClick = { requestBluetoothPermissions() })
            return
        }

        val settings by preferences.settings.collectAsStateWithLifecycle()
        val hidState by hidManager.state.collectAsStateWithLifecycle()

        // Keep screen on & night dim brightness only on Reader screen
        LaunchedEffect(currentScreen, settings.keepScreenOn, settings.dimScreen) {
            val isReader = currentScreen == AppScreen.READER
            if (isReader && settings.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val lp = window.attributes
            lp.screenBrightness = if (isReader && settings.dimScreen) {
                0.02f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp
        }

        BackHandler(enabled = currentScreen != AppScreen.READER) {
            if (currentScreen == AppScreen.DEVICES) {
                hidManager.stopDiscovery()
            }
            currentScreen = AppScreen.READER
        }

        val handleTurnPage: (PageDirection) -> Boolean = { direction ->
            val action = resolvePageAction(
                direction = direction,
                preset = settings.keyPreset,
                inverted = settings.invertDirection
            )
            val sent = hidManager.sendAction(action)
            if (settings.hapticEnabled) {
                if (sent) {
                    hapticHelper.vibrateTurn(direction)
                } else {
                    hapticHelper.vibrateWarning()
                }
            }
            sent
        }

        when (currentScreen) {
            AppScreen.READER -> ReaderScreen(
                connectionState = hidState.connectionState,
                settings = settings,
                onTurnPage = handleTurnPage,
                onOpenDevices = {
                    hidManager.refreshBondedDevices()
                    currentScreen = AppScreen.DEVICES
                },
                onOpenSettings = {
                    currentScreen = AppScreen.SETTINGS
                }
            )

            AppScreen.SETTINGS -> SettingsScreen(
                settings = settings,
                isConnected = hidState.connectionState is ConnectionState.Connected,
                onUpdateSettings = { preferences.update(it) },
                onTestTurn = { handleTurnPage(it) },
                onOpenDevices = {
                    hidManager.refreshBondedDevices()
                    currentScreen = AppScreen.DEVICES
                },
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
        }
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
