package com.andykrd.booxturner.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GestureClassifierTest {

    @Test
    fun ignoresSmallJitterBelowThreshold() {
        assertNull(GestureClassifier.classifySwipe(dx = 15f, dy = -20f, thresholdPx = 60f))
        assertNull(GestureClassifier.classifySwipe(dx = -59.9f, dy = 59.9f, thresholdPx = 60f))
    }

    @Test
    fun classifiesHorizontalAndVerticalSwipes() {
        assertEquals(PageDirection.NEXT, GestureClassifier.classifySwipe(-80f, 10f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifySwipe(80f, -15f, 60f))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifySwipe(10f, -90f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifySwipe(-5f, 90f, 60f))
    }

    @Test
    fun classifiesAsymmetricTapZones() {
        val width = 480f
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(50f, width))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyTapZone(150f, width))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(160f, width))
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyTapZone(400f, width))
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
    }

    @Test
    fun zenModeSeparatesHorizontalPageTurnsFromVerticalHudSwipes() {
        assertEquals(PageDirection.NEXT, GestureClassifier.classifyHorizontalSwipe(-80f, 15f, 60f))
        assertEquals(PageDirection.PREVIOUS, GestureClassifier.classifyHorizontalSwipe(80f, -15f, 60f))
        assertNull(GestureClassifier.classifyHorizontalSwipe(10f, -90f, 60f))

        org.junit.Assert.assertTrue(GestureClassifier.isRevealHudSwipe(10f, -80f, 60f))
        org.junit.Assert.assertFalse(GestureClassifier.isRevealHudSwipe(-80f, -20f, 60f))
        org.junit.Assert.assertTrue(GestureClassifier.isVerticalHudRevealSwipe(10f, -80f, 60f))
        org.junit.Assert.assertTrue(GestureClassifier.isVerticalHudRevealSwipe(-5f, 80f, 60f))
        org.junit.Assert.assertFalse(GestureClassifier.isVerticalHudRevealSwipe(80f, 10f, 60f))
        org.junit.Assert.assertTrue(GestureClassifier.isHideHudSwipe(-5f, 80f, 60f))
        org.junit.Assert.assertFalse(GestureClassifier.isHideHudSwipe(80f, 10f, 60f))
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
}
