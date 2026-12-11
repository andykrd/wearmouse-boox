package com.andykrd.booxturner.model

import com.andykrd.booxturner.shared.AutoSleepTimeout
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.TapZoneLayout
import kotlin.math.abs

enum class ControlMode(val label: String, val shortLabel: String) {
    SWIPES("Swipes only", "Swipes"),
    TAPS("Taps only", "Taps"),
    BOTH("Swipes + Taps", "Both"),
    BUTTONS_ONLY("Buttons only (Locked)", "Btns");

    fun next(): ControlMode = entries[(ordinal + 1) % entries.size]
}

enum class BackButtonMode(val label: String) {
    OFF("Off (System Back)"),
    NEXT_ONLY("Next only (instant)"),
    SINGLE_NEXT_DOUBLE_PREV("1× Next · 2× Prev");

    fun next(): BackButtonMode = entries[(ordinal + 1) % entries.size]
}

enum class KeyPreset(val label: String, val swappedLabel: String, val shortLabel: String) {
    VOLUME("Volume (Dn/Up)", "Volume (Up/Dn)", "Vol"),
    PAGE("Page (Dn/Up)", "Page (Up/Dn)", "Pg"),
    ARROWS_LR("Arrows (→/←)", "Arrows (←/→)", "←→"),
    ARROWS_UD("Arrows (↓/↑)", "Arrows (↑/↓)", "↑↓"),
    SPACE("Space / Back", "Back / Space", "Spc");

    fun labelFor(swapped: Boolean): String = if (swapped) swappedLabel else label

    fun next(): KeyPreset = entries[(ordinal + 1) % entries.size]
}

enum class MusicButtonAction(val label: String) {
    PHONE_PLAYER("Phone player"),
    OPEN_SPOTIFY("Open Spotify");

    fun next(): MusicButtonAction = entries[(ordinal + 1) % entries.size]
}

enum class SimpleThemeColor(val label: String) {
    AURORA("Aurora"),
    WARM("Warm"),
    EMERALD("Emerald"),
    VIOLET("Violet");

    fun next(): SimpleThemeColor = entries[(ordinal + 1) % entries.size]
}

enum class ReaderBackground(val label: String) {
    ALBUM_ART("Album art"),
    EINK_ZEN("E-Ink Zen"),
    CYBER_NEON("Cyber Neon"),
    RETRO_TERMINAL("Retro Terminal"),
    ASTRAL_COMPASS("Astral Compass"),
    LIQUID_MERCURY("Liquid Mercury"),
    NIGHT_EMBER("Night Ember"),
    CHRONO_BRASS("Chrono Brass"),
    SOLAR_ECLIPSE("Solar Eclipse"),
    SIMPLE("Simple"),
    AMOLED_BLACK("AMOLED Black");

    fun next(): ReaderBackground = entries[(ordinal + 1) % entries.size]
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
    const val KEY_BACKSPACE = 0x2A
    const val KEY_SPACE = 0x2C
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
    val swapKeys: Boolean = false,
    val invertDirection: Boolean = false,
    val rotaryEnabled: Boolean = true,
    val tapZoneLayout: TapZoneLayout = TapZoneLayout.LEFT_RIGHT,
    val hapticEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoSleepTimeout: AutoSleepTimeout = AutoSleepTimeout.MIN_15,
    val dimScreen: Boolean = false,
    val readerBackground: ReaderBackground = ReaderBackground.ALBUM_ART,
    val simpleThemeColor: SimpleThemeColor = SimpleThemeColor.AURORA,
    val autoHideHud: Boolean = true,
    val stealthBlackout: Boolean = false,
    val backButtonMode: BackButtonMode = BackButtonMode.OFF,
    val musicButtonAction: MusicButtonAction = MusicButtonAction.PHONE_PLAYER,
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

        KeyPreset.SPACE -> if (effective == PageDirection.NEXT) {
            HidKeyAction.Keyboard(HidScanCodes.KEY_SPACE)
        } else {
            HidKeyAction.Keyboard(HidScanCodes.KEY_BACKSPACE)
        }
    }
}

object GestureClassifier {
    /**
     * Classifies a drag gesture delta into a page turn direction, or null if below threshold.
     * Default convention (inverted = false):
     * - Swipe RIGHT (dx > 0) or UP (dy < 0) -> NEXT page
     * - Swipe LEFT (dx < 0) or DOWN (dy > 0) -> PREVIOUS page
     * When [inverted] is true, horizontal directions swap (LEFT -> NEXT, RIGHT -> PREVIOUS).
     */
    fun classifySwipe(
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        inverted: Boolean = false
    ): PageDirection? {
        val absX = abs(dx)
        val absY = abs(dy)
        if (absX < thresholdPx && absY < thresholdPx) {
            return null
        }
        return if (absX >= absY) {
            val rightIsNext = !inverted
            if (dx > 0f) {
                if (rightIsNext) PageDirection.NEXT else PageDirection.PREVIOUS
            } else {
                if (rightIsNext) PageDirection.PREVIOUS else PageDirection.NEXT
            }
        } else {
            if (dy < 0f) PageDirection.NEXT else PageDirection.PREVIOUS
        }
    }

