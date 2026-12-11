package com.andykrd.booxturner.ui

import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.tooling.preview.devices.WearDevices
import com.andykrd.booxturner.R
import com.andykrd.booxturner.bluetooth.ConnectionState
import com.andykrd.booxturner.model.ControlMode
import com.andykrd.booxturner.model.GestureClassifier
import com.andykrd.booxturner.model.KeyPreset
import com.andykrd.booxturner.model.PageDirection
import com.andykrd.booxturner.model.ReaderBackground
import com.andykrd.booxturner.model.RotaryStepAccumulator
import com.andykrd.booxturner.model.SimpleThemeColor
import com.andykrd.booxturner.model.TurnerSettings
import com.andykrd.booxturner.shared.TapZoneLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tanh

private val NormalMotionScale = object : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

private enum class ReaderOverlayMode {
    NORMAL,
    THEME_PICKER,
    THEME_TEST
}

private enum class SkinMotionStyle {
    RIPPLE_ONLY,
    ROTARY_DIAL,    // Cyber Neon & Retro Terminal: outer scale bezel clicks CW/CCW + sweeping arc
    ZEN_MIST        // E-Ink Zen: drifting translucent ink clouds + soft sumi-e breath
}

private data class ReaderSkinStyle(
    @DrawableRes val bgDrawableRes: Int? = null,
    val primaryColor: Color = Color(0xFFCBD5E1),
    val secondaryColor: Color = Color(0xFF94A3B8),
    val nextFlashColor: Color = Color(0xFF38BDF8),
    val prevFlashColor: Color = Color(0xFFFBBF24),
    val ringIdleColor: Color = Color(0xFF1A1F29),
    val fontFamily: FontFamily = FontFamily.SansSerif,
    val nextLabel: String = "NEXT",
    val bouncePeakScale: Float = 1.18f,
    val motionStyle: SkinMotionStyle = SkinMotionStyle.RIPPLE_ONLY,
    val dialStepDegrees: Float = 0f
)

private fun simpleThemeSwatchColor(color: SimpleThemeColor): Color = when (color) {
    SimpleThemeColor.AURORA -> Color(0xFF38BDF8)
    SimpleThemeColor.WARM -> Color(0xFFF59E0B)
    SimpleThemeColor.EMERALD -> Color(0xFF34D399)
    SimpleThemeColor.VIOLET -> Color(0xFFA78BFA)
}

private fun simpleThemeGradient(color: SimpleThemeColor): List<Color> = when (color) {
    SimpleThemeColor.AURORA -> listOf(Color(0xFF174986), Color(0xFF0A2447), Color(0xFF030812))
    SimpleThemeColor.WARM -> listOf(Color(0xFF633512), Color(0xFF2B1608), Color(0xFF080402))
    SimpleThemeColor.EMERALD -> listOf(Color(0xFF115942), Color(0xFF082B20), Color(0xFF020A07))
    SimpleThemeColor.VIOLET -> listOf(Color(0xFF422282), Color(0xFF1D103D), Color(0xFF05020D))
}

private fun resolveSkinStyle(
    bg: ReaderBackground,
    simpleColor: SimpleThemeColor = SimpleThemeColor.AURORA
): ReaderSkinStyle = when (bg) {
    ReaderBackground.ALBUM_ART -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFE2F7EC),
        secondaryColor = Color(0xFF86EFAC),
        nextFlashColor = Color(0xFF1DB954),
        prevFlashColor = Color(0xFF38BDF8),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.SansSerif,
        bouncePeakScale = 1.03f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 10f
    )

    ReaderBackground.EINK_ZEN -> ReaderSkinStyle(
        bgDrawableRes = R.drawable.bg_skin_eink_zen,
        primaryColor = Color(0xFFECE6D8),
        secondaryColor = Color(0xFFA8A29E),
        nextFlashColor = Color(0xFFF5EFE6),
        prevFlashColor = Color(0xFFD6B88D),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.Serif,
        bouncePeakScale = 1.02f,
        motionStyle = SkinMotionStyle.ZEN_MIST
    )

    ReaderBackground.CYBER_NEON -> ReaderSkinStyle(
        bgDrawableRes = R.drawable.bg_skin_cyber_neon,
        primaryColor = Color(0xFFE0F2FE),
        secondaryColor = Color(0xFF7DD3FC),
        nextFlashColor = Color(0xFF38BDF8),
        prevFlashColor = Color(0xFFEC4899),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.SansSerif,
        bouncePeakScale = 1.03f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 15f
    )

    ReaderBackground.RETRO_TERMINAL -> ReaderSkinStyle(
        bgDrawableRes = R.drawable.bg_skin_retro_terminal,
        primaryColor = Color(0xFF4ADE80),
        secondaryColor = Color(0xFF22C55E),
        nextFlashColor = Color(0xFF86EFAC),
        prevFlashColor = Color(0xFFFACC15),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.Monospace,
        nextLabel = "> [ NEXT ]",
        bouncePeakScale = 1.03f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 12f
    )

    ReaderBackground.ASTRAL_COMPASS -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFE0E7F1),
        secondaryColor = Color(0xFFA0B1C9),
        nextFlashColor = Color(0xFF98D6FF),
        prevFlashColor = Color(0xFFE5B978),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.SansSerif,
        nextLabel = "NEXT",
        bouncePeakScale = 1.04f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 15f
    )

    ReaderBackground.LIQUID_MERCURY -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFE6EDF3),
        secondaryColor = Color(0xFF9BAAB8),
        nextFlashColor = Color(0xFFCCE9F5),
        prevFlashColor = Color(0xFFE9C6B7),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.SansSerif,
        nextLabel = "NEXT",
        bouncePeakScale = 1.025f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 18f
    )

    ReaderBackground.NIGHT_EMBER -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFFFB648),
        secondaryColor = Color(0xFFD9742B),
        nextFlashColor = Color(0xFFFFB648),
        prevFlashColor = Color(0xFFC2410C),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.Serif,
        nextLabel = "NEXT",
        bouncePeakScale = 1.02f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 30f
    )

    ReaderBackground.CHRONO_BRASS -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFEBD49A),
        secondaryColor = Color(0xFFB79A62),
        nextFlashColor = Color(0xFFFFD98A),
        prevFlashColor = Color(0xFFC3C9CB),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.SansSerif,
        nextLabel = "NEXT",
        bouncePeakScale = 1.03f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 6f
    )

    ReaderBackground.SOLAR_ECLIPSE -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFF4E5C2),
        secondaryColor = Color(0xFF8E96A3),
        nextFlashColor = Color(0xFFFFF8E3),
        prevFlashColor = Color(0xFF584870),
        ringIdleColor = Color.Transparent,
        fontFamily = FontFamily.Default,
        nextLabel = "NEXT",
        bouncePeakScale = 1.03f,
        motionStyle = SkinMotionStyle.ROTARY_DIAL,
        dialStepDegrees = 18f
    )

    ReaderBackground.SIMPLE -> ReaderSkinStyle(
        bgDrawableRes = null,
        primaryColor = Color(0xFFE2E8F0),
        secondaryColor = Color(0xFF94A3B8),
        nextFlashColor = simpleThemeSwatchColor(simpleColor),
        prevFlashColor = when (simpleColor) {
            SimpleThemeColor.AURORA -> Color(0xFF818CF8)
            SimpleThemeColor.WARM -> Color(0xFFFB7185)
            SimpleThemeColor.EMERALD -> Color(0xFF38BDF8)
            SimpleThemeColor.VIOLET -> Color(0xFFF472B6)
        },
        ringIdleColor = Color(0xFF1A1F29),
        fontFamily = FontFamily.SansSerif,
        bouncePeakScale = 1.04f,
        motionStyle = SkinMotionStyle.RIPPLE_ONLY
    )

    ReaderBackground.AMOLED_BLACK -> ReaderSkinStyle(
        ringIdleColor = Color(0xFF141820),
        bouncePeakScale = 1.04f
    )
}

