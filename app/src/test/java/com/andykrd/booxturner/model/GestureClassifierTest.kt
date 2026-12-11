package com.andykrd.booxturner.model

import com.andykrd.booxturner.shared.TapZoneLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureClassifierTest {

    @Test
    fun ignoresSmallJitterBelowThreshold() {
        assertNull(GestureClassifier.classifySwipe(dx = 15f, dy = -20f, thresholdPx = 60f))
        assertNull(GestureClassifier.classifySwipe(dx = -59.9f, dy = 59.9f, thresholdPx = 60f))
    }

    @Test
    fun classifiesHorizontalAndVerticalSwipes() {
        // Default (inverted = false): swipe RIGHT (dx > 0) -> NEXT, swipe LEFT (dx < 0) -> PREVIOUS
        assertEquals(PageDirection.NEXT, GestureClassifier.classifySwipe(80f, -15f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifySwipe(-80f, 10f, 60f))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifySwipe(10f, -90f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifySwipe(-5f, 90f, 60f))

        // Inverted = true swaps horizontal direction
        assertEquals(PageDirection.NEXT, GestureClassifier.classifySwipe(-80f, 10f, 60f, inverted = true))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifySwipe(80f, -15f, 60f, inverted = true))
    }

    @Test
    fun classifiesAsymmetricAndOneHandTapZones() {
        val width = 480f
        // Right-hand (32% Prev | 68% Next)
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(50f, width, layout = TapZoneLayout.LEFT_RIGHT))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(150f, width, layout = TapZoneLayout.LEFT_RIGHT))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(160f, width, layout = TapZoneLayout.LEFT_RIGHT))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(400f, width, layout = TapZoneLayout.LEFT_RIGHT))

        // Left-hand mirror (68% Next | 32% Prev)
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(50f, width, layout = TapZoneLayout.RIGHT_LEFT))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(320f, width, layout = TapZoneLayout.RIGHT_LEFT))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(340f, width, layout = TapZoneLayout.RIGHT_LEFT))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(450f, width, layout = TapZoneLayout.RIGHT_LEFT))

        // All-Next safe layout: tap anywhere -> NEXT
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(10f, width, layout = TapZoneLayout.ALL_NEXT))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(240f, width, layout = TapZoneLayout.ALL_NEXT))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(470f, width, layout = TapZoneLayout.ALL_NEXT))

        // Quick layout cycle loops cleanly across the 3 core one-hand layouts
        assertEquals(TapZoneLayout.LEFT_RIGHT, TapZoneLayout.ALL_NEXT.nextQuickLayout())
        assertEquals(TapZoneLayout.RIGHT_LEFT, TapZoneLayout.LEFT_RIGHT.nextQuickLayout())
        assertEquals(TapZoneLayout.ALL_NEXT, TapZoneLayout.RIGHT_LEFT.nextQuickLayout())
    }

    @Test
    fun rotaryAccumulatorFiresAfterThresholdAndRespectsCooldown() {
        val acc = RotaryStepAccumulator(thresholdPx = 48f, cooldownMs = 200L)

        // Small steps accumulate until crossing threshold
        assertNull(acc.onScroll(24f, nowMs = 1000L))
        assertEquals(PageDirection.NEXT, acc.onScroll(28f, nowMs = 1050L))

        // Within cooldown: ignored
        assertNull(acc.onScroll(60f, nowMs = 1150L))

        // After cooldown, negative scroll fires PREVIOUS
        assertEquals(PageDirection.PREVIOUS, acc.onScroll(-50f, nowMs = 1300L))

        // Mid-detent direction reversal resets partial positive delta
        assertNull(acc.onScroll(30f, nowMs = 1600L))
        assertNull(acc.onScroll(-30f, nowMs = 1620L))
        assertEquals(PageDirection.PREVIOUS, acc.onScroll(-20f, nowMs = 1640L))

        // Clockwise Watch 7 raw bezel delta (negative verticalScrollPixels) maps to NEXT by default
        assertEquals(50f, GestureClassifier.effectiveRotaryDelta(-50f, inverted = false), 0.001f)
        assertEquals(-50f, GestureClassifier.effectiveRotaryDelta(50f, inverted = false), 0.001f)
        assertEquals(-50f, GestureClassifier.effectiveRotaryDelta(-50f, inverted = true), 0.001f)
        assertEquals(50f, GestureClassifier.effectiveRotaryDelta(50f, inverted = true), 0.001f)
    }

    @Test
    fun zenModeSeparatesHorizontalPageTurnsFromBottomEdgeHudSwipes() {
        // Default: RIGHT -> NEXT, LEFT -> PREVIOUS
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyHorizontalSwipe(80f, -15f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyHorizontalSwipe(-80f, 15f, 60f))
        // Inverted: LEFT -> NEXT, RIGHT -> PREVIOUS
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyHorizontalSwipe(-80f, 15f, 60f, inverted = true))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyHorizontalSwipe(80f, -15f, 60f, inverted = true))
        assertNull(GestureClassifier.classifyHorizontalSwipe(10f, -90f, 60f))

        // Reveal HUD only on upward swipe starting in the bottom 40% (y >= 60% of 480 = 288)
        assertTrue(GestureClassifier.isRevealHudSwipe(10f, -80f, 60f, startY = 400f, heightPx = 480f))
        assertFalse(GestureClassifier.isRevealHudSwipe(10f, -80f, 60f, startY = 200f, heightPx = 480f))
        assertFalse(GestureClassifier.isRevealHudSwipe(-80f, -20f, 60f, startY = 400f, heightPx = 480f))
        assertFalse(GestureClassifier.isRevealHudSwipe(10f, 80f, 60f, startY = 400f, heightPx = 480f))

        // Dismiss HUD on downward swipe
        assertTrue(GestureClassifier.isHideHudSwipe(-5f, 80f, 60f))
        assertFalse(GestureClassifier.isHideHudSwipe(80f, 10f, 60f))
    }

    @Test
    fun hudOverlayLocksPageTurnsOnlyWhenAutoHideEnabledAndHudVisible() {
        org.junit.Assert.assertTrue(
            GestureClassifier.isHudOverlayLockingPageTurns(autoHideHud = true, hudVisible = true)
        )
        org.junit.Assert.assertFalse(
            GestureClassifier.isHudOverlayLockingPageTurns(autoHideHud = true, hudVisible = false)
        )
        org.junit.Assert.assertFalse(
            GestureClassifier.isHudOverlayLockingPageTurns(autoHideHud = false, hudVisible = true)
        )
        org.junit.Assert.assertFalse(
            GestureClassifier.isHudOverlayLockingPageTurns(autoHideHud = false, hudVisible = false)
        )
    }

    @Test
    fun controlModeAndBackButtonModeCycleCleanly() {
        assertEquals(ControlMode.TAPS, ControlMode.SWIPES.next())
        assertEquals(ControlMode.BOTH, ControlMode.TAPS.next())
        assertEquals(ControlMode.BUTTONS_ONLY, ControlMode.BOTH.next())
        assertEquals(ControlMode.SWIPES, ControlMode.BUTTONS_ONLY.next())

        assertEquals(BackButtonMode.NEXT_ONLY, BackButtonMode.OFF.next())
        assertEquals(BackButtonMode.SINGLE_NEXT_DOUBLE_PREV, BackButtonMode.NEXT_ONLY.next())
        assertEquals(BackButtonMode.OFF, BackButtonMode.SINGLE_NEXT_DOUBLE_PREV.next())
    }

    @Test
    fun restingFingerLiftCountsAsTapEvenWithSlowMicroDrift() {
        // Quick tap within 30dp slop
        assertTrue(GestureClassifier.isTapRelease(maxDragDistPx = 18f, tapSlopPx = 64f, holdDurationMs = 90L))
        // Quick aborted drag beyond slop is ignored
        assertFalse(GestureClassifier.isTapRelease(maxDragDistPx = 72f, tapSlopPx = 64f, holdDurationMs = 150L))
        // Long resting hold (20s) with 43px natural breathing drift still fires tap cleanly on lift
        assertTrue(GestureClassifier.isTapRelease(maxDragDistPx = 43f, tapSlopPx = 38f, holdDurationMs = 20_000L))
        assertTrue(GestureClassifier.isTapRelease(maxDragDistPx = 70f, tapSlopPx = 64f, holdDurationMs = 500L))

        // Swipes only fire shortly after touch-down, not after resting on hold
        assertTrue(GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs = 120L))
        assertTrue(GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs = 650L))
        assertFalse(GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs = 651L))
        assertFalse(GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs = 8_000L))
    }

    @Test
    fun stealthBlackoutDefaultsOffAndCustomSkinsCycleCleanly() {
        assertFalse(TurnerSettings().stealthBlackout)

        assertEquals(ReaderBackground.EINK_ZEN, ReaderBackground.ALBUM_ART.next())
        assertEquals(ReaderBackground.CYBER_NEON, ReaderBackground.EINK_ZEN.next())
        assertEquals(ReaderBackground.RETRO_TERMINAL, ReaderBackground.CYBER_NEON.next())
        assertEquals(ReaderBackground.ASTRAL_COMPASS, ReaderBackground.RETRO_TERMINAL.next())
        assertEquals(ReaderBackground.LIQUID_MERCURY, ReaderBackground.ASTRAL_COMPASS.next())
        assertEquals(ReaderBackground.NIGHT_EMBER, ReaderBackground.LIQUID_MERCURY.next())
        assertEquals(ReaderBackground.CHRONO_BRASS, ReaderBackground.NIGHT_EMBER.next())
        assertEquals(ReaderBackground.SOLAR_ECLIPSE, ReaderBackground.CHRONO_BRASS.next())
        assertEquals(ReaderBackground.SIMPLE, ReaderBackground.SOLAR_ECLIPSE.next())
        assertEquals(ReaderBackground.AMOLED_BLACK, ReaderBackground.SIMPLE.next())
        assertEquals(ReaderBackground.ALBUM_ART, ReaderBackground.AMOLED_BLACK.next())

        assertEquals(SimpleThemeColor.WARM, SimpleThemeColor.AURORA.next())
        assertEquals(SimpleThemeColor.EMERALD, SimpleThemeColor.WARM.next())
        assertEquals(SimpleThemeColor.VIOLET, SimpleThemeColor.EMERALD.next())
        assertEquals(SimpleThemeColor.AURORA, SimpleThemeColor.VIOLET.next())
    }
}
