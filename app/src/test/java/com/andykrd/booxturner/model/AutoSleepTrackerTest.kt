package com.andykrd.booxturner.model

import com.andykrd.booxturner.shared.AutoSleepTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSleepTrackerTest {

    @Test
    fun offTimeoutNeverTimesOutAndReturnsMaxRemaining() {
        val tracker = AutoSleepTracker(initialActivityMs = 1_000L)

        assertFalse(tracker.isTimedOut(nowMs = 1_000L, timeout = AutoSleepTimeout.OFF))
        assertFalse(tracker.isTimedOut(nowMs = 86_400_000L, timeout = AutoSleepTimeout.OFF))
        assertEquals(Long.MAX_VALUE, tracker.remainingMs(nowMs = 86_400_000L, timeout = AutoSleepTimeout.OFF))
    }

    @Test
    fun fiveMinuteTimeoutRespectsBeforeAtAndAfterBoundary() {
        val startMs = 10_000L
        val durationMs = AutoSleepTimeout.MIN_5.durationMs
        val tracker = AutoSleepTracker(initialActivityMs = startMs)

        // Before boundary
        assertFalse(tracker.isTimedOut(nowMs = startMs + durationMs - 1L, timeout = AutoSleepTimeout.MIN_5))
        assertEquals(1L, tracker.remainingMs(nowMs = startMs + durationMs - 1L, timeout = AutoSleepTimeout.MIN_5))

        // At exact boundary
        assertTrue(tracker.isTimedOut(nowMs = startMs + durationMs, timeout = AutoSleepTimeout.MIN_5))
        assertEquals(0L, tracker.remainingMs(nowMs = startMs + durationMs, timeout = AutoSleepTimeout.MIN_5))

        // After boundary
        assertTrue(tracker.isTimedOut(nowMs = startMs + durationMs + 60_000L, timeout = AutoSleepTimeout.MIN_5))
        assertEquals(0L, tracker.remainingMs(nowMs = startMs + durationMs + 60_000L, timeout = AutoSleepTimeout.MIN_5))
    }

    @Test
    fun recordActivityResetsTimeoutWindow() {
        val durationMs = AutoSleepTimeout.MIN_5.durationMs
        val tracker = AutoSleepTracker(initialActivityMs = 0L)

        assertTrue(tracker.isTimedOut(nowMs = durationMs + 5_000L, timeout = AutoSleepTimeout.MIN_5))

        val resetTimeMs = durationMs + 5_000L
        tracker.recordActivity(resetTimeMs)

        assertFalse(tracker.isTimedOut(nowMs = resetTimeMs, timeout = AutoSleepTimeout.MIN_5))
        assertEquals(durationMs, tracker.remainingMs(nowMs = resetTimeMs, timeout = AutoSleepTimeout.MIN_5))
        assertFalse(tracker.isTimedOut(nowMs = resetTimeMs + durationMs - 1_000L, timeout = AutoSleepTimeout.MIN_5))
        assertEquals(1_000L, tracker.remainingMs(nowMs = resetTimeMs + durationMs - 1_000L, timeout = AutoSleepTimeout.MIN_5))
        assertTrue(tracker.isTimedOut(nowMs = resetTimeMs + durationMs, timeout = AutoSleepTimeout.MIN_5))
    }

    @Test
    fun shouldKeepScreenOnEvaluatesAllFlagAndTimeoutCombinations() {
        val startMs = 5_000L
        val durationMs = AutoSleepTimeout.MIN_5.durationMs
        val tracker = AutoSleepTracker(initialActivityMs = startMs)

        // Not on reader screen -> never keep on
        assertFalse(
            tracker.shouldKeepScreenOn(
                isReaderScreen = false,
                keepScreenOnSetting = true,
                timeout = AutoSleepTimeout.OFF,
                nowMs = startMs
            )
        )

        // Setting disabled -> never keep on
        assertFalse(
            tracker.shouldKeepScreenOn(
                isReaderScreen = true,
                keepScreenOnSetting = false,
                timeout = AutoSleepTimeout.OFF,
                nowMs = startMs
            )
        )

        // Reader + setting on + OFF -> always keep on
        assertTrue(
            tracker.shouldKeepScreenOn(
                isReaderScreen = true,
                keepScreenOnSetting = true,
                timeout = AutoSleepTimeout.OFF,
                nowMs = startMs + durationMs * 10
            )
        )

        // Reader + setting on + MIN_5 before timeout -> keep on
        assertTrue(
            tracker.shouldKeepScreenOn(
                isReaderScreen = true,
                keepScreenOnSetting = true,
                timeout = AutoSleepTimeout.MIN_5,
                nowMs = startMs + durationMs - 1L
            )
        )

        // Reader + setting on + MIN_5 at/after timeout -> allow sleep
        assertFalse(
            tracker.shouldKeepScreenOn(
                isReaderScreen = true,
                keepScreenOnSetting = true,
                timeout = AutoSleepTimeout.MIN_5,
                nowMs = startMs + durationMs
            )
        )

        // Activity wakes screen-on guard back up
        tracker.recordActivity(startMs + durationMs + 100L)
        assertTrue(
            tracker.shouldKeepScreenOn(
                isReaderScreen = true,
                keepScreenOnSetting = true,
                timeout = AutoSleepTimeout.MIN_5,
                nowMs = startMs + durationMs + 200L
            )
        )
    }

    @Test
    fun handlesTimestampEarlierThanLastActivitySafely() {
        val tracker = AutoSleepTracker(initialActivityMs = 50_000L)

        assertFalse(tracker.isTimedOut(nowMs = 40_000L, timeout = AutoSleepTimeout.MIN_15))
        assertEquals(
            AutoSleepTimeout.MIN_15.durationMs,
            tracker.remainingMs(nowMs = 40_000L, timeout = AutoSleepTimeout.MIN_15)
        )
    }
}
