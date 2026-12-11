package com.andykrd.booxturner.data

import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.KeyPreset
import com.andykrd.booxturner.shared.TapZoneLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileStoreTest {

    @Test
    fun roundTripsMultipleDeviceProfiles() {
        val go7 = DeviceProfile(
            address = "AA:BB:CC:DD:EE:01",
            deviceName = "Go7",
            controlMode = ControlMode.SWIPES,
            keyPreset = KeyPreset.VOLUME,
            invertDirection = false,
            rotaryEnabled = true,
            tapZoneLayout = TapZoneLayout.LEFT_RIGHT,
            swapKeys = true
        )
        val macBook = DeviceProfile(
            address = "11:22:33:44:55:66",
            deviceName = "MacBook",
            controlMode = ControlMode.BOTH,
            keyPreset = KeyPreset.ARROWS_LR,
            invertDirection = true,
            rotaryEnabled = false,
            tapZoneLayout = TapZoneLayout.TOP_BOTTOM,
            swapKeys = false
        )

        val encoded = DeviceProfileCodec.encodeMap(
            mapOf(
                go7.address to go7,
                macBook.address to macBook
            )
        )
        val decoded = DeviceProfileCodec.decodeMap(encoded)

        assertEquals(2, decoded.size)
        assertEquals(go7, decoded[go7.address])
        assertEquals(macBook, decoded[macBook.address])
    }

    @Test
    fun fallsBackGracefullyOnUnknownEnumValuesAndMissingOptionalFields() {
        val json = """
            {
              "AA:BB:CC:DD:EE:01": {
                "address": "AA:BB:CC:DD:EE:01",
                "deviceName": "Go7",
                "controlMode": "UNKNOWN_MODE",
                "keyPreset": "LEGACY_PRESET",
                "invertDirection": true,
                "rotaryEnabled": false,
                "tapZoneLayout": "DIAGONAL"
              },
              "11:22:33:44:55:66": {
                "deviceName": "Kindle"
              }
            }
        """.trimIndent()

        val decoded = DeviceProfileCodec.decodeMap(json)

        assertEquals(2, decoded.size)
        val go7 = decoded.getValue("AA:BB:CC:DD:EE:01")
        assertEquals("Go7", go7.deviceName)
        assertEquals(ControlMode.SWIPES, go7.controlMode)
        assertEquals(KeyPreset.VOLUME, go7.keyPreset)
        assertTrue(go7.invertDirection)
        assertFalse(go7.rotaryEnabled)
        assertEquals(TapZoneLayout.LEFT_RIGHT, go7.tapZoneLayout)
        assertFalse(go7.swapKeys)

        val kindle = decoded.getValue("11:22:33:44:55:66")
        assertEquals("11:22:33:44:55:66", kindle.address)
        assertEquals("Kindle", kindle.deviceName)
        assertEquals(ControlMode.SWIPES, kindle.controlMode)
        assertEquals(KeyPreset.VOLUME, kindle.keyPreset)
        assertFalse(kindle.invertDirection)
        assertTrue(kindle.rotaryEnabled)
        assertEquals(TapZoneLayout.LEFT_RIGHT, kindle.tapZoneLayout)
        assertFalse(kindle.swapKeys)
    }

    @Test
    fun handlesNullEmptyAndCorruptJsonSafely() {
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap(null))
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap(""))
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap("   "))
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap("{corrupt json"))
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap("[1, 2, 3]"))

        val emptyEncoded = DeviceProfileCodec.encodeMap(emptyMap())
        assertEquals(emptyMap<String, DeviceProfile>(), DeviceProfileCodec.decodeMap(emptyEncoded))
    }

    @Test
    fun skipsCorruptEntriesWhilePreservingValidProfiles() {
        val json = """
            {
              "corrupt_entry": "not-an-object",
              "AA:BB:CC:DD:EE:01": {
                "address": "AA:BB:CC:DD:EE:01",
                "deviceName": "Go7",
                "controlMode": "TAPS",
                "keyPreset": "PAGE",
                "invertDirection": false,
                "rotaryEnabled": true,
                "tapZoneLayout": "TOP_BOTTOM"
              }
            }
        """.trimIndent()

        val decoded = DeviceProfileCodec.decodeMap(json)

        assertEquals(1, decoded.size)
        assertEquals(
            DeviceProfile(
                address = "AA:BB:CC:DD:EE:01",
                deviceName = "Go7",
                controlMode = ControlMode.TAPS,
                keyPreset = KeyPreset.PAGE,
                invertDirection = false,
                rotaryEnabled = true,
                tapZoneLayout = TapZoneLayout.TOP_BOTTOM
            ),
            decoded["AA:BB:CC:DD:EE:01"]
        )
    }
}
