package com.andykrd.booxturner.shared

enum class TapZoneLayout(val label: String, val shortLabel: String) {
    ALL_NEXT("All Next (Swipe → Prev)", "All ›"),
    LEFT_RIGHT("Right-hand (32/68)", "‹ | ›"),
    RIGHT_LEFT("Left-hand (68/32)", "› | ‹"),
    TOP_BOTTOM("Top / Bottom", "↑ / ↓");

    fun next(): TapZoneLayout = entries[(ordinal + 1) % entries.size]

    /** Quick HUD cycle among the 3 core one-hand reading layouts. */
    fun nextQuickLayout(): TapZoneLayout = when (this) {
        ALL_NEXT -> LEFT_RIGHT
        LEFT_RIGHT -> RIGHT_LEFT
        RIGHT_LEFT -> ALL_NEXT
        TOP_BOTTOM -> ALL_NEXT
    }
}

enum class AutoSleepTimeout(val label: String, val durationMs: Long) {
    OFF("Always on", 0L),
    MIN_5("5 min", 5 * 60_000L),
    MIN_15("15 min", 15 * 60_000L),
    MIN_30("30 min", 30 * 60_000L);

    fun next(): AutoSleepTimeout = entries[(ordinal + 1) % entries.size]
}
