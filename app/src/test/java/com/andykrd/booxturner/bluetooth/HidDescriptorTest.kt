package com.andykrd.booxturner.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HidDescriptorTest {

    @Test
    fun reportDescriptorHasBalancedCollectionsAndRequiredReports() {
        val desc = HidConstants.REPORT_DESCRIPTOR

        var openCollections = 0
        var closeCollections = 0
        var hasKeyboardReportId = false
        var hasConsumerReportId = false
        var hasVolumeUpUsage = false
        var hasVolumeDownUsage = false

        var i = 0
        while (i < desc.size) {
            val b = desc[i].toInt() and 0xFF
            when (b) {
                0xA1 -> {
                    openCollections++
                    i += 2
                    continue
                }
                0xC0 -> {
                    closeCollections++
                    i += 1
                    continue
                }
                0x85 -> {
                    val id = desc[i + 1]
                    if (id == HidConstants.ID_KEYBOARD) hasKeyboardReportId = true
                    if (id == HidConstants.ID_CONSUMER) hasConsumerReportId = true
                    i += 2
                    continue
                }
                0x09 -> {
                    val usage = desc[i + 1].toInt() and 0xFF
                    if (usage == 0xE9) hasVolumeUpUsage = true
                    if (usage == 0xEA) hasVolumeDownUsage = true
                    i += 2
                    continue
                }
            }
            i += 1
        }

        assertEquals("HID descriptor collections must balance", openCollections, closeCollections)
        assertEquals("Expected Keyboard + Consumer top-level collections", 2, openCollections)
        assertTrue("Missing Keyboard Report ID", hasKeyboardReportId)
        assertTrue("Missing Consumer Report ID", hasConsumerReportId)
        assertTrue("Missing Volume Increment (0xE9) usage", hasVolumeUpUsage)
        assertTrue("Missing Volume Decrement (0xEA) usage", hasVolumeDownUsage)
    }
}