@Composable
fun ReaderScreen(
    connectionState: ConnectionState,
    settings: TurnerSettings,
    isMediaPlaying: Boolean = false,
    mediaTitle: String = "",
    mediaArtist: String = "",
    albumArtBytes: ByteArray? = null,
    externalTurnEvent: Pair<Long, PageDirection>? = null,
    onTurnPage: (PageDirection, Boolean) -> Boolean,
    onMediaPlayPause: () -> Unit,
    onMediaNextTrack: () -> Unit,
    onSelectBackground: (ReaderBackground, SimpleThemeColor) -> Unit = { _, _ -> },
    onCycleLayout: () -> Unit = {},
    onOpenDevices: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var lastDirection by remember { mutableStateOf<PageDirection?>(null) }
    var lastTurnCounter by remember { mutableLongStateOf(0L) }
    var flashActive by remember { mutableStateOf(false) }

    var hudVisible by remember { mutableStateOf(true) }
    var hudActivityTick by remember { mutableLongStateOf(0L) }
    var stealthBlackoutActive by remember { mutableStateOf(false) }
    var prevLayout by remember { mutableStateOf(settings.tapZoneLayout) }
    var layoutBadgeVisible by remember { mutableStateOf(false) }
    var overlayMode by remember { mutableStateOf(ReaderOverlayMode.NORMAL) }
    var pickerBg by remember { mutableStateOf(settings.readerBackground) }
    var pickerSimpleColor by remember { mutableStateOf(settings.simpleThemeColor) }
    val allBackgrounds = remember { ReaderBackground.entries }
    val displayedBg = if (overlayMode == ReaderOverlayMode.NORMAL) settings.readerBackground else pickerBg
    val displayedSimpleColor = if (overlayMode == ReaderOverlayMode.NORMAL) settings.simpleThemeColor else pickerSimpleColor

    BackHandler(enabled = overlayMode != ReaderOverlayMode.NORMAL) {
        overlayMode = if (overlayMode == ReaderOverlayMode.THEME_TEST) {
            ReaderOverlayMode.THEME_PICKER
        } else {
            ReaderOverlayMode.NORMAL
        }
    }

    LaunchedEffect(settings.tapZoneLayout) {
        if (settings.tapZoneLayout != prevLayout) {
            prevLayout = settings.tapZoneLayout
            layoutBadgeVisible = true
            delay(850L)
            layoutBadgeVisible = false
        }
    }

    var surfaceSizePx by remember { mutableStateOf(Size(480f, 480f)) }
    var turnOrigin by remember { mutableStateOf(Offset(240f, 240f)) }
    var lastTurnWasSwipe by remember { mutableStateOf(false) }
    var lastTurnWasBezel by remember { mutableStateOf(false) }

    LaunchedEffect(externalTurnEvent) {
        if (externalTurnEvent != null) {
            turnOrigin = Offset(surfaceSizePx.width * 0.5f, surfaceSizePx.height * 0.5f)
            lastTurnWasSwipe = false
            lastTurnWasBezel = false
            lastDirection = externalTurnEvent.second
            lastTurnCounter++
        }
    }

    val skin = remember(displayedBg, displayedSimpleColor) { resolveSkinStyle(displayedBg, displayedSimpleColor) }
    val shaderPreset = remember(displayedBg) { resolveShaderPreset(displayedBg) }
    val shaderPool = remember { SkinShaderPool() }
    val animScope = rememberCoroutineScope { NormalMotionScale }

    val shaderProgress = remember { Animatable(0f) }
    val liveDrag = remember { Animatable(0f) }
    val turnScale = remember { Animatable(1f) }
    val bgDialAngle = remember { Animatable(0f) }
    val bgPopScale = remember { Animatable(1f) }
    val bgFlashAlpha = remember { Animatable(0f) }
    val mistPhase = remember { Animatable(0f) }

    // Continuous 60fps Bezel Flywheel Engine:
    // - Steady, non-blinking perimeter halo stays lit while bezel is active (holds through slow
    //   dragging or pauses on the rim; clears instantly on center tap/swipe or after 2.2s idle).
    // - Gears/clouds spin continuously at a smooth mechanical cruise speed, smoothly accelerating
    //   with flywheel inertia when you spin faster and coasting down softly on release.
    var bezelEngaged by remember { mutableStateOf(false) }
    var rimTouchActive by remember { mutableStateOf(false) }
    var bezelActivityTick by remember { mutableLongStateOf(0L) }
    val bezelGlowAlpha = remember { Animatable(0f) }
    var bezelDir by remember { mutableFloatStateOf(1f) }
    var bezelBoostVel by remember { mutableFloatStateOf(0f) }
    var restingFingerPressed by remember { mutableStateOf(false) }
    var restingFingerTick by remember { mutableLongStateOf(0L) }
    val latestMotionStyle by rememberUpdatedState(skin.motionStyle)
    val latestInvertDirection by rememberUpdatedState(settings.invertDirection)

    // Living Touch-Down Glide (3s): when a finger settles on the glass to read,
    // the gears/fissures/clouds smoothly wake up for 3 seconds (ease-in -> cruise -> velvety rest)
    // and then drop back to 0 fps / 0% GPU while the finger stays resting.
    LaunchedEffect(restingFingerPressed, restingFingerTick, bezelEngaged) {
        if (!restingFingerPressed || restingFingerTick <= 0L || bezelEngaged) return@LaunchedEffect
        delay(100L)
        if (!restingFingerPressed || bezelEngaged) return@LaunchedEffect
        val totalSec = 3.0f
        val dirSign = if (latestInvertDirection) -1f else 1f
        var startNanos = 0L
        var lastNanos = 0L
        while (restingFingerPressed && !bezelEngaged) {
            val frameNanos = withFrameNanos { it }
            if (startNanos == 0L) {
                startNanos = frameNanos
                lastNanos = frameNanos
                continue
            }
            val elapsedSec = (frameNanos - startNanos) / 1_000_000_000f
            if (elapsedSec >= totalSec) break
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = frameNanos
            val env = when {
                elapsedSec < 0.45f -> sin((elapsedSec / 0.45f) * (PI / 2.0)).toFloat()
                elapsedSec <= 1.90f -> 1f
                else -> cos(((elapsedSec - 1.90f) / 1.10f) * (PI / 2.0)).toFloat().coerceAtLeast(0f)
            }
            when (latestMotionStyle) {
                SkinMotionStyle.ROTARY_DIAL -> {
                    bgDialAngle.snapTo(bgDialAngle.value + dirSign * 12f * env * dt)
                }

                SkinMotionStyle.ZEN_MIST -> {
                    mistPhase.snapTo(mistPhase.value + dirSign * 0.13f * env * dt)
                }

                else -> break
            }
        }
    }

    // Living HUD Reveal Glide (2.6s): whenever the HUD opens (swipe up from Zen, launch,
    // or returning from Theme Picker), the watch face gently comes alive for ~2.6s and
    // coasts back to 0 fps / 0% GPU. Immediately yields to touch, swipe, or bezel input.
    LaunchedEffect(hudVisible, overlayMode) {
        if (!hudVisible || overlayMode != ReaderOverlayMode.NORMAL) return@LaunchedEffect
        delay(60L)
        val totalSec = 2.6f
        val dirSign = if (latestInvertDirection) -1f else 1f
        var startNanos = 0L
        var lastNanos = 0L
        while (hudVisible && overlayMode == ReaderOverlayMode.NORMAL && !bezelEngaged && !restingFingerPressed) {
            val frameNanos = withFrameNanos { it }
            if (startNanos == 0L) {
                startNanos = frameNanos
                lastNanos = frameNanos
                continue
            }
            if (abs(liveDrag.value) > 0.02f) break
            val elapsedSec = (frameNanos - startNanos) / 1_000_000_000f
            if (elapsedSec >= totalSec) break
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = frameNanos
            val env = when {
                elapsedSec < 0.40f -> sin((elapsedSec / 0.40f) * (PI / 2.0)).toFloat()
                elapsedSec <= 1.65f -> 1f
                else -> cos(((elapsedSec - 1.65f) / 0.95f) * (PI / 2.0)).toFloat().coerceAtLeast(0f)
            }
            when (latestMotionStyle) {
                SkinMotionStyle.ROTARY_DIAL -> {
                    bgDialAngle.snapTo(bgDialAngle.value + dirSign * 12f * env * dt)
                }

                SkinMotionStyle.ZEN_MIST -> {
                    mistPhase.snapTo(mistPhase.value + dirSign * 0.13f * env * dt)
                }

                else -> break
            }
        }
    }

    LaunchedEffect(bezelActivityTick, rimTouchActive) {
        if (rimTouchActive) {
            bezelEngaged = true
        } else if (bezelActivityTick > 0L) {
            bezelEngaged = true
            delay(2_200L)
            bezelEngaged = false
        } else {
            bezelEngaged = false
        }
    }

    LaunchedEffect(bezelEngaged) {
        launch(NormalMotionScale) {
            bezelGlowAlpha.animateTo(
                targetValue = if (bezelEngaged) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (bezelEngaged) 180 else 420,
                    easing = FastOutSlowInEasing
                )
            )
        }
        if (bezelEngaged) {
            var lastNanos = 0L
            while (true) {
                val frameNanos = withFrameNanos { it }
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val decay = exp((-4.2f * dt).toDouble()).toFloat()
                    bezelBoostVel *= decay
                    when (latestMotionStyle) {
                        SkinMotionStyle.ROTARY_DIAL -> {
                            val speedDegPerSec = bezelDir * 18f + bezelBoostVel
                            bgDialAngle.snapTo(bgDialAngle.value + speedDegPerSec * dt)
                        }

                        SkinMotionStyle.ZEN_MIST -> {
                            val speedPhasePerSec = bezelDir * 0.14f + bezelBoostVel * 0.006f
                            mistPhase.snapTo(mistPhase.value + speedPhasePerSec * dt)
                        }

                        else -> Unit
                    }
                }
                lastNanos = frameNanos
            }
        } else {
            bezelBoostVel = 0f
        }
    }

    val stepPicker: (Int) -> Unit = { delta ->
        val idx = allBackgrounds.indexOf(pickerBg).coerceAtLeast(0)
        pickerBg = allBackgrounds[(idx + delta + allBackgrounds.size) % allBackgrounds.size]
        lastTurnWasBezel = true
        animScope.launch {
            shaderProgress.snapTo(0f)
            liveDrag.snapTo(0f)
            bgFlashAlpha.snapTo(0f)
        }
    }

    LaunchedEffect(lastTurnCounter) {
        if (lastTurnCounter > 0L) {
            val dirSign = if (lastDirection == PageDirection.PREVIOUS) -1f else 1f
            val wasSwipe = lastTurnWasSwipe
            val wasBezel = lastTurnWasBezel
            if (wasBezel) {
                // In bezel mode: NEVER flash the perimeter ring and NEVER jump bgDialAngle;
                // gears glide continuously from rotary deltas, with only a subtle center micro-pulse.
                launch(NormalMotionScale) {
                    turnScale.animateTo(
                        targetValue = 1.035f,
                        animationSpec = tween(durationMillis = 55, easing = FastOutSlowInEasing)
                    )
                    turnScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)
                    )
                }
                return@LaunchedEffect
            }
            flashActive = true
            val shaderDurationMs = when (displayedBg) {
                ReaderBackground.EINK_ZEN -> 760
                ReaderBackground.RETRO_TERMINAL -> 780
                ReaderBackground.ASTRAL_COMPASS -> 780
                ReaderBackground.CYBER_NEON -> 680
                ReaderBackground.NIGHT_EMBER -> 640
                ReaderBackground.LIQUID_MERCURY -> 620
                ReaderBackground.CHRONO_BRASS -> 540
                ReaderBackground.SOLAR_ECLIPSE -> 640
                else -> 620
            }
            val shaderEasing = when (displayedBg) {
                ReaderBackground.LIQUID_MERCURY,
                ReaderBackground.NIGHT_EMBER,
                ReaderBackground.CHRONO_BRASS,
                ReaderBackground.SOLAR_ECLIPSE -> LinearEasing
                else -> FastOutSlowInEasing
            }
            launch(NormalMotionScale) {
                shaderProgress.snapTo(0.004f)
                shaderProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = shaderDurationMs, easing = shaderEasing)
                )
                shaderProgress.snapTo(0f)
            }
            launch(NormalMotionScale) {
                // Subtle restrained micro-bounce scaled per skin (no abrupt pop)
                turnScale.animateTo(
                    targetValue = skin.bouncePeakScale.coerceIn(1.015f, 1.05f),
                    animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
                )
                turnScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f)
                )
            }
            when (skin.motionStyle) {
                SkinMotionStyle.ROTARY_DIAL -> {
                    if (displayedBg == ReaderBackground.ASTRAL_COMPASS) {
                        launch(NormalMotionScale) {
                            bgFlashAlpha.snapTo(0.85f)
                            bgFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing))
                        }
                    }
                    if (!wasSwipe) {
                        launch(NormalMotionScale) {
                            bgDialAngle.animateTo(
                                targetValue = bgDialAngle.value + dirSign * skin.dialStepDegrees,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f)
                            )
                        }
                    }
                }

                SkinMotionStyle.ZEN_MIST -> {
                    if (!wasSwipe) {
                        launch(NormalMotionScale) {
                            mistPhase.animateTo(
                                targetValue = mistPhase.value + dirSign * 0.28f,
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 110f)
                            )
                        }
                    }
                }

                SkinMotionStyle.RIPPLE_ONLY -> Unit
            }
            delay(280L)
            flashActive = false
        }
    }

    // Auto-hide HUD after 6s of inactivity when Zen auto-hide is enabled and device is connected
    LaunchedEffect(settings.autoHideHud, hudVisible, hudActivityTick, connectionState, overlayMode) {
        if (overlayMode != ReaderOverlayMode.NORMAL) return@LaunchedEffect
        if (!settings.autoHideHud || connectionState !is ConnectionState.Connected) {
            hudVisible = true
            return@LaunchedEffect
        }
        if (hudVisible) {
            delay(6_000L)
            hudVisible = false
        }
    }

    // OLED Stealth Blackout: fade background & NEXT guide to pure #000000 after 12s in Zen mode
    LaunchedEffect(settings.autoHideHud, settings.stealthBlackout, hudVisible, connectionState, overlayMode) {
        if (overlayMode != ReaderOverlayMode.NORMAL || !settings.autoHideHud || !settings.stealthBlackout || hudVisible || connectionState !is ConnectionState.Connected) {
            stealthBlackoutActive = false
            return@LaunchedEffect
        }
        delay(12_000L)
        stealthBlackoutActive = true
    }

    val hudAlpha by animateFloatAsState(
        targetValue = if (overlayMode == ReaderOverlayMode.NORMAL && (hudVisible || !settings.autoHideHud)) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "hudFade"
    )
    val hudInteractive = overlayMode == ReaderOverlayMode.NORMAL && (hudVisible || !settings.autoHideHud)
    val hudOverlayLock = if (overlayMode != ReaderOverlayMode.NORMAL) {
        false
    } else {
        GestureClassifier.isHudOverlayLockingPageTurns(
            autoHideHud = settings.autoHideHud,
            hudVisible = hudVisible
        )
    }
    val showHudNowPlaying = overlayMode == ReaderOverlayMode.NORMAL && hudOverlayLock && mediaTitle.isNotBlank()
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (stealthBlackoutActive) 0f else 1f,
        animationSpec = tween(durationMillis = 600),
        label = "stealthBgFade"
    )
    val pageSurfaceAlpha by animateFloatAsState(
        targetValue = when {
            overlayMode == ReaderOverlayMode.THEME_PICKER -> 0f
            overlayMode == ReaderOverlayMode.THEME_TEST -> 1f
            stealthBlackoutActive -> 0f
            showHudNowPlaying -> 0f
            hudOverlayLock -> 0.26f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (stealthBlackoutActive) 600 else 240),
        label = "pageSurfaceGreyout"
    )

    val swipeThresholdPx = with(LocalDensity.current) { 38.dp.toPx() }
    val tapSlopPx = with(LocalDensity.current) { 30.dp.toPx() }
    val topEdgeGuardPx = with(LocalDensity.current) { 4.dp.toPx() }
    val focusRequester = remember { FocusRequester() }
    val rotaryAccumulator = remember { RotaryStepAccumulator() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val ringColor by animateColorAsState(
        targetValue = when {
            !flashActive -> skin.ringIdleColor
            lastDirection == PageDirection.NEXT -> skin.nextFlashColor
            lastDirection == PageDirection.PREVIOUS -> skin.prevFlashColor
            else -> skin.ringIdleColor
        },
        animationSpec = tween(durationMillis = 220),
        label = "ringFlash"
    )

    val showTapZones = settings.controlMode == ControlMode.TAPS || settings.controlMode == ControlMode.BOTH
    val swipesEnabled = settings.controlMode == ControlMode.SWIPES || settings.controlMode == ControlMode.BOTH
    val tapsEnabled = showTapZones

    val albumArtBitmap = remember(albumArtBytes) {
        albumArtBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sizeInt ->
                surfaceSizePx = Size(sizeInt.width.toFloat(), sizeInt.height.toFloat())
            }
            .background(Color.Black)
            .onRotaryScrollEvent { event ->
                if (overlayMode == ReaderOverlayMode.THEME_PICKER) {
                    val effectiveDelta = GestureClassifier.effectiveRotaryDelta(
                        rawVerticalScrollPixels = event.verticalScrollPixels,
                        inverted = false
                    )
                    val dir = rotaryAccumulator.onScroll(deltaPx = effectiveDelta, nowMs = event.uptimeMillis)
                    if (dir != null) {
                        stepPicker(if (dir == PageDirection.NEXT) 1 else -1)
                    }
                    return@onRotaryScrollEvent true
                }
                if (overlayMode == ReaderOverlayMode.NORMAL && (!settings.rotaryEnabled || hudOverlayLock)) {
                    return@onRotaryScrollEvent false
                }
                // Enter continuous Bezel Flywheel session & refresh steady perimeter halo
                val effectiveDelta = GestureClassifier.effectiveRotaryDelta(
                    rawVerticalScrollPixels = event.verticalScrollPixels,
                    inverted = settings.invertDirection
                )
                if (effectiveDelta != 0f) {
                    val newDir = if (effectiveDelta < 0f) -1f else 1f
                    if (newDir != bezelDir) {
                        bezelDir = newDir
                        bezelBoostVel = 0f
                    }
                    bezelBoostVel = (bezelBoostVel + effectiveDelta * 1.45f).coerceIn(-165f, 165f)
                }
                bezelActivityTick++
                if (!lastTurnWasBezel) {
                    lastTurnWasBezel = true
                    flashActive = false
                    animScope.launch {
                        shaderProgress.snapTo(0f)
                        liveDrag.snapTo(0f)
                        bgFlashAlpha.snapTo(0f)
                    }
                }
                val dir = rotaryAccumulator.onScroll(
                    deltaPx = effectiveDelta,
                    nowMs = event.uptimeMillis
                )
                if (dir != null) {
                    turnOrigin = Offset(surfaceSizePx.width * 0.5f, surfaceSizePx.height * 0.5f)
                    lastTurnWasSwipe = false
                    lastTurnWasBezel = true
                    lastDirection = dir
                    lastTurnCounter++
                    if (overlayMode == ReaderOverlayMode.NORMAL) {
                        onTurnPage(dir, true)
                    }
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable()
    ) {
        if (backgroundAlpha > 0.01f) {
            val shaderAccent = if (lastDirection == PageDirection.PREVIOUS) {
                skin.prevFlashColor
            } else {
                skin.nextFlashColor
            }
            val shaderDirSign = if (lastDirection == PageDirection.PREVIOUS) -1f else 1f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = backgroundAlpha
                        renderEffect = if (lastTurnWasBezel) {
                            null
                        } else {
                            shaderPool.buildRenderEffect(
                                preset = shaderPreset,
                                widthPx = size.width,
                                heightPx = size.height,
                                originX = turnOrigin.x,
                                originY = turnOrigin.y,
                                progress = shaderProgress.value,
                                dirSign = shaderDirSign,
                                dragNormalized = liveDrag.value,
                                accentColor = shaderAccent
                            )
                        }
                    }
            ) {
                when (displayedBg) {
                    ReaderBackground.ALBUM_ART -> {
                        if (isMediaPlaying && albumArtBitmap != null) {
                            Image(
                                bitmap = albumArtBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.50f),
                                                Color.Black.copy(alpha = 0.62f),
                                                Color.Black.copy(alpha = 0.76f)
                                            )
                                        )
                                    )
                            )
                        } else {
                            val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                            AlbumArtIdleArtwork(
                                vinylAngleDeg = bgDialAngle.value + dragVal * 18f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    ReaderBackground.AMOLED_BLACK -> Unit

                    ReaderBackground.ASTRAL_COMPASS -> {
                        val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                        val outerPhase = bgDialAngle.value + dragVal * 18f
                        AstralCompassBackground(
                            outerAngleDeg = outerPhase,
                            innerAngleDeg = -0.48f * outerPhase,
                            dragNormalized = dragVal,
                            flashAlpha = if (lastTurnWasBezel) 0f else bgFlashAlpha.value,
                            accentColor = shaderAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderBackground.LIQUID_MERCURY -> {
                        val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                        LiquidMercuryBackground(
                            flowAngleDeg = bgDialAngle.value + dragVal * 18f,
                            dragNormalized = dragVal,
                            flashAlpha = 0f,
                            accentColor = shaderAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderBackground.NIGHT_EMBER -> {
                        val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                        NightEmberBackground(
                            emberPhaseDeg = bgDialAngle.value + dragVal * 18f,
                            dragNormalized = dragVal,
                            flashAlpha = 0f,
                            accentColor = shaderAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderBackground.CHRONO_BRASS -> {
                        val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                        ChronoBrassBackground(
                            chronoAngleDeg = bgDialAngle.value + dragVal * 18f,
                            dragNormalized = dragVal,
                            flashAlpha = 0f,
                            accentColor = shaderAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderBackground.SOLAR_ECLIPSE -> {
                        val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
                        SolarEclipseBackground(
                            coronaAngleDeg = bgDialAngle.value + dragVal * 18f,
                            dragNormalized = dragVal,
                            flashAlpha = 0f,
                            accentColor = shaderAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderBackground.EINK_ZEN,
                    ReaderBackground.CYBER_NEON,
                    ReaderBackground.RETRO_TERMINAL -> {
                        skin.bgDrawableRes?.let { drawableRes ->
                            val dragVal = liveDrag.value
                            val bgRotation = when (skin.motionStyle) {
                                SkinMotionStyle.ROTARY_DIAL -> bgDialAngle.value + dragVal * 18f
                                else -> 0f
                            }
                            val bgScale = when (skin.motionStyle) {
                                SkinMotionStyle.ZEN_MIST -> bgPopScale.value * 1.035f
                                else -> 1f
                            }
                            val bgShiftX = when (skin.motionStyle) {
                                SkinMotionStyle.ZEN_MIST -> dragVal * 6f
                                else -> 0f
                            }
                            Image(
                                painter = painterResource(drawableRes),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        rotationZ = bgRotation
                                        scaleX = bgScale
                                        scaleY = bgScale
                                        translationX = bgShiftX
                                    }
                            )
                            if (skin.motionStyle == SkinMotionStyle.ZEN_MIST) {
                                val w = surfaceSizePx.width.coerceAtLeast(1f)
                                val cloudPainter = painterResource(R.drawable.bg_skin_eink_zen_clouds)
                                // Foreground warm-ivory sumi-e cloud ribbon (seamless 2-tile horizontal wrap)
                                val fgOffset = (((mistPhase.value * 135f + dragVal * 42f) % w) + w) % w
                                Image(
                                    painter = cloudPainter,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = fgOffset
                                            alpha = 0.78f
                                        }
                                )
                                Image(
                                    painter = cloudPainter,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = fgOffset - w
                                            alpha = 0.78f
                                        }
                                )
                                // Deep distant mist layer (slower parallax, mirrored for organic depth)
                                val bgOffset = (((mistPhase.value * 68f + dragVal * 21f + w * 0.37f) % w) + w) % w
                                Image(
                                    painter = cloudPainter,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = bgOffset
                                            translationY = -14f
                                            scaleX = -1f
                                            alpha = 0.36f
                                        }
                                )
                                Image(
                                    painter = cloudPainter,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = bgOffset - w
                                            translationY = -14f
                                            scaleX = -1f
                                            alpha = 0.36f
                                        }
                                )
                            }
                            if (bgFlashAlpha.value > 0.005f) {
                                val flashTint = if (lastDirection == PageDirection.PREVIOUS) {
                                    skin.prevFlashColor
                                } else {
                                    skin.nextFlashColor
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    flashTint.copy(alpha = bgFlashAlpha.value * 0.45f),
                                                    flashTint.copy(alpha = bgFlashAlpha.value)
                                                )
                                            )
                                        )
                                )
                            }
                        }
                    }

                    ReaderBackground.SIMPLE -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = simpleThemeGradient(displayedSimpleColor)
                                    )
                                )
                        )
                    }
                }
            }
        }
        val latestSettings by rememberUpdatedState(settings)
        val latestSkin by rememberUpdatedState(skin)
        val latestHudVisible by rememberUpdatedState(hudVisible)
        val latestHudOverlayLock by rememberUpdatedState(hudOverlayLock)
        val latestOverlayMode by rememberUpdatedState(overlayMode)
        val latestConnectionState by rememberUpdatedState(connectionState)
        val latestSwipesEnabled by rememberUpdatedState(swipesEnabled)
        val latestTapsEnabled by rememberUpdatedState(tapsEnabled)
        val latestOnTurnPage by rememberUpdatedState(onTurnPage)
        val latestStepPicker by rememberUpdatedState(stepPicker)
        val latestApplyPicker by rememberUpdatedState({
            onSelectBackground(pickerBg, pickerSimpleColor)
            overlayMode = ReaderOverlayMode.NORMAL
        })

        // Full-screen touch surface (beneath top/bottom pills & left/right quick buttons).
        // Uses pointerInput(Unit) + rememberUpdatedState so resting fingers are NEVER dropped
        // when HUD auto-hides or state updates mid-hold.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        val downTimeMs = down.uptimeMillis
                        val centerX = size.width * 0.5f
                        val centerY = size.height * 0.5f
                        val minDim = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                        val startRadiusRatio = hypot(startPos.x - centerX, startPos.y - centerY) / (minDim * 0.5f)
                        val isRimEdgeTouch = startRadiusRatio >= 0.82f &&
                            (latestOverlayMode == ReaderOverlayMode.THEME_TEST ||
                                (latestOverlayMode == ReaderOverlayMode.NORMAL && latestSettings.rotaryEnabled && !latestHudOverlayLock))
                        var rimActivatedThisGesture = false
                        if (!isRimEdgeTouch && bezelEngaged) {
                            // Touching the center exits Bezel Mode immediately for crisp tap/swipe
                            bezelEngaged = false
                            bezelBoostVel = 0f
                        }
                        val canRestingBreath = !isRimEdgeTouch &&
                            (latestOverlayMode == ReaderOverlayMode.THEME_TEST ||
                                (latestOverlayMode == ReaderOverlayMode.NORMAL && !latestHudOverlayLock))
                        if (canRestingBreath) {
                            restingFingerPressed = true
                            restingFingerTick++
                        }
                        var maxDragDist = 0f
                        var swipeFired = false
                        var pageSwipeDirection: PageDirection? = null
                        var multiTouchCancelled = false

                        try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                multiTouchCancelled = true
                                restingFingerPressed = false
                            }
                            if (multiTouchCancelled) {
                                event.changes.forEach { it.consume() }
                                if (abs(liveDrag.value) > 0.01f) {
                                    animScope.launch {
                                        liveDrag.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 240f))
                                    }
                                }
                                if (event.changes.none { it.pressed }) {
                                    break
                                }
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            val dist = hypot(dx, dy)
                            if (dist > maxDragDist) {
                                maxDragDist = dist
                            }

                            val curSettings = latestSettings
                            val curSkin = latestSkin
                            val curHudVisible = latestHudVisible
                            val curHudLock = latestHudOverlayLock
                            val curOverlay = latestOverlayMode
                            val curConn = latestConnectionState
                            val curSwipes = latestSwipesEnabled
                            val curTaps = latestTapsEnabled

                            // Dedicated Apple-Watch-style Theme Picker carousel gestures
                            if (curOverlay == ReaderOverlayMode.THEME_PICKER) {
                                if (!swipeFired && abs(dx) >= swipeThresholdPx && abs(dx) > abs(dy) * 1.15f) {
                                    swipeFired = true
                                    change.consume()
                                    latestStepPicker(if (dx < 0f) 1 else -1)
                                } else if (swipeFired) {
                                    change.consume()
                                }
                                if (!change.pressed) {
                                    val isGenuineRelease = event.type == PointerEventType.Release && change.changedToUp()
                                    if (isGenuineRelease && !swipeFired && maxDragDist <= tapSlopPx) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val fx = startPos.x / w
                                        val fy = startPos.y / h
                                        when {
                                            fx < 0.24f -> latestStepPicker(-1)
                                            fx > 0.76f -> latestStepPicker(1)
                                            fy in 0.24f..0.74f -> latestApplyPicker()
                                        }
                                    }
                                    break
                                }
                                continue
                            }

                            val isTestMode = curOverlay == ReaderOverlayMode.THEME_TEST
                            val effectiveSwipes = isTestMode || curSwipes
                            val effectiveTaps = isTestMode || curTaps
                            val holdElapsedMs = (change.uptimeMillis - downTimeMs).coerceAtLeast(0L)
                            if (isRimEdgeTouch && !rimActivatedThisGesture) {
                                val curRadiusRatio = hypot(change.position.x - centerX, change.position.y - centerY) / (minDim * 0.5f)
                                if (curRadiusRatio >= 0.78f && (dist > 10f || holdElapsedMs >= 160L)) {
                                    rimActivatedThisGesture = true
                                    rimTouchActive = true
                                    lastTurnWasBezel = true
                                }
                            }

                            // Continuous interactive follow: 20px deadzone ignores natural fingertip settle/tremor
                            // so resting fingers NEVER jitter back-and-forth or cancel the 3s living glide.
                            val dragDeadzonePx = 20f
                            val allowHorizontalFollow = !curHudLock &&
                                (effectiveSwipes || (effectiveTaps && curSettings.tapZoneLayout == TapZoneLayout.ALL_NEXT)) &&
                                (pageSwipeDirection != null ||
                                    (!swipeFired && GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs) &&
                                        abs(dx) > abs(dy) * 1.15f && abs(dx) > dragDeadzonePx))
                            if (allowHorizontalFollow) {
                                restingFingerPressed = false
                                if (lastTurnWasBezel) lastTurnWasBezel = false
                                val followSign = if (curSettings.invertDirection) -1f else 1f
                                val effectiveDx = when {
                                    dx > dragDeadzonePx -> dx - dragDeadzonePx
                                    dx < -dragDeadzonePx -> dx + dragDeadzonePx
                                    else -> 0f
                                }
                                val norm = tanh(((effectiveDx * followSign) / (swipeThresholdPx * 2.2f)).toDouble()).toFloat()
                                animScope.launch { liveDrag.snapTo(norm) }
                            } else if (!swipeFired && !GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs) && abs(liveDrag.value) > 0.01f) {
                                // Resting finger entered hold window -> settle live drag gently to 0
                                animScope.launch { liveDrag.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 220f)) }
                            }

                            if (!swipeFired) {
                                if (GestureClassifier.canTriggerSwipeAfterHold(holdElapsedMs)) {
                                    if (isTestMode && (GestureClassifier.isRevealHudSwipe(
                                            dx = dx,
                                            dy = dy,
                                            thresholdPx = swipeThresholdPx,
                                            startY = startPos.y,
                                            heightPx = size.height.toFloat()
                                        ) || GestureClassifier.isHideHudSwipe(dx, dy, swipeThresholdPx))
                                    ) {
                                        swipeFired = true
                                        change.consume()
                                        animScope.launch { liveDrag.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 240f)) }
                                        overlayMode = ReaderOverlayMode.THEME_PICKER
                                    } else if (!isTestMode && curSettings.autoHideHud && !curHudVisible && GestureClassifier.isRevealHudSwipe(
                                            dx = dx,
                                            dy = dy,
                                            thresholdPx = swipeThresholdPx,
                                            startY = startPos.y,
                                            heightPx = size.height.toFloat()
                                        )
                                    ) {
                                        swipeFired = true
                                        change.consume()
                                        animScope.launch { liveDrag.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 240f)) }
                                        hudVisible = true
                                        hudActivityTick++
                                    } else if (!isTestMode && curHudLock && GestureClassifier.isHideHudSwipe(dx, dy, swipeThresholdPx)) {
                                        swipeFired = true
                                        change.consume()
                                        animScope.launch { liveDrag.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 240f)) }
                                        if (curConn is ConnectionState.Connected) {
                                            hudVisible = false
                                        }
                                    } else if (!curHudLock && (effectiveSwipes || (effectiveTaps && curSettings.tapZoneLayout == TapZoneLayout.ALL_NEXT))) {
                                        val swipeDir = if (isTestMode || curSettings.autoHideHud || !curSwipes) {
                                            GestureClassifier.classifyHorizontalSwipe(
                                                dx = dx,
                                                dy = dy,
                                                thresholdPx = swipeThresholdPx,
                                                inverted = curSettings.invertDirection
                                            )
                                        } else {
                                            GestureClassifier.classifySwipe(
                                                dx = dx,
                                                dy = dy,
                                                thresholdPx = swipeThresholdPx,
                                                inverted = curSettings.invertDirection
                                            )
                                        }
                                        if (swipeDir != null) {
                                            swipeFired = true
                                            pageSwipeDirection = swipeDir
                                            change.consume()
                                            turnOrigin = Offset(
                                                (startPos.x + change.position.x) * 0.5f,
                                                (startPos.y + change.position.y) * 0.5f
                                            )
                                            lastTurnWasSwipe = true
                                            lastTurnWasBezel = false
                                            lastDirection = swipeDir
                                            lastTurnCounter++
                                            if (!isTestMode) {
                                                latestOnTurnPage(swipeDir, false)
                                            }
                                        }
                                    }
                                }
                            } else {
                                change.consume()
                            }

                            if (!change.pressed) {
                                val firedDir = pageSwipeDirection
                                if (firedDir != null) {
                                    // Seamless 0px-jump handoff on finger release: bake drag into dial/clouds
                                    // and softly coast forward with inertia!
                                    val dirSign = if (firedDir == PageDirection.PREVIOUS) -1f else 1f
                                    animScope.launch {
                                        val curDrag = liveDrag.value
                                        when (curSkin.motionStyle) {
                                            SkinMotionStyle.ROTARY_DIAL -> {
                                                val baked = bgDialAngle.value + curDrag * 18f
                                                bgDialAngle.snapTo(baked)
                                                liveDrag.snapTo(0f)
                                                bgDialAngle.animateTo(
                                                    targetValue = baked + dirSign * 9f,
                                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 160f)
                                                )
                                            }

                                            SkinMotionStyle.ZEN_MIST -> {
                                                val baked = mistPhase.value + curDrag * (42f / 135f)
                                                mistPhase.snapTo(baked)
                                                liveDrag.snapTo(0f)
                                                mistPhase.animateTo(
                                                    targetValue = baked + dirSign * 0.22f,
                                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 105f)
                                                )
                                            }

                                            else -> {
                                                liveDrag.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                                                )
                                            }
                                        }
                                    }
                                } else if (abs(liveDrag.value) > 0.005f) {
                                    animScope.launch {
                                        liveDrag.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 240f))
                                    }
                                }
                                val isGenuineRelease = event.type == PointerEventType.Release && change.changedToUp()
                                val holdDurationMs = (change.uptimeMillis - downTimeMs).coerceAtLeast(0L)
                                val isTap = GestureClassifier.isTapRelease(
                                    maxDragDistPx = maxDragDist,
                                    tapSlopPx = tapSlopPx,
                                    holdDurationMs = holdDurationMs
                                )
                                if (isGenuineRelease && !swipeFired && isTap) {
                                    if (!isTestMode && curHudLock) {
                                        // Tap on dimmed empty background dismisses HUD straight back to reading
                                        if (curConn is ConnectionState.Connected) {
                                            hudVisible = false
                                        }
                                    } else if (effectiveTaps && startPos.y >= topEdgeGuardPx) {
                                        val tapDir = GestureClassifier.classifyTapZone(
                                            tapX = startPos.x,
                                            widthPx = size.width.toFloat(),
                                            tapY = startPos.y,
                                            heightPx = size.height.toFloat(),
                                            layout = curSettings.tapZoneLayout
                                        )
                                        turnOrigin = startPos
                                        lastTurnWasSwipe = false
                                        lastTurnWasBezel = false
                                        lastDirection = tapDir
                                        lastTurnCounter++
                                        if (!isTestMode) {
                                            latestOnTurnPage(tapDir, false)
                                        }
                                    }
                                }
                                break
                            }
                        }
                        } finally {
                            restingFingerPressed = false
                            if (rimActivatedThisGesture) {
                                rimTouchActive = false
                            }
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(pageSurfaceAlpha)
            ) {
                // Subtle OLED border ring & steady Bezel halo
                val primaryGlyphColor = skin.primaryColor
                val secondaryGlyphColor = skin.secondaryColor
                val dividerLineColor = Color(0xFF334155)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (showTapZones) {
                        when (settings.tapZoneLayout) {
                            TapZoneLayout.ALL_NEXT -> Unit

                            TapZoneLayout.TOP_BOTTOM -> {
                                val splitY = size.height * 0.34f
                                drawLine(
                                    color = dividerLineColor,
                                    start = Offset(size.width * 0.22f, splitY),
                                    end = Offset(size.width * 0.78f, splitY),
                                    strokeWidth = 2f
                                )
                            }

                            TapZoneLayout.LEFT_RIGHT -> {
                                val splitX = size.width * 0.32f
                                drawLine(
                                    color = dividerLineColor,
                                    start = Offset(splitX, size.height * 0.24f),
                                    end = Offset(splitX, size.height * 0.76f),
                                    strokeWidth = 2f
                                )
                            }

                            TapZoneLayout.RIGHT_LEFT -> {
                                val splitX = size.width * 0.68f
                                drawLine(
                                    color = dividerLineColor,
                                    start = Offset(splitX, size.height * 0.24f),
                                    end = Offset(splitX, size.height * 0.76f),
                                    strokeWidth = 2f
                                )
                            }
                        }
                    }
                    val bezelHalo = bezelGlowAlpha.value
                    if (bezelHalo > 0.005f) {
                        // Steady, non-blinking Bezel Mode perimeter halo while rim is engaged
                        drawCircle(
                            color = skin.nextFlashColor.copy(alpha = 0.16f * bezelHalo),
                            radius = size.minDimension / 2f - 6f,
                            style = Stroke(width = 14f)
                        )
                        drawCircle(
                            color = skin.nextFlashColor.copy(alpha = 0.58f * bezelHalo),
                            radius = size.minDimension / 2f - 3f,
                            style = Stroke(width = 3.5f)
                        )
                    } else if (ringColor != Color.Transparent) {
                        drawCircle(
                            color = ringColor,
                            radius = size.minDimension / 2f - 4f,
                            style = Stroke(width = if (flashActive) 5f else 2f)
                        )
                    }
                }

                // Center subtle visual guide
                if (showTapZones && settings.tapZoneLayout == TapZoneLayout.ALL_NEXT) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer {
                                translationX = liveDrag.value * 8f
                                scaleX = turnScale.value
                                scaleY = turnScale.value
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = "Next",
                            tint = if (flashActive && lastDirection == PageDirection.NEXT) {
                                skin.nextFlashColor
                            } else {
                                primaryGlyphColor
                            },
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = skin.nextLabel,
                            color = if (flashActive && lastDirection == PageDirection.NEXT) {
                                skin.nextFlashColor
                            } else {
                                primaryGlyphColor
                            },
                            fontSize = 11.sp,
                            fontFamily = skin.fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val prevHint = if (settings.invertDirection) "SWIPE → PREV" else "SWIPE ← PREV"
                        Text(
                            text = prevHint,
                            color = if (flashActive && lastDirection == PageDirection.PREVIOUS) {
                                skin.prevFlashColor
                            } else {
                                secondaryGlyphColor
                            },
                            fontSize = 8.sp,
                            fontFamily = skin.fontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else if (showTapZones && settings.tapZoneLayout == TapZoneLayout.TOP_BOTTOM) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.weight(0.28f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "PREV",
                                color = if (flashActive && lastDirection == PageDirection.PREVIOUS) {
                                    skin.prevFlashColor
                                } else {
                                    secondaryGlyphColor
                                },
                                fontSize = 10.sp,
                                fontFamily = skin.fontFamily,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier.weight(0.72f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.scale(turnScale.value),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Next",
                                    tint = if (flashActive && lastDirection == PageDirection.NEXT) {
                                        skin.nextFlashColor
                                    } else {
                                        primaryGlyphColor
                                    },
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (settings.controlMode == ControlMode.BOTH) "TAP / SWIPE" else skin.nextLabel,
                                    color = primaryGlyphColor,
                                    fontSize = 10.sp,
                                    fontFamily = skin.fontFamily,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else if (showTapZones && settings.tapZoneLayout == TapZoneLayout.RIGHT_LEFT) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(0.68f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.scale(turnScale.value),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Next",
                                    tint = if (flashActive && lastDirection == PageDirection.NEXT) {
                                        skin.nextFlashColor
                                    } else {
                                        primaryGlyphColor
                                    },
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = if (settings.controlMode == ControlMode.BOTH) "TAP / SWIPE" else skin.nextLabel,
                                    color = primaryGlyphColor,
                                    fontSize = 10.sp,
                                    fontFamily = skin.fontFamily,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Box(
                            modifier = Modifier.weight(0.32f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_left),
                                    contentDescription = "Previous",
                                    tint = if (flashActive && lastDirection == PageDirection.PREVIOUS) {
                                        skin.prevFlashColor
                                    } else {
                                        secondaryGlyphColor
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "PREV",
                                    color = secondaryGlyphColor,
                                    fontSize = 9.sp,
                                    fontFamily = skin.fontFamily,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else if (showTapZones) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(0.32f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_left),
                                contentDescription = "Previous",
                                tint = if (flashActive && lastDirection == PageDirection.PREVIOUS) {
                                    skin.prevFlashColor
                                } else {
                                    secondaryGlyphColor
                                },
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "PREV",
                                color = secondaryGlyphColor,
                                fontSize = 9.sp,
                                fontFamily = skin.fontFamily,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.weight(0.68f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.scale(turnScale.value),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = "Next",
                                tint = if (flashActive && lastDirection == PageDirection.NEXT) {
                                    skin.nextFlashColor
                                } else {
                                    primaryGlyphColor
                                },
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = if (settings.controlMode == ControlMode.BOTH) "TAP / SWIPE" else skin.nextLabel,
                                color = primaryGlyphColor,
                                fontSize = 10.sp,
                                fontFamily = skin.fontFamily,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            } else if (settings.controlMode == ControlMode.BUTTONS_ONLY) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .scale(turnScale.value),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            flashActive && lastDirection == PageDirection.NEXT -> skin.nextLabel
                            flashActive && lastDirection == PageDirection.PREVIOUS -> "PREV"
                            else -> "TOUCH LOCKED"
                        },
                        color = when {
                            flashActive && lastDirection == PageDirection.NEXT -> skin.nextFlashColor
                            flashActive && lastDirection == PageDirection.PREVIOUS -> skin.prevFlashColor
                            else -> primaryGlyphColor
                        },
                        fontSize = 12.sp,
                        fontFamily = skin.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (settings.rotaryEnabled) "BACK KEY · BEZEL" else "BACK KEY",
                        color = secondaryGlyphColor,
                        fontSize = 9.sp,
                        fontFamily = skin.fontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .scale(turnScale.value),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_left),
                            contentDescription = null,
                            tint = if (flashActive && lastDirection == PageDirection.PREVIOUS) {
                                skin.prevFlashColor
                            } else {
                                secondaryGlyphColor
                            },
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = when {
                                flashActive && lastDirection == PageDirection.NEXT -> skin.nextLabel
                                flashActive && lastDirection == PageDirection.PREVIOUS -> "PREV"
                                else -> "SWIPE"
                            },
                            color = when {
                                flashActive && lastDirection == PageDirection.NEXT -> skin.nextFlashColor
                                flashActive && lastDirection == PageDirection.PREVIOUS -> skin.prevFlashColor
                                else -> primaryGlyphColor
                            },
                            fontSize = 13.sp,
                            fontFamily = skin.fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = if (flashActive && lastDirection == PageDirection.NEXT) {
                                skin.nextFlashColor
                            } else {
                                secondaryGlyphColor
                            },
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            }
        }

        // Top Arc: [Settings ⚙]  [● Go7]  [Media ♪]
        val (dotColor, statusText) = when (connectionState) {
            is ConnectionState.Connected -> Color(0xFF22C55E) to connectionState.name
            is ConnectionState.Connecting -> Color(0xFFF59E0B) to "Connect…"
            ConnectionState.Disconnected -> Color(0xFF64748B) to "Connect"
        }

        // Minimal Zen indicator when HUD is auto-hidden: bottom swipe-up handle only
        // (no top green dot — HUD stays open automatically whenever disconnected).
        if (overlayMode == ReaderOverlayMode.NORMAL && hudAlpha < 0.35f) {
            val handleVisibility = if (stealthBlackoutActive) 0.22f else 0.55f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 11.dp)
                    .alpha(1f - hudAlpha)
                    .width(28.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF64748B).copy(alpha = handleVisibility))
            )
        }

        if (hudAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 13.dp, start = 18.dp, end = 18.dp)
                    .alpha(hudAlpha),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF11151E))
                        .border(1.dp, Color(0xFF1F2937), CircleShape)
                        .clickable(enabled = hudInteractive) {
                            hudActivityTick++
                            onOpenSettings()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Settings",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 88.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF11151E))
                        .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(50))
                        .clickable(enabled = hudInteractive) {
                            hudActivityTick++
                            onOpenDevices()
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF11151E))
                        .border(
                            width = 1.dp,
                            color = if (isMediaPlaying) Color(0xFF1DB954) else Color(0xFF1F2937),
                            shape = CircleShape
                        )
                        .clickable(enabled = hudInteractive) {
                            hudActivityTick++
                            onOpenMedia()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = "Media",
                        tint = if (isMediaPlaying) Color(0xFF1DB954) else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Center Now-Playing readout in HUD (non-interactive, replaces dimmed NEXT when music is active;
            // swipe-down and center tap still pass straight through to dismiss HUD).
            if (showHudNowPlaying && !layoutBadgeVisible) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                        .alpha(hudAlpha),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mediaTitle,
                        color = Color(0xFFF1F5F9),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mediaArtist.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = mediaArtist,
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Middle-left (9 o'clock): Quick Layout Switcher [All Next -> Right-hand -> Left-hand]
            // Center of screen stays 100% empty so swipe-down to close HUD never hits a button.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp)
                    .alpha(hudAlpha)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF11151E))
                    .border(
                        width = 1.dp,
                        color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .clickable(enabled = hudInteractive) {
                        hudActivityTick++
                        onCycleLayout()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_layout),
                    contentDescription = "Switch layout",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(17.dp)
                )
            }

            // Middle-right (3 o'clock): Quick Theme Carousel & Offline Test Mode
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .alpha(hudAlpha)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF11151E))
                    .border(
                        width = 1.dp,
                        color = skin.nextFlashColor.copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .clickable(enabled = hudInteractive) {
                        hudActivityTick++
                        pickerBg = settings.readerBackground
                        pickerSimpleColor = settings.simpleThemeColor
                        overlayMode = ReaderOverlayMode.THEME_PICKER
                        lastTurnWasBezel = true
                        animScope.launch {
                            shaderProgress.snapTo(0f)
                            liveDrag.snapTo(0f)
                            bgFlashAlpha.snapTo(0f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_theme_palette),
                    contentDescription = "Switch theme",
                    tint = skin.nextFlashColor,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Bottom Arc: Clean Quick [Play/Pause] + [Next Track ⏭]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .alpha(hudAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF11151E))
                        .border(
                            width = 1.dp,
                            color = if (isMediaPlaying) Color(0xFF1DB954).copy(alpha = 0.6f) else Color(0xFF1F2937),
                            shape = CircleShape
                        )
                        .clickable(enabled = hudInteractive) {
                            hudActivityTick++
                            onMediaPlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(if (isMediaPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (isMediaPlaying) "Pause" else "Play",
                        tint = if (isMediaPlaying) Color(0xFF1DB954) else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF11151E))
                        .border(1.dp, Color(0xFF283548), RoundedCornerShape(50))
                        .clickable(enabled = hudInteractive) {
                            hudActivityTick++
                            onMediaNextTrack()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = "Next track",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Live Theme Carousel Overlay (swipe left/right or spin bezel; tap center/Apply or Test offline)
        if (overlayMode == ReaderOverlayMode.THEME_PICKER) {
            val idx = allBackgrounds.indexOf(pickerBg).coerceAtLeast(0)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xD90B111E))
                        .border(1.dp, skin.nextFlashColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (pickerBg == ReaderBackground.SIMPLE) {
                            "${pickerBg.label} · ${pickerSimpleColor.label}"
                        } else {
                            pickerBg.label
                        },
                        color = Color(0xFFF8FAFC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${idx + 1}/${allBackgrounds.size}",
                        color = skin.secondaryColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Left / right carousel chevron hints
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x990B111E))
                    .clickable { stepPicker(-1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = "Previous theme",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x990B111E))
                    .clickable { stepPicker(1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = "Next theme",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.size(16.dp)
                )
            }

            // Subtle center hint + inline 4-color swatches when Simple theme is selected
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (pickerBg == ReaderBackground.ALBUM_ART && (!isMediaPlaying || albumArtBitmap == null)) {
                        "SPOTIFY LIVE COVER"
                    } else {
                        "SWIPE · TAP APPLY"
                    },
                    color = skin.secondaryColor.copy(alpha = 0.78f),
                    fontSize = 8.sp,
                    letterSpacing = 1.0.sp
                )
                if (pickerBg == ReaderBackground.SIMPLE) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xB30B111E))
                            .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SimpleThemeColor.entries.forEach { swatch ->
                            val swatchColor = simpleThemeSwatchColor(swatch)
                            val selected = swatch == pickerSimpleColor
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 20.dp else 16.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.30f),
                                        shape = CircleShape
                                    )
                                    .clickable { pickerSimpleColor = swatch }
                            )
                        }
                    }
                }
            }

            // Bottom action pills: [Test] (offline interactive preview) + [Apply]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xD911151E))
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(50))
                        .clickable {
                            lastTurnWasBezel = false
                            overlayMode = ReaderOverlayMode.THEME_TEST
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Test",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(skin.nextFlashColor.copy(alpha = 0.24f))
                        .border(1.dp, skin.nextFlashColor.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .clickable {
                            onSelectBackground(pickerBg, pickerSimpleColor)
                            overlayMode = ReaderOverlayMode.NORMAL
                        }
                        .padding(horizontal = 15.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Offline Interactive Animation Test Mode Header (tap to return to Theme Picker)
        if (overlayMode == ReaderOverlayMode.THEME_TEST) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC0B111E))
                    .border(1.dp, skin.nextFlashColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable {
                        overlayMode = ReaderOverlayMode.THEME_PICKER
                    }
                    .padding(horizontal = 11.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(skin.nextFlashColor)
                )
                Text(
                    text = "TEST · Done",
                    color = Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Brief non-interactive badge confirming the newly selected layout
        if (layoutBadgeVisible && overlayMode == ReaderOverlayMode.NORMAL) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xE60B1120))
                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_layout),
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = settings.tapZoneLayout.shortLabel,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun AlbumArtIdleArtwork(
    vinylAngleDeg: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dim = minOf(w, h)
        if (dim <= 1f) return@Canvas
        val cx = w * 0.5f
        val cy = h * 0.5f
        val half = dim * 0.5f
        val center = Offset(cx, cy)

        // Subtle Spotify-emerald ambient aura around pure OLED center
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color.Black,
                    0.60f to Color.Black,
                    0.76f to Color(0xFF0A2216),
                    0.92f to Color(0xFF103824),
                    1.00f to Color(0xFF030A06)
                ),
                center = center,
                radius = half
            ),
            radius = half,
            center = center
        )

        // Rotating vinyl micro-grooves + acoustic spectrum ticks (reacts to bezel & swipes)
        rotate(degrees = vinylAngleDeg, pivot = center) {
            val grooveFractions = floatArrayOf(0.66f, 0.71f, 0.76f, 0.81f, 0.86f, 0.91f)
            for (i in grooveFractions.indices) {
                val r = half * grooveFractions[i]
                drawCircle(
                    color = if (i % 2 == 0) {
                        Color(0xFF1DB954).copy(alpha = 0.14f)
                    } else {
                        Color(0xFF94A3B8).copy(alpha = 0.09f)
                    },
                    radius = r,
                    center = center,
                    style = Stroke(width = if (i == 2 || i == 4) 1.5f else 1f)
                )
            }

            // Dual specular sheen arcs like light catching a dark vinyl record
            val grooveArcR = half * 0.79f
            val arcTopLeft = Offset(cx - grooveArcR, cy - grooveArcR)
            val arcSize = Size(grooveArcR * 2f, grooveArcR * 2f)
            drawArc(
                color = Color(0xFF1DB954).copy(alpha = 0.34f),
                startAngle = -142f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = half * 0.085f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF38BDF8).copy(alpha = 0.20f),
                startAngle = 38f,
                sweepAngle = 48f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = half * 0.075f, cap = StrokeCap.Round)
            )

            // Crisp outer equalizer ticks around the perimeter
            val tickOuter = half * 0.965f
            for (i in 0 until 60) {
                val rad = (i * 6.0) * PI / 180.0
                val wave = 0.5f + 0.5f * sin(i * 0.65).toFloat()
                val tickLen = half * (0.018f + 0.028f * wave)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val isMajor = i % 5 == 0
                drawLine(
                    color = if (isMajor) {
                        Color(0xFF1DB954).copy(alpha = 0.68f)
                    } else {
                        Color(0xFF86EFAC).copy(alpha = 0.24f)
                    },
                    start = Offset(cx + cosA * (tickOuter - tickLen), cy + sinA * (tickOuter - tickLen)),
                    end = Offset(cx + cosA * tickOuter, cy + sinA * tickOuter),
                    strokeWidth = if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Clean inner vinyl label ring framing the pure OLED black reading core
        drawCircle(
            color = Color.Black,
            radius = half * 0.608f,
            center = center
        )
        drawCircle(
            color = Color(0xFF1DB954).copy(alpha = 0.38f),
            radius = half * 0.612f,
            center = center,
            style = Stroke(width = 1.6f)
        )
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true, name = "Swipes Connected")
@Composable
fun ReaderScreenSwipesPreview() {
    MaterialTheme {
        ReaderScreen(
            connectionState = ConnectionState.Connected("AA:BB:CC", "BOOX Go 7"),
            settings = TurnerSettings(controlMode = ControlMode.SWIPES, keyPreset = KeyPreset.VOLUME),
            isMediaPlaying = true,
            onTurnPage = { _, _ -> true },
            onMediaPlayPause = {},
            onMediaNextTrack = {},
            onOpenDevices = {},
            onOpenMedia = {},
            onOpenSettings = {}
        )
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true, name = "Taps Mode")
@Composable
fun ReaderScreenTapsPreview() {
    MaterialTheme {
        ReaderScreen(
            connectionState = ConnectionState.Connected("AA:BB:CC", "BOOX Go 7"),
            settings = TurnerSettings(controlMode = ControlMode.TAPS, keyPreset = KeyPreset.PAGE),
            isMediaPlaying = false,
            onTurnPage = { _, _ -> true },
            onMediaPlayPause = {},
            onMediaNextTrack = {},
            onOpenDevices = {},
            onOpenMedia = {},
            onOpenSettings = {}
        )
    }
}
