package com.andykrd.booxturner.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenRotationTest {

    @Test
    fun cyclesClockwiseThroughAllFourOrientations() {
        assertEquals(ScreenRotation.DEG_90, ScreenRotation.DEG_0.next())
        assertEquals(ScreenRotation.DEG_180, ScreenRotation.DEG_90.next())
        assertEquals(ScreenRotation.DEG_270, ScreenRotation.DEG_180.next())
        assertEquals(ScreenRotation.DEG_0, ScreenRotation.DEG_270.next())
    }

    @Test
    fun advancesVisualAngleMonotonicallyClockwiseAcrossWrapAround() {
        var visual = ScreenRotation.DEG_0.degrees
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_90)
        assertEquals(90f, visual, 0.001f)

        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_180)
        assertEquals(180f, visual, 0.001f)

        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_270)
        assertEquals(270f, visual, 0.001f)

        // 270° -> 0° must step +90° to 360° instead of spinning backwards to 0°
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_0)
        assertEquals(360f, visual, 0.001f)

        // Repeating the same rotation adds 0°
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_0)
        assertEquals(360f, visual, 0.001f)

        // Next tap steps to 450°
        visual = ScreenRotation.nextClockwiseVisualDegrees(visual, ScreenRotation.DEG_90)
        assertEquals(450f, visual, 0.001f)
    }
}
