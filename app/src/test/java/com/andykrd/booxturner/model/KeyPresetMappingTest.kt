package com.andykrd.booxturner.model

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyPresetMappingTest {

    @Test
    fun volumePresetMapsNextToVolumeDownAndPreviousToVolumeUp() {
        assertEquals(
            HidKeyAction.Consumer(HidScanCodes.CONSUMER_VOLUME_DOWN_MASK),
            resolvePageAction(PageDirection.NEXT, KeyPreset.VOLUME, inverted = false)
        )
        assertEquals(
            HidKeyAction.Consumer(HidScanCodes.CONSUMER_VOLUME_UP_MASK),
            resolvePageAction(PageDirection.PREVIOUS, KeyPreset.VOLUME, inverted = false)
        )
    }

    @Test
    fun invertedDirectionSwapsNextAndPrevious() {
        assertEquals(
            HidKeyAction.Consumer(HidScanCodes.CONSUMER_VOLUME_UP_MASK),
            resolvePageAction(PageDirection.NEXT, KeyPreset.VOLUME, inverted = true)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_PAGE_UP),
            resolvePageAction(PageDirection.NEXT, KeyPreset.PAGE, inverted = true)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_LEFT),
            resolvePageAction(PageDirection.NEXT, KeyPreset.ARROWS_LR, inverted = true)
        )
    }

    @Test
    fun pageAndArrowPresetsReturnExpectedUsbHidScanCodes() {
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_PAGE_DOWN),
            resolvePageAction(PageDirection.NEXT, KeyPreset.PAGE)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_PAGE_UP),
            resolvePageAction(PageDirection.PREVIOUS, KeyPreset.PAGE)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_RIGHT),
            resolvePageAction(PageDirection.NEXT, KeyPreset.ARROWS_LR)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_LEFT),
            resolvePageAction(PageDirection.PREVIOUS, KeyPreset.ARROWS_LR)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_DOWN),
            resolvePageAction(PageDirection.NEXT, KeyPreset.ARROWS_UD)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_UP),
            resolvePageAction(PageDirection.PREVIOUS, KeyPreset.ARROWS_UD)
        )
    }

    @Test
    fun controlModeAndPresetCycleWrapCleanly() {
        assertEquals(ControlMode.TAPS, ControlMode.SWIPES.next())
        assertEquals(ControlMode.BOTH, ControlMode.TAPS.next())
        assertEquals(ControlMode.BUTTONS_ONLY, ControlMode.BOTH.next())
        assertEquals(ControlMode.SWIPES, ControlMode.BUTTONS_ONLY.next())

        assertEquals(KeyPreset.PAGE, KeyPreset.VOLUME.next())
        assertEquals(KeyPreset.SPACE, KeyPreset.ARROWS_UD.next())
        assertEquals(KeyPreset.VOLUME, KeyPreset.SPACE.next())
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_SPACE),
            resolvePageAction(PageDirection.NEXT, KeyPreset.SPACE)
        )
        assertEquals(
            HidKeyAction.Keyboard(HidScanCodes.KEY_BACKSPACE),
            resolvePageAction(PageDirection.PREVIOUS, KeyPreset.SPACE)
        )
    }

    @Test
    fun keyPresetLabelReflectsSwappedState() {
        assertEquals("Volume (Dn/Up)", KeyPreset.VOLUME.labelFor(false))
        assertEquals("Volume (Up/Dn)", KeyPreset.VOLUME.labelFor(true))
        assertEquals("Page (Dn/Up)", KeyPreset.PAGE.labelFor(false))
        assertEquals("Page (Up/Dn)", KeyPreset.PAGE.labelFor(true))
        assertEquals("Arrows (→/←)", KeyPreset.ARROWS_LR.labelFor(false))
        assertEquals("Arrows (←/→)", KeyPreset.ARROWS_LR.labelFor(true))
    }
}
