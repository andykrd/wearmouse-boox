package com.andykrd.booxturner.tile

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.Colors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.andykrd.booxturner.MainActivity
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.KeyPreset
import com.google.common.util.concurrent.ListenableFuture

class BooxTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { completer ->
            val snapshot = readTileSnapshot()
            val rootLayout = buildTileLayout(
                deviceParameters = requestParams.deviceConfiguration,
                snapshot = snapshot
            )
            val tile = TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setTileTimeline(
                    TimelineBuilders.Timeline.Builder()
                        .addTimelineEntry(
                            TimelineBuilders.TimelineEntry.Builder()
                                .setLayout(
                                    LayoutElementBuilders.Layout.Builder()
                                        .setRoot(rootLayout)
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
                .build()
            completer.set(tile)
            "BooxTileService.onTileRequest"
        }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { completer ->
            val resources = ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
            completer.set(resources)
            "BooxTileService.onTileResourcesRequest"
        }

    private fun readTileSnapshot(): TileSnapshot {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastDeviceName = prefs.getString(KEY_LAST_NAME, null)?.trim()?.takeIf { it.isNotEmpty() }
        val controlModeName = prefs.getString(KEY_CONTROL_MODE, ControlMode.SWIPES.name)
        val keyPresetName = prefs.getString(KEY_KEY_PRESET, KeyPreset.VOLUME.name)

        val controlMode = ControlMode.entries.firstOrNull { it.name == controlModeName }
            ?: ControlMode.SWIPES
        val keyPreset = KeyPreset.entries.firstOrNull { it.name == keyPresetName }
            ?: KeyPreset.VOLUME

        return TileSnapshot(
            lastDeviceName = lastDeviceName,
            controlMode = controlMode,
            keyPreset = keyPreset
        )
    }

    private fun buildTileLayout(
        deviceParameters: DeviceParametersBuilders.DeviceParameters,
        snapshot: TileSnapshot
    ): LayoutElementBuilders.LayoutElement {
        val launchAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(MainActivity::class.java.name)
                    .build()
            )
            .build()

        val openClickable = ModifiersBuilders.Clickable.Builder()
            .setId(CLICK_ID_OPEN_READER)
            .setOnClick(launchAction)
            .build()

        val primaryButtonText = snapshot.lastDeviceName?.let { "Open $it" } ?: "Open Reader"
        val secondaryStatusText = "${snapshot.keyPreset.shortLabel} \u00B7 ${snapshot.controlMode.shortLabel}"

        val topLabel = Text.Builder(this, TILE_TITLE)
            .setTypography(Typography.TYPOGRAPHY_CAPTION1)
            .setColor(ColorBuilders.argb(COLOR_ACCENT_CYAN))
            .setMaxLines(1)
            .build()

        val primaryPill = CompactChip.Builder(
            this,
            primaryButtonText,
            openClickable,
            deviceParameters
        )
            .setChipColors(ChipColors.primaryChipColors(TILE_COLORS))
            .build()

        val secondaryLabel = Text.Builder(this, secondaryStatusText)
            .setTypography(Typography.TYPOGRAPHY_CAPTION1)
            .setColor(ColorBuilders.argb(COLOR_TEXT_SECONDARY))
            .setMaxLines(1)
            .build()

        return PrimaryLayout.Builder(deviceParameters)
            .setResponsiveContentInsetEnabled(true)
            .setPrimaryLabelTextContent(topLabel)
            .setContent(primaryPill)
            .setSecondaryLabelTextContent(secondaryLabel)
            .build()
    }

    private data class TileSnapshot(
        val lastDeviceName: String?,
        val controlMode: ControlMode,
        val keyPreset: KeyPreset
    )

    companion object {
        private const val RESOURCES_VERSION = "1"
        private const val TILE_TITLE = "Boox Turner"
        private const val CLICK_ID_OPEN_READER = "open_boox_turner"

        private const val PREFS_NAME = "boox_turner_prefs"
        private const val KEY_CONTROL_MODE = "control_mode"
        private const val KEY_KEY_PRESET = "key_preset"
        private const val KEY_LAST_NAME = "last_device_name"

        private val COLOR_ACCENT_CYAN = 0xFF38BDF8.toInt()
        private val COLOR_ON_ACCENT = 0xFF04131D.toInt()
        private val COLOR_SURFACE = 0xFF1E293B.toInt()
        private val COLOR_TEXT_PRIMARY = 0xFFF1F5F9.toInt()
        private val COLOR_TEXT_SECONDARY = 0xFF94A3B8.toInt()

        private val TILE_COLORS = Colors(
            /* primary = */ COLOR_ACCENT_CYAN,
            /* onPrimary = */ COLOR_ON_ACCENT,
            /* surface = */ COLOR_SURFACE,
            /* onSurface = */ COLOR_TEXT_PRIMARY
        )

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext ?: context
            TileService.getUpdater(appContext).requestUpdate(BooxTileService::class.java)
        }
    }
}
