package com.andykrd.booxturner.data

import android.content.Context
import android.content.SharedPreferences
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.KeyPreset
import com.andykrd.booxturner.shared.TapZoneLayout
import org.json.JSONObject

data class DeviceProfile(
    val address: String,
    val deviceName: String,
    val controlMode: ControlMode,
    val keyPreset: KeyPreset,
    val invertDirection: Boolean,
    val rotaryEnabled: Boolean,
    val tapZoneLayout: TapZoneLayout = TapZoneLayout.LEFT_RIGHT,
    val swapKeys: Boolean = false
)

object DeviceProfileCodec {
    private const val FIELD_ADDRESS = "address"
    private const val FIELD_DEVICE_NAME = "deviceName"
    private const val FIELD_CONTROL_MODE = "controlMode"
    private const val FIELD_KEY_PRESET = "keyPreset"
    private const val FIELD_SWAP_KEYS = "swapKeys"
    private const val FIELD_INVERT_DIRECTION = "invertDirection"
    private const val FIELD_ROTARY_ENABLED = "rotaryEnabled"
    private const val FIELD_TAP_ZONE_LAYOUT = "tapZoneLayout"

    fun encodeMap(profiles: Map<String, DeviceProfile>): String {
        val root = JSONObject()
        for ((key, profile) in profiles) {
            val mapKey = key.ifBlank { profile.address }
            if (mapKey.isBlank()) continue
            val item = JSONObject().apply {
                put(FIELD_ADDRESS, profile.address.ifBlank { mapKey })
                put(FIELD_DEVICE_NAME, profile.deviceName)
                put(FIELD_CONTROL_MODE, profile.controlMode.name)
                put(FIELD_KEY_PRESET, profile.keyPreset.name)
                put(FIELD_SWAP_KEYS, profile.swapKeys)
                put(FIELD_INVERT_DIRECTION, profile.invertDirection)
                put(FIELD_ROTARY_ENABLED, profile.rotaryEnabled)
                put(FIELD_TAP_ZONE_LAYOUT, profile.tapZoneLayout.name)
            }
            root.put(mapKey, item)
        }
        return root.toString()
    }

    fun decodeMap(json: String?): Map<String, DeviceProfile> {
        if (json.isNullOrBlank()) return emptyMap()
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            return emptyMap()
        }

        val result = LinkedHashMap<String, DeviceProfile>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = root.optJSONObject(key) ?: continue
            val address = item.optString(FIELD_ADDRESS, key).ifBlank { key }
            if (address.isBlank()) continue

            val deviceName = item.optString(FIELD_DEVICE_NAME, address)
            val controlModeName = item.optString(FIELD_CONTROL_MODE, "")
            val keyPresetName = item.optString(FIELD_KEY_PRESET, "")
            val tapZoneLayoutName = item.optString(FIELD_TAP_ZONE_LAYOUT, "")

            val profile = DeviceProfile(
                address = address,
                deviceName = deviceName,
                controlMode = ControlMode.entries.firstOrNull { it.name == controlModeName }
                    ?: ControlMode.SWIPES,
                keyPreset = KeyPreset.entries.firstOrNull { it.name == keyPresetName }
                    ?: KeyPreset.VOLUME,
                invertDirection = item.optBoolean(FIELD_INVERT_DIRECTION, false),
                rotaryEnabled = item.optBoolean(FIELD_ROTARY_ENABLED, true),
                tapZoneLayout = TapZoneLayout.entries.firstOrNull { it.name == tapZoneLayoutName }
                    ?: TapZoneLayout.LEFT_RIGHT,
                swapKeys = item.optBoolean(FIELD_SWAP_KEYS, false)
            )
            result[address] = profile
        }
        return result
    }
}

class DeviceProfileStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getProfile(address: String): DeviceProfile? {
        if (address.isBlank()) return null
        return loadMap()[address]
    }

    @Synchronized
    fun saveProfile(profile: DeviceProfile) {
        if (profile.address.isBlank()) return
        val updated = LinkedHashMap(loadMap())
        updated[profile.address] = profile
        persistMap(updated)
    }

    @Synchronized
    fun getAllProfiles(): List<DeviceProfile> = loadMap().values.toList()

    @Synchronized
    fun removeProfile(address: String) {
        if (address.isBlank()) return
        val updated = LinkedHashMap(loadMap())
        if (updated.remove(address) != null) {
            persistMap(updated)
        }
    }

    private fun loadMap(): Map<String, DeviceProfile> =
        DeviceProfileCodec.decodeMap(prefs.getString(KEY_PROFILES_JSON, null))

    private fun persistMap(profiles: Map<String, DeviceProfile>) {
        prefs.edit()
            .putString(KEY_PROFILES_JSON, DeviceProfileCodec.encodeMap(profiles))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "boox_turner_profiles"
        private const val KEY_PROFILES_JSON = "profiles_json"
    }
}