    /**
     * Horizontal-only page turn classifier used when vertical swipes control Zen HUD visibility.
     * Default (inverted = false): RIGHT (dx > 0) -> NEXT, LEFT (dx < 0) -> PREVIOUS.
     */
    fun classifyHorizontalSwipe(
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        inverted: Boolean = false
    ): PageDirection? {
        val absX = abs(dx)
        val absY = abs(dy)
        if (absX < thresholdPx || absX < absY) return null
        val rightIsNext = !inverted
        return if (dx > 0f) {
            if (rightIsNext) PageDirection.NEXT else PageDirection.PREVIOUS
        } else {
            if (rightIsNext) PageDirection.PREVIOUS else PageDirection.NEXT
        }
    }

    /** Upward vertical swipe from the bottom handle zone reveals the auto-hidden Zen HUD controls. */
    fun isRevealHudSwipe(
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        startY: Float = Float.MAX_VALUE,
        heightPx: Float = 0f,
        bottomZoneStartFraction: Float = 0.60f
    ): Boolean {
        val inBottomZone = heightPx <= 0f || startY >= heightPx * bottomZoneStartFraction
        return inBottomZone && dy <= -thresholdPx && abs(dy) > abs(dx)
    }

    /** Downward vertical swipe dismisses the Zen HUD controls immediately. */
    fun isHideHudSwipe(dx: Float, dy: Float, thresholdPx: Float): Boolean =
        dy >= thresholdPx && abs(dy) > abs(dx)

    /**
     * When Zen auto-hide is enabled and the HUD overlay is open, page turns are locked/greyed out
     * so control taps never turn pages accidentally. When auto-hide is disabled (HUD always shown),
     * page turns must stay active.
     */
    fun isHudOverlayLockingPageTurns(autoHideHud: Boolean, hudVisible: Boolean): Boolean =
        autoHideHud && hudVisible

    /**
     * Treats both quick taps (within [tapSlopPx]) and resting-finger lifts (held >= 450ms without
     * triggering a swipe) as valid taps so natural finger micro-drift during long reads never eats
     * a lift-to-turn gesture.
     */
    fun isTapRelease(
        maxDragDistPx: Float,
        tapSlopPx: Float,
        holdDurationMs: Long,
        restingHoldThresholdMs: Long = 450L
    ): Boolean = maxDragDistPx <= tapSlopPx || holdDurationMs >= restingHoldThresholdMs

    /**
     * Swipes only trigger shortly after touch-down ([maxSwipeWindowMs]).
     * Once a finger is resting on hold past that window, shifting/drifting across the screen
     * will not accidentally fire a swipe.
     */
    fun canTriggerSwipeAfterHold(
        holdElapsedMs: Long,
        maxSwipeWindowMs: Long = 650L
    ): Boolean = holdElapsedMs <= maxSwipeWindowMs

    /**
     * Asymmetric tap zone layout for one-finger blind reading:
     * - ALL_NEXT: Whole screen tap -> NEXT (use left-to-right swipe for PREVIOUS)
     * - LEFT_RIGHT: Left 32% -> PREVIOUS, Right 68% -> NEXT (Right-hand)
     * - RIGHT_LEFT: Left 68% -> NEXT, Right 32% -> PREVIOUS (Left-hand mirror)
     * - TOP_BOTTOM: Top 32% -> PREVIOUS, Bottom 68% -> NEXT
     */
    fun classifyTapZone(
        tapX: Float,
        widthPx: Float,
        tapY: Float = 0f,
        heightPx: Float = widthPx,
        layout: TapZoneLayout = TapZoneLayout.LEFT_RIGHT,
        prevZoneFraction: Float = 0.32f
    ): PageDirection = when (layout) {
        TapZoneLayout.ALL_NEXT -> PageDirection.NEXT

        TapZoneLayout.LEFT_RIGHT -> {
            if (widthPx <= 0f) PageDirection.NEXT
            else if (tapX < widthPx * prevZoneFraction) PageDirection.PREVIOUS
            else PageDirection.NEXT
        }

        TapZoneLayout.RIGHT_LEFT -> {
            if (widthPx <= 0f) PageDirection.NEXT
            else if (tapX > widthPx * (1f - prevZoneFraction)) PageDirection.PREVIOUS
            else PageDirection.NEXT
        }

        TapZoneLayout.TOP_BOTTOM -> {
            if (heightPx <= 0f) PageDirection.NEXT
            else if (tapY < heightPx * prevZoneFraction) PageDirection.PREVIOUS
            else PageDirection.NEXT
        }
    }

    /**
     * Converts raw Wear OS [verticalScrollPixels] from the rotary bezel into signed turn delta
     * for [RotaryStepAccumulator]:
     * - Default (inverted = false): clockwise bezel -> positive delta (NEXT),
     *   counter-clockwise -> negative delta (PREVIOUS).
     * - Inverted (inverted = true): flips bezel direction.
     */
    fun effectiveRotaryDelta(
        rawVerticalScrollPixels: Float,
        inverted: Boolean = false
    ): Float = if (inverted) rawVerticalScrollPixels else -rawVerticalScrollPixels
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
