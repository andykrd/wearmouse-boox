package com.andykrd.booxturner.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenRotationTest {

    @Test
    fun togglesBetweenNormalAndFlippedOrientations() {
        assertEquals(ScreenRotation.DEG_180, ScreenRotation.DEG_0.next())
        assertEquals(ScreenRotation.DEG_0, ScreenRotation.DEG_180.next())
    }

    @Test
    fun advancesVisualAngleMonotonicallyClockwiseAcrossWrapAround() {
        var visual = ScreenRotation.DEG_0.degrees
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_180)
        assertEquals(180f, visual, 0.001f)

        // 180° -> 0° steps +180° to 360° instead of snapping backwards
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_0)
        assertEquals(360f, visual, 0.001f)

        // Repeating the same rotation adds 0°
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_0)
        assertEquals(360f, visual, 0.001f)

        // Next flip steps to 540°
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_180)
        assertEquals(540f, visual, 0.001f)
    }
}
