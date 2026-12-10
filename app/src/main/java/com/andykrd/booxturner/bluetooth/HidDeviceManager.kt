package com.andykrd.booxturner.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.andykrd.booxturner.model.HidKeyAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class BtDeviceInfo(
    val address: String,
    val name: String,
    val isBonded: Boolean,
    val isBonding: Boolean = false
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val address: String, val name: String) : ConnectionState
    data class Connected(val address: String, val name: String) : ConnectionState
}

data class HidManagerState(
    val isBluetoothEnabled: Boolean = false,
    val isHidAppRegistered: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val bondedDevices: List<BtDeviceInfo> = emptyList(),
    val discoveredDevices: List<BtDeviceInfo> = emptyList(),
    val isDiscovering: Boolean = false,
    val statusMessage: String? = null
)

@SuppressLint("MissingPermission")
class HidDeviceManager(
    context: Context,
    private val onDeviceConnectedCallback: (address: String, name: String) -> Unit = { _, _ -> }
) {
    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sendExecutor = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow(
        HidManagerState(isBluetoothEnabled = adapter?.isEnabled == true)
    )
    val state: StateFlow<HidManagerState> = _state.asStateFlow()

    @Volatile
    private var hidDeviceProxy: BluetoothHidDevice? = null

    @Volatile
    private var connectedDevice: BluetoothDevice? = null

    @Volatile
    private var pendingConnectAddress: String? = null

    @Volatile
    private var isAppRegistered: Boolean = false

    @Volatile
    private var isConnectingProxy: Boolean = false

    @Volatile
    private var registerRetryCount: Int = 0

    @Volatile
    private var userDisconnected: Boolean = false

    private var isStarted: Boolean = false

    private val connectTimeoutRunnable = Runnable {
        if (_state.value.connectionState is ConnectionState.Connecting) {
            Log.w(TAG, "HID connect timed out; resetting to Disconnected")
            pendingConnectAddress = null
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    statusMessage = "Tap Go7 to retry"
                )
            }
        }
    }

    private val lastKeyboardReport = ByteArray(8)
    private val lastConsumerReport = ByteArray(1)
    private val discoveredMap = LinkedHashMap<String, BtDeviceInfo>()

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            isConnectingProxy = false
            val hidProxy = proxy as BluetoothHidDevice
            hidDeviceProxy = hidProxy
            if (isAppRegistered) {
                Log.d(TAG, "HID_DEVICE proxy connected (app already registered)")
                refreshBondedDevices()
                val target = pendingConnectAddress
                if (target != null) connectByAddress(target)
                return
            }
            Log.d(TAG, "HID_DEVICE proxy connected, registering SDP app")
            registerRetryCount = 0
            registerSdpApp(hidProxy)
            refreshBondedDevices()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            Log.d(TAG, "HID_DEVICE proxy disconnected")
            isConnectingProxy = false
            mainHandler.removeCallbacks(connectTimeoutRunnable)
            hidDeviceProxy = null
            connectedDevice = null
            isAppRegistered = false
            _state.update {
                it.copy(
                    isHidAppRegistered = false,
                    connectionState = ConnectionState.Disconnected
                )
            }
        }
    }

    private fun registerSdpApp(hidProxy: BluetoothHidDevice) {
        try {
            val accepted = hidProxy.registerApp(
                HidConstants.createSdpSettings(),
                null,
                HidConstants.createQosSettings(),
                { command -> command.run() },
                hidCallback
            )
            if (!accepted) {
                Log.w(TAG, "registerApp returned false (attempt=$registerRetryCount)")
                if (registerRetryCount < 2) {
                    registerRetryCount++
                    try {
                        hidProxy.unregisterApp()
                    } catch (_: Throwable) {
                    }
                    mainHandler.postDelayed({
                        val currentProxy = hidDeviceProxy
                        if (isStarted && currentProxy != null && !isAppRegistered) {
                            registerSdpApp(currentProxy)
                        }
                    }, 450L)
                } else {
                    _state.update { it.copy(statusMessage = "HID register busy") }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing Bluetooth permission on registerApp", e)
            _state.update { it.copy(statusMessage = "Bluetooth permission required") }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to register HID app", e)
            _state.update { it.copy(statusMessage = "HID init failed") }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.d(TAG, "onAppStatusChanged: registered=$registered plugged=${pluggedDevice?.address}")
            mainHandler.post {
                isAppRegistered = registered
                _state.update { it.copy(isHidAppRegistered = registered) }
                if (registered) {
                    val alreadyConnected = try {
                        hidDeviceProxy?.connectedDevices?.firstOrNull()
                    } catch (_: Throwable) {
                        null
                    }
                    val target = pendingConnectAddress
                    when {
                        alreadyConnected != null && (target == null || alreadyConnected.address == target) ->
                            syncConnectedDevice(alreadyConnected)
                        target != null -> connectByAddress(target)
                        pluggedDevice != null -> syncConnectedDevice(pluggedDevice)
                    }
                } else {
                    mainHandler.removeCallbacks(connectTimeoutRunnable)
                    connectedDevice = null
                    _state.update { it.copy(connectionState = ConnectionState.Disconnected) }
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.d(TAG, "onConnectionStateChanged: ${device.address} -> $state")
            mainHandler.post {
                val deviceName = safeDeviceName(device)
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        mainHandler.removeCallbacks(connectTimeoutRunnable)
                        connectedDevice = device
                        pendingConnectAddress = null
                        _state.update {
                            it.copy(
                                connectionState = ConnectionState.Connected(device.address, deviceName),
                                statusMessage = null
                            )
                        }
                        refreshBondedDevices()
                        onDeviceConnectedCallback(device.address, deviceName)
                    }

                    BluetoothProfile.STATE_CONNECTING -> {
                        _state.update {
                            it.copy(
                                connectionState = ConnectionState.Connecting(device.address, deviceName)
                            )
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTED -> {
                        mainHandler.removeCallbacks(connectTimeoutRunnable)
                        if (connectedDevice?.address == device.address) {
                            connectedDevice = null
                        }
                        if (pendingConnectAddress == device.address) {
                            pendingConnectAddress = null
                        }
                        _state.update {
                            it.copy(connectionState = ConnectionState.Disconnected)
                        }
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val proxy = hidDeviceProxy ?: return
            if (type != BluetoothHidDevice.REPORT_TYPE_INPUT) {
                proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
                return
            }
            val report = when (id) {
                HidConstants.ID_KEYBOARD -> lastKeyboardReport
                HidConstants.ID_CONSUMER -> lastConsumerReport
                else -> null
            }
            if (report != null) {
                proxy.replyReport(device, type, id, report)
            } else {
                proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
            }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) {
            hidDeviceProxy?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = btState == BluetoothAdapter.STATE_ON
                    _state.update { it.copy(isBluetoothEnabled = enabled) }
                    if (enabled) {
                        connectProfileProxy()
                        refreshBondedDevices()
                    }
                }

                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _state.update { it.copy(isDiscovering = true) }
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.update { it.copy(isDiscovering = false) }
                }

                BluetoothDevice.ACTION_FOUND,
                BluetoothDevice.ACTION_NAME_CHANGED -> {
                    val device = extractDevice(intent) ?: return
                    if (device.bondState == BluetoothDevice.BOND_NONE && isHidHostCandidate(device)) {
                        discoveredMap[device.address] = BtDeviceInfo(
                            address = device.address,
                            name = safeDeviceName(device),
                            isBonded = false,
                            isBonding = false
                        )
                        _state.update { it.copy(discoveredDevices = discoveredMap.values.toList()) }
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractDevice(intent) ?: return
                    when (device.bondState) {
                        BluetoothDevice.BOND_BONDED -> {
                            discoveredMap.remove(device.address)
                            _state.update { it.copy(discoveredDevices = discoveredMap.values.toList()) }
                            refreshBondedDevices()
                            connectByAddress(device.address)
                        }

                        BluetoothDevice.BOND_BONDING -> {
                            discoveredMap[device.address] = BtDeviceInfo(
                                address = device.address,
                                name = safeDeviceName(device),
                                isBonded = false,
                                isBonding = true
                            )
                            _state.update { it.copy(discoveredDevices = discoveredMap.values.toList()) }
                        }

                        BluetoothDevice.BOND_NONE -> {
                            discoveredMap[device.address]?.let { existing ->
                                discoveredMap[device.address] = existing.copy(isBonding = false)
                                _state.update { it.copy(discoveredDevices = discoveredMap.values.toList()) }
                            }
                            refreshBondedDevices()
                        }
                    }
                }
            }
        }
    }

    fun start(autoConnectAddress: String? = null) {
        if (isStarted) {
            refreshBondedDevices()
            if (autoConnectAddress != null && connectedDevice == null) {
                connectByAddress(autoConnectAddress)
            }
            return
        }
        isStarted = true
        pendingConnectAddress = autoConnectAddress

        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext,
            bluetoothReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        val enabled = adapter?.isEnabled == true
        _state.update { it.copy(isBluetoothEnabled = enabled) }
        if (enabled) {
            connectProfileProxy()
            refreshBondedDevices()
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        stopDiscovery()
        try {
            appContext.unregisterReceiver(bluetoothReceiver)
        } catch (_: IllegalArgumentException) {
        }
        val proxy = hidDeviceProxy
        if (proxy != null) {
            try {
                for (dev in proxy.connectedDevices) {
                    proxy.disconnect(dev)
                }
                if (isAppRegistered) {
                    proxy.unregisterApp()
                }
                adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
            } catch (e: Throwable) {
                Log.w(TAG, "Error closing HID proxy", e)
            }
        }
        hidDeviceProxy = null
        connectedDevice = null
        pendingConnectAddress = null
        isAppRegistered = false
        isConnectingProxy = false
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        _state.update {
            it.copy(
                isHidAppRegistered = false,
                connectionState = ConnectionState.Disconnected,
                isDiscovering = false
            )
        }
    }

    private fun connectProfileProxy() {
        if (hidDeviceProxy != null || isConnectingProxy) return
        isConnectingProxy = true
        try {
            val started = adapter?.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE) ?: false
            if (!started) {
                isConnectingProxy = false
            }
        } catch (e: SecurityException) {
            isConnectingProxy = false
            Log.e(TAG, "Missing permission for getProfileProxy", e)
        }
    }

    fun refreshBondedDevices() {
        val btAdapter = adapter ?: return
        try {
            val bonded = btAdapter.bondedDevices
                .orEmpty()
                .filter { isHidHostCandidate(it) }
                .map { device ->
                    BtDeviceInfo(
                        address = device.address,
                        name = safeDeviceName(device),
                        isBonded = true
                    )
                }
                .sortedWith(
                    compareByDescending<BtDeviceInfo> { isLikelyEReader(it.name) }
                        .thenBy { it.name.lowercase() }
                )
            _state.update { it.copy(bondedDevices = bonded) }
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot read bonded devices without permission", e)
        }
    }

    fun connectByAddress(address: String) {
        val btAdapter = adapter ?: return
        val device = try {
            btAdapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return
        }
        if (device.bondState != BluetoothDevice.BOND_BONDED) {
            return
        }
        userDisconnected = false
        pendingConnectAddress = address
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        mainHandler.postDelayed(connectTimeoutRunnable, CONNECT_TIMEOUT_MS)
        val proxy = hidDeviceProxy
        if (proxy == null || !isAppRegistered) {
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Connecting(address, safeDeviceName(device))
                )
            }
            if (proxy == null) {
                connectProfileProxy()
            } else {
                registerRetryCount = 0
                registerSdpApp(proxy)
            }
            return
        }
        try {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            for (other in proxy.connectedDevices) {
                if (other.address != address) {
                    proxy.disconnect(other)
                } else {
                    syncConnectedDevice(other)
                    return
                }
            }
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Connecting(address, safeDeviceName(device))
                )
            }
            proxy.connect(device)
        } catch (e: Throwable) {
            Log.e(TAG, "Error connecting to $address", e)
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    statusMessage = "Connect failed"
                )
            }
        }
    }

    fun ensureConnected(preferredAddress: String?) {
        if (adapter?.isEnabled != true) return
        if (!isStarted) {
            start(autoConnectAddress = if (userDisconnected) null else preferredAddress)
            return
        }
        val proxy = hidDeviceProxy
        if (proxy == null) {
            connectProfileProxy()
        } else if (!isAppRegistered) {
            // Android 14+/16 rejects registerApp() if called before Activity is foreground;
            // retry cleanly now that the Activity is resumed in foreground.
            registerRetryCount = 0
            if (!userDisconnected && preferredAddress != null) {
                pendingConnectAddress = preferredAddress
            }
            registerSdpApp(proxy)
            return
        }
        if (userDisconnected || preferredAddress == null) return
        if (connectedDevice != null) return
        connectByAddress(preferredAddress)
    }

    fun disconnect() {
        userDisconnected = true
        pendingConnectAddress = null
        val proxy = hidDeviceProxy ?: return
        try {
            for (dev in proxy.connectedDevices) {
                proxy.disconnect(dev)
            }
            connectedDevice?.let { proxy.disconnect(it) }
        } catch (e: Throwable) {
            Log.w(TAG, "Error disconnecting", e)
        }
        connectedDevice = null
        _state.update { it.copy(connectionState = ConnectionState.Disconnected) }
    }

    fun startDiscovery() {
        val btAdapter = adapter ?: return
        try {
            discoveredMap.clear()
            _state.update { it.copy(discoveredDevices = emptyList()) }
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            btAdapter.startDiscovery()
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing BLUETOOTH_SCAN permission", e)
        }
    }

    fun stopDiscovery() {
        val btAdapter = adapter ?: return
        try {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
        }
    }

    fun pairDevice(address: String) {
        val btAdapter = adapter ?: return
        try {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            val device = btAdapter.getRemoteDevice(address)
            device.createBond()
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to createBond with $address", e)
        }
    }

    fun sendAction(action: HidKeyAction): Boolean {
        val proxy = hidDeviceProxy ?: return false
        val target = connectedDevice ?: return false
        sendExecutor.execute {
            try {
                when (action) {
                    is HidKeyAction.Keyboard -> {
                        val down = ByteArray(8).apply { this[2] = action.scanCode.toByte() }
                        val up = ByteArray(8)
                        System.arraycopy(down, 0, lastKeyboardReport, 0, 8)
                        proxy.sendReport(target, HidConstants.ID_KEYBOARD.toInt(), down)
                        Thread.sleep(KEY_HOLD_MS)
                        System.arraycopy(up, 0, lastKeyboardReport, 0, 8)
                        proxy.sendReport(target, HidConstants.ID_KEYBOARD.toInt(), up)
                    }

                    is HidKeyAction.Consumer -> {
                        val down = byteArrayOf(action.bitMask.toByte())
                        val up = byteArrayOf(0)
                        lastConsumerReport[0] = down[0]
                        proxy.sendReport(target, HidConstants.ID_CONSUMER.toInt(), down)
                        Thread.sleep(KEY_HOLD_MS)
                        lastConsumerReport[0] = 0
                        proxy.sendReport(target, HidConstants.ID_CONSUMER.toInt(), up)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed sending HID report $action", e)
            }
        }
        return true
    }

    private fun syncConnectedDevice(device: BluetoothDevice) {
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        connectedDevice = device
        pendingConnectAddress = null
        val name = safeDeviceName(device)
        _state.update {
            it.copy(connectionState = ConnectionState.Connected(device.address, name))
        }
        onDeviceConnectedCallback(device.address, name)
    }

    private fun isLikelyEReader(name: String): Boolean {
        val lower = name.lowercase()
        return EREADER_KEYWORDS.any { lower.contains(it) }
    }

    private fun isHidHostCandidate(device: BluetoothDevice): Boolean {
        val uuids = try {
            device.uuids
        } catch (_: SecurityException) {
            null
        }
        if (uuids != null) {
            for (uuid in uuids) {
                if (uuid == HID_DEVICE_UUID || uuid == HOGP_UUID) {
                    return false
                }
            }
        }
        return true
    }

    private fun safeDeviceName(device: BluetoothDevice): String {
        val name = try {
            device.name
        } catch (_: SecurityException) {
            null
        }
        return name?.takeIf { it.isNotBlank() } ?: device.address
    }

    @Suppress("DEPRECATION")
    private fun extractDevice(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    companion object {
        private const val TAG = "HidDeviceManager"
        private const val KEY_HOLD_MS = 35L
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private val EREADER_KEYWORDS = listOf(
            "boox", "onyx", "go7", "go 7", "palma", "leaf", "page", "note",
            "tab", "meebook", "bigme", "pocketbook", "kobo"
        )
        private val HID_DEVICE_UUID = ParcelUuid.fromString("00001124-0000-1000-8000-00805f9b34fb")
        private val HOGP_UUID = ParcelUuid.fromString("00001812-0000-1000-8000-00805f9b34fb")
    }
}
