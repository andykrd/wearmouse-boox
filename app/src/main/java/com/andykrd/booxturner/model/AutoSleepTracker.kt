package com.andykrd.booxturner.model

import com.andykrd.booxturner.shared.AutoSleepTimeout

class AutoSleepTracker(initialActivityMs: Long = 0L) {
    private var lastActivityMs: Long = initialActivityMs

    fun recordActivity(nowMs: Long) {
        lastActivityMs = nowMs
    }

    fun isTimedOut(nowMs: Long, timeout: AutoSleepTimeout): Boolean {
        if (timeout == AutoSleepTimeout.OFF || timeout.durationMs <= 0L) {
            return false
        }
        return (nowMs - lastActivityMs) >= timeout.durationMs
    }

    fun remainingMs(nowMs: Long, timeout: AutoSleepTimeout): Long {
        if (timeout == AutoSleepTimeout.OFF || timeout.durationMs <= 0L) {
            return Long.MAX_VALUE
        }
        val elapsedMs = (nowMs - lastActivityMs).coerceAtLeast(0L)
        return (timeout.durationMs - elapsedMs).coerceAtLeast(0L)
    }

    fun shouldKeepScreenOn(
        isReaderScreen: Boolean,
        keepScreenOnSetting: Boolean,
        timeout: AutoSleepTimeout,
        nowMs: Long
    ): Boolean {
        if (!isReaderScreen || !keepScreenOnSetting) {
            return false
        }
        return !isTimedOut(nowMs, timeout)
    }
}
