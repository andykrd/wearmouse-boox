package com.andykrd.booxturner.data

import android.content.Context
import android.content.SharedPreferences
import com.andykrd.booxturner.model.BackButtonMode
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.KeyPreset
import com.andykrd.booxturner.model.MusicButtonAction
import com.andykrd.booxturner.model.ReaderBackground
import com.andykrd.booxturner.model.SimpleThemeColor
import com.andykrd.booxturner.model.TurnerSettings
import com.andykrd.booxturner.shared.AutoSleepTimeout
import com.andykrd.booxturner.shared.MediaSource
import com.andykrd.booxturner.shared.TapZoneLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TurnerPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<TurnerSettings> = _settings.asStateFlow()

    private fun load(): TurnerSettings {
        val modeName = prefs.getString(KEY_CONTROL_MODE, ControlMode.SWIPES.name)
        val presetName = prefs.getString(KEY_KEY_PRESET, KeyPreset.VOLUME.name)
        val tapLayoutName = prefs.getString(KEY_TAP_LAYOUT, TapZoneLayout.LEFT_RIGHT.name)
        val sleepName = prefs.getString(KEY_AUTO_SLEEP, AutoSleepTimeout.MIN_15.name)
        val backgroundName = prefs.getString(KEY_READER_BACKGROUND, null)
        val savedSimpleColorName = prefs.getString(KEY_SIMPLE_COLOR, null)
        val legacyAlbumArt = prefs.getBoolean(KEY_ALBUM_ART_READER, true)
        val (resolvedBackground, migratedSimpleColor) = when (backgroundName) {
            "MIDNIGHT_AURORA" -> ReaderBackground.SIMPLE to SimpleThemeColor.AURORA
            "WARM_AMBER" -> ReaderBackground.SIMPLE to SimpleThemeColor.WARM
            "EMERALD_MIST" -> ReaderBackground.SIMPLE to SimpleThemeColor.EMERALD
            "COSMIC_VIOLET" -> ReaderBackground.SIMPLE to SimpleThemeColor.VIOLET
            "TITANIUM_ULTRA" -> ReaderBackground.CHRONO_BRASS to null
            else -> {
                val exact = backgroundName?.let { name ->
                    ReaderBackground.entries.firstOrNull { it.name == name }
                } ?: if (legacyAlbumArt) ReaderBackground.ALBUM_ART else ReaderBackground.AMOLED_BLACK
                exact to null
            }
        }
        val resolvedSimpleColor = migratedSimpleColor
            ?: SimpleThemeColor.entries.firstOrNull { it.name == savedSimpleColorName }
            ?: SimpleThemeColor.AURORA
        val backModeName = prefs.getString(KEY_BACK_BUTTON_MODE, null)
        val legacyBackEnabled = prefs.getBoolean(KEY_BACK_BUTTON_NEXT, false)
        val resolvedBackMode = backModeName?.let { name ->
            BackButtonMode.entries.firstOrNull { it.name == name }
        } ?: if (legacyBackEnabled) BackButtonMode.NEXT_ONLY else BackButtonMode.OFF
        val musicActionName = prefs.getString(KEY_MUSIC_ACTION, MusicButtonAction.PHONE_PLAYER.name)
        return TurnerSettings(
            controlMode = ControlMode.entries.firstOrNull { it.name == modeName } ?: ControlMode.SWIPES,
            keyPreset = KeyPreset.entries.firstOrNull { it.name == presetName } ?: KeyPreset.VOLUME,
            swapKeys = prefs.getBoolean(KEY_SWAP_KEYS, false),
            invertDirection = prefs.getBoolean(KEY_INVERT, false),
            rotaryEnabled = prefs.getBoolean(KEY_ROTARY, true),
            tapZoneLayout = TapZoneLayout.entries.firstOrNull { it.name == tapLayoutName } ?: TapZoneLayout.LEFT_RIGHT,
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC, true),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            autoSleepTimeout = AutoSleepTimeout.entries.firstOrNull { it.name == sleepName } ?: AutoSleepTimeout.MIN_15,
            dimScreen = prefs.getBoolean(KEY_DIM_SCREEN, false),
            readerBackground = resolvedBackground,
            simpleThemeColor = resolvedSimpleColor,
            autoHideHud = prefs.getBoolean(KEY_AUTO_HIDE_HUD, true),
            stealthBlackout = prefs.getBoolean(KEY_STEALTH_BLACKOUT, false),
            backButtonMode = resolvedBackMode,
            musicButtonAction = MusicButtonAction.entries.firstOrNull { it.name == musicActionName }
                ?: MusicButtonAction.PHONE_PLAYER,
            lastDeviceAddress = prefs.getString(KEY_LAST_ADDRESS, null),
            lastDeviceName = prefs.getString(KEY_LAST_NAME, null)
        )
    }

    fun update(transform: (TurnerSettings) -> TurnerSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit()
            .putString(KEY_CONTROL_MODE, updated.controlMode.name)
            .putString(KEY_KEY_PRESET, updated.keyPreset.name)
            .putBoolean(KEY_SWAP_KEYS, updated.swapKeys)
            .putBoolean(KEY_INVERT, updated.invertDirection)
            .putBoolean(KEY_ROTARY, updated.rotaryEnabled)
            .putString(KEY_TAP_LAYOUT, updated.tapZoneLayout.name)
            .putBoolean(KEY_HAPTIC, updated.hapticEnabled)
            .putBoolean(KEY_KEEP_SCREEN_ON, updated.keepScreenOn)
            .putString(KEY_AUTO_SLEEP, updated.autoSleepTimeout.name)
            .putBoolean(KEY_DIM_SCREEN, updated.dimScreen)
            .putString(KEY_READER_BACKGROUND, updated.readerBackground.name)
            .putString(KEY_SIMPLE_COLOR, updated.simpleThemeColor.name)
            .putBoolean(KEY_AUTO_HIDE_HUD, updated.autoHideHud)
            .putBoolean(KEY_STEALTH_BLACKOUT, updated.stealthBlackout)
            .putString(KEY_BACK_BUTTON_MODE, updated.backButtonMode.name)
            .putString(KEY_MUSIC_ACTION, updated.musicButtonAction.name)
            .putString(KEY_LAST_ADDRESS, updated.lastDeviceAddress)
            .putString(KEY_LAST_NAME, updated.lastDeviceName)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "boox_turner_prefs"
        private const val KEY_CONTROL_MODE = "control_mode"
        private const val KEY_KEY_PRESET = "key_preset"
        private const val KEY_SWAP_KEYS = "swap_keys"
        private const val KEY_INVERT = "invert_direction"
        private const val KEY_ROTARY = "rotary_enabled"
        private const val KEY_TAP_LAYOUT = "tap_zone_layout"
        private const val KEY_HAPTIC = "haptic_enabled"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_SLEEP = "auto_sleep_timeout"
        private const val KEY_DIM_SCREEN = "dim_screen"
        private const val KEY_ALBUM_ART_READER = "album_art_reader"
        private const val KEY_READER_BACKGROUND = "reader_background"
        private const val KEY_SIMPLE_COLOR = "simple_theme_color"
        private const val KEY_AUTO_HIDE_HUD = "auto_hide_hud"
        private const val KEY_STEALTH_BLACKOUT = "stealth_blackout"
        private const val KEY_BACK_BUTTON_NEXT = "back_button_turns_page"
        private const val KEY_BACK_BUTTON_MODE = "back_button_mode"
        private const val KEY_MUSIC_ACTION = "music_button_action"
        private const val KEY_LAST_ADDRESS = "last_device_address"
        private const val KEY_LAST_NAME = "last_device_name"
    }
}
