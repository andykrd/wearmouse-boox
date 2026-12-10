package com.andykrd.booxturner.model

import kotlin.math.abs

enum class ControlMode(val label: String, val shortLabel: String) {
    SWIPES("Swipes only", "Swipes"),
    TAPS("Taps only", "Taps"),
    BOTH("Swipes + Taps", "Both");

    fun next(): ControlMode = entries[(ordinal + 1) % entries.size]
}

enum class KeyPreset(val label: String, val shortLabel: String) {
    VOLUME("Volume (Dn/Up)", "Vol"),
    PAGE("Page (Dn/Up)", "Pg"),
    ARROWS_LR("Arrows (→/←)", "←→"),
    ARROWS_UD("Arrows (↓/↑)", "↑↓");

    fun next(): KeyPreset = entries[(ordinal + 1) % entries.size]
}

enum class PageDirection {
    NEXT,
    PREVIOUS
}

sealed interface HidKeyAction {
    data class Keyboard(val scanCode: Int) : HidKeyAction
    data class Consumer(val bitMask: Int) : HidKeyAction
}

object HidScanCodes {
    const val KEY_PAGE_UP = 0x4B
    const val KEY_PAGE_DOWN = 0x4E
    const val KEY_RIGHT = 0x4F
    const val KEY_LEFT = 0x50
    const val KEY_DOWN = 0x51
    const val KEY_UP = 0x52

    const val CONSUMER_VOLUME_UP_MASK = 0x01
    const val CONSUMER_VOLUME_DOWN_MASK = 0x02
}

data class TurnerSettings(
    val controlMode: ControlMode = ControlMode.SWIPES,
    val keyPreset: KeyPreset = KeyPreset.VOLUME,
    val invertDirection: Boolean = false,
    val rotaryEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val dimScreen: Boolean = false,
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null
)

fun resolvePageAction(
    direction: PageDirection,
    preset: KeyPreset,
    inverted: Boolean = false
): HidKeyAction {
    val effective = if (inverted) {
        if (direction == PageDirection.NEXT) PageDirection.PREVIOUS else PageDirection.NEXT
    } else {
        direction
    }
    return when (preset) {
        KeyPreset.VOLUME -> if (effective == PageDirection.NEXT) {
            HidKeyAction.Consumer(HidScanCodes.CONSUMER_VOLUME_DOWN_MASK)
        } else {
            HidKeyAction.Consumer(HidScanCodes.CONSUMER_VOLUME_UP_MASK)
        }

        KeyPreset.PAGE -> if (effective == PageDirection.NEXT) {
            HidKeyAction.Keyboard(HidScanCodes.KEY_PAGE_DOWN)
        } else {
            HidKeyAction.Keyboard(HidScanCodes.KEY_PAGE_UP)
        }

        KeyPreset.ARROWS_LR -> if (effective == PageDirection.NEXT) {
            HidKeyAction.Keyboard(HidScanCodes.KEY_RIGHT)
        } else {
            HidKeyAction.Keyboard(HidScanCodes.KEY_LEFT)
        }

        KeyPreset.ARROWS_UD -> if (effective == PageDirection.NEXT) {
            HidKeyAction.Keyboard(HidScanCodes.KEY_DOWN)
        } else {
            HidKeyAction.Keyboard(HidScanCodes.KEY_UP)
        }
    }
}

object GestureClassifier {
    /**
     * Classifies a drag gesture delta into a page turn direction, or null if below threshold.
     * Natural e-reader convention:
     * - Swipe LEFT (dx < 0) or UP (dy < 0) -> NEXT page
     * - Swipe RIGHT (dx > 0) or DOWN (dy > 0) -> PREVIOUS page
     */
    fun classifySwipe(dx: Float, dy: Float, thresholdPx: Float): PageDirection? {
        val absX = abs(dx)
        val absY = abs(dy)
        if (absX < thresholdPx && absY < thresholdPx) {
            return null
        }
        return if (absX >= absY) {
            if (dx < 0f) PageDirection.NEXT else PageDirection.PREVIOUS
        } else {
            if (dy < 0f) PageDirection.NEXT else PageDirection.PREVIOUS
        }
    }

    /**
     * Asymmetric tap zone layout for one-finger blind reading:
     * - Left 32% of screen width -> PREVIOUS page
     * - Right 68% of screen width -> NEXT page
     */
    fun classifyTapZone(tapX: Float, widthPx: Float, prevZoneFraction: Float = 0.32f): PageDirection {
        if (widthPx <= 0f) return PageDirection.NEXT
        return if (tapX < widthPx * prevZoneFraction) {
            PageDirection.PREVIOUS
        } else {
            PageDirection.NEXT
        }
    }
}

class RotaryStepAccumulator(
    private val thresholdPx: Float = 48f,
    private val cooldownMs: Long = 200L
) {
    private var accumulated: Float = 0f
    private var lastTriggerMs: Long = Long.MIN_VALUE

    fun onScroll(deltaPx: Float, nowMs: Long): PageDirection? {
        if (deltaPx == 0f) return null
        if (lastTriggerMs != Long.MIN_VALUE && nowMs - lastTriggerMs < cooldownMs) {
            return null
        }
        // Reset accumulator if scroll direction reverses mid-detent
        if ((accumulated > 0f && deltaPx < 0f) || (accumulated < 0f && deltaPx > 0f)) {
            accumulated = 0f
        }
        accumulated += deltaPx
        return when {
            accumulated >= thresholdPx -> {
                accumulated = 0f
                lastTriggerMs = nowMs
                PageDirection.NEXT
            }

            accumulated <= -thresholdPx -> {
                accumulated = 0f
                lastTriggerMs = nowMs
                PageDirection.PREVIOUS
            }

            else -> null
        }
    }

    fun reset() {
        accumulated = 0f
    }
}
