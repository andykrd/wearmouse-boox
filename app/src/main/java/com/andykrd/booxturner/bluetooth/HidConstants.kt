package com.andykrd.booxturner.bluetooth

import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings

object HidConstants {
    const val ID_KEYBOARD: Byte = 1
    const val ID_CONSUMER: Byte = 3

    val REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
        // Report ID 1: Standard 8-byte USB Keyboard (covers PageUp 0x4B, PageDown 0x4E, Arrows 0x4F..0x52)
        0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(), // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(), // Collection (Application)
        0x85.toByte(), ID_KEYBOARD,   //   Report ID (1)
        0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
        0x19.toByte(), 0xE0.toByte(), //   Usage Minimum (224)
        0x29.toByte(), 0xE7.toByte(), //   Usage Maximum (231)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(), //   Report Size (1)
        0x95.toByte(), 0x08.toByte(), //   Report Count (8)
        0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute) ; Modifier byte
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x81.toByte(), 0x01.toByte(), //   Input (Constant)                 ; Reserved byte
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x95.toByte(), 0x06.toByte(), //   Report Count (6)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(), //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
        0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(), //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)              ; 6 key codes
        0xC0.toByte(),                // End Collection

        // Report ID 2: 1-byte Consumer Control (Bit 0 = Volume Up 0xE9, Bit 1 = Volume Down 0xEA)
        0x05.toByte(), 0x0C.toByte(), // Usage Page (Consumer)
        0x09.toByte(), 0x01.toByte(), // Usage (Consumer Control)
        0xA1.toByte(), 0x01.toByte(), // Collection (Application)
        0x85.toByte(), ID_CONSUMER,   //   Report ID (2)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(), //   Report Size (1)
        0x95.toByte(), 0x02.toByte(), //   Report Count (2)
        0x09.toByte(), 0xE9.toByte(), //   Usage (Volume Increment)
        0x09.toByte(), 0xEA.toByte(), //   Usage (Volume Decrement)
        0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute)
        0x75.toByte(), 0x06.toByte(), //   Report Size (6)
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x81.toByte(), 0x01.toByte(), //   Input (Constant)                 ; 6-bit padding
        0xC0.toByte(),                // End Collection
    )

    private const val SDP_NAME = "Boox Turner"
    private const val SDP_DESCRIPTION = "Wear OS E-Reader Remote"
    private const val SDP_PROVIDER = "BooxTurner"
    private const val QOS_TOKEN_RATE = 800
    private const val QOS_TOKEN_BUCKET_SIZE = 9
    private const val QOS_PEAK_BANDWIDTH = 0
    private const val QOS_LATENCY = 11250

    fun createSdpSettings(): BluetoothHidDeviceAppSdpSettings =
        BluetoothHidDeviceAppSdpSettings(
            SDP_NAME,
            SDP_DESCRIPTION,
            SDP_PROVIDER,
            BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            REPORT_DESCRIPTOR
        )

    fun createQosSettings(): BluetoothHidDeviceAppQosSettings =
        BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            QOS_TOKEN_RATE,
            QOS_TOKEN_BUCKET_SIZE,
            QOS_PEAK_BANDWIDTH,
            QOS_LATENCY,
            BluetoothHidDeviceAppQosSettings.MAX
        )
}
