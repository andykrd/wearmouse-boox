package com.andykrd.booxturner.shared

enum class TapZoneLayout(val label: String) {
    LEFT_RIGHT("Left / Right"),
    TOP_BOTTOM("Top / Bottom");

    fun next(): TapZoneLayout = entries[(ordinal + 1) % entries.size]
}

enum class AutoSleepTimeout(val label: String, val durationMs: Long) {
    OFF("Always on", 0L),
    MIN_5("5 min", 5 * 60_000L),
    MIN_15("15 min", 15 * 60_000L),
    MIN_30("30 min", 30 * 60_000L);

    fun next(): AutoSleepTimeout = entries[(ordinal + 1) % entries.size]
}
