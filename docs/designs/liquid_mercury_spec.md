# Liquid Mercury

## Section 1 — Visual and motion design

Target: Boox Turner, Galaxy Watch 7, 480 × 480 round AMOLED, 340 dpi, Wear OS 6 / API 36. All dimensions below are physical pixels at 480; scale uniformly by `minDim / 480`. Bitmap assets: **0 KB**. This is a procedural material study, not a reproduction of an Apple asset.

The face is a quiet pool of black surrounded by a heavy, sculpted mercury torus. An asymmetric dark gunmetal silhouette carries broad graphite reflections, narrow silver ribbons, and sharp pearl edges. Three small satellite beads and two tapering meniscus arcs counter-flow inside the torus. No ticks, numerals, neon bloom, or permanent center illumination. Reflections should look like elongated softbox lights reflected in metal, with abrupt black-to-silver transitions, rather than a uniformly luminous ring.

### Geometry and OLED contract

- Background is opaque `#000000`. The entire `r < 0.30 * minDim` disk (144 px radius) is black at rest, on drag, and on bezel rotation. Canvas explicitly repaints a slightly larger 146 px radius black safety disk last. Glyphs and HUD are separate foreground layers above this background.
- Main body occupies approximately 174–232 px radius (`0.36..0.484 * minDim`); its outer two/three-lobe silhouette and inner meniscus have different curvature. Bright ribbons occupy 188–225 px; reflections are tapered polygons, not broad glowing strokes. Maximum art extent is below 235.2 px (`0.49 * minDim`), leaving a physical edge margin.
- Satellite beads and fine arcs live at 162–174 px, outside the protected center. No blur, shadow layer, noise texture, or bitmap decoding is used.
- The requested touch ripple is the **only temporary exception** to the black-center rule: narrow silver crests cross the black background during a committed tap/swipe animation. Foreground text/HUD never enter the shader layer and remain sharp. At progress endpoints and during idle the center returns exactly to black.

### Palette: exact ReaderSkinStyle branch

Place this branch inside `resolveSkinStyle`; it uses the private types already in ReaderScreen.kt:

```kotlin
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
```

Keep the existing `SWIPE <- PREV` wording and pill layout. Primary chrome: `#B8C6D2`; specular peaks: `#F0F6FA`; deep body: `#10171E` / `#293640`. Warm PREV color is a restrained champagne/rose reflection, never a full pink wash.

### Continuous phase and interaction ownership

`flowAngleDeg` is an unwrapped signed phase, not a normalized heading. Positive means clockwise in Canvas coordinates. Advance accepted NEXT by +18°, PREV by −18°; map rotary delta continuously to the same phase, including between page thresholds. The existing rotary accumulator remains the sole owner of page events and haptics. This background emits neither.

Maintain a committed phase and a live drag contribution (`18f * dragNormalized`). On release, start the settle animation from the currently displayed sum and animate to committed phase plus the accepted page step; do not zero live drag before transferring its contribution. On cancellation settle back to committed phase. Interrupted animations restart from their current visible value. Rebase only at rest if needed for Float precision, using a common **3600°** period for all layer ratios below, never a 360° modulo before applying ratios.

Body lobes flow at 1.0 × phase; inset metallic bands at 0.7 × phase and −0.4 × phase; satellite menisci at −0.6 × phase. Geometry is precomputed and transforms produce continuous relative motion. There is no wall-clock animation, infinite transition, idle breathing, or idle invalidation timer. Drag magnitude only raises the rim catchlight, never changes central black.

Tap/swipe: 620 ms suggested shader progress 0→1 with linear progress (shader owns envelope); phase settles over about 240 ms with a smooth decelerating tween. No full-screen flash overlay. Keep `flashAlpha` at 0 for normal integration; it is a supported low-amplitude rim accent input if an existing shared transition needs it. Reduced motion: set phase immediately, suppress shader and label bounce; preserve page action and its existing haptic.

Bezel: cancel any in-flight touch shader/flash before changing phase; set `renderEffect = null`, `dragNormalized = 0f`, `flashAlpha = 0f`. Only smooth Canvas geometry moves. Do not call the tap/swipe flash or feedback path a second time. Touch-origin recording must reset bezel ownership at the next actual touch; a stale `lastTurnWasBezel` must not suppress a new live drag. All state changes occur together to avoid a one-frame burst.

Performance contract: no custom shader is attached at rest or during bezel turns. This is zero **incremental idle shader** cost, not a claim that the display/compositor consumes zero power. Canvas records static art while idle. The implementation allocates paths/brushes once per remembered background and performs only transforms and draw calls per frame; first-use shader/path caching and Compose internals still need on-device profiling. Target 60 fps / 16.67 ms frame budget; do not claim it measured until Watch 7 verification.

## Section 2 — Complete LiquidMercuryCanvas.kt

Copy the following block as a new file in the existing UI package. All brush coordinates and geometry use a centered 480 px reference space. Mutable Path objects are instance-owned by `remember`, constructed once and never mutated during drawing. Sampling tables are unnecessary at runtime because all curve tessellation happens in construction. Polygon chord error at 256 points is below 0.02 px on the outer ring; anti-aliasing is provided by Canvas.

```kotlin
package com.andykrd.booxturner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun mercuryPoint(angle: Double, radius: Float): Offset = Offset(
    (cos(angle) * radius).toFloat(),
    (sin(angle) * radius).toFloat()
)

// EvenOdd gives a real hole, including for the clipping contour.
private fun mercuryAnnulus(): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (edge in 0..1) {
        for (i in 0 until 256) {
            val a = i * (2.0 * PI / 256.0)
            val r = if (edge == 0) {
                228f + (2.8 * sin(3.0 * a + 0.4) + 1.2 * cos(2.0 * a)).toFloat()
            } else {
                177f + (2.1 * sin(3.0 * a - 0.7) + 1.0 * cos(2.0 * a)).toFloat()
            }
            val point = mercuryPoint(a, r)
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
}

// Closed tapered reflection; width is HALF-width at the center of the ribbon.
private fun mercuryRibbon(
    startDegrees: Float,
    sweepDegrees: Float,
    radius: Float,
    width: Float,
    bend: Float
): Path = Path().apply {
    for (side in 0..1) {
        for (j in 0..96) {
            val i = if (side == 0) j else 96 - j
            val t = i / 96.0
            val a = (startDegrees + sweepDegrees * t) * PI / 180.0
            val taper = sin(PI * t).toFloat()
            val mid = radius + bend * sin(2.0 * PI * t).toFloat()
            val r = mid + (if (side == 0) 1f else -1f) * width * taper
            val point = mercuryPoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

private class MercuryGeometry {
    val body = mercuryAnnulus()
    val broad = mercuryRibbon(-155f, 151f, 207f, 13f, 4f)
    val darkCut = mercuryRibbon(-148f, 139f, 210f, 5f, 4f)
    val silver = mercuryRibbon(-148f, 128f, 201f, 3.2f, 4f)
    val whiteEdge = mercuryRibbon(-141f, 111f, 198f, 0.72f, 4f)
    val backReflection = mercuryRibbon(35f, 99f, 215f, 5.2f, -3f)
    val backEdge = mercuryRibbon(39f, 85f, 219f, 0.85f, -3f)
    val outerLip = mercuryRibbon(187f, 124f, 226f, 0.85f, 0.7f)
    val innerLip = mercuryRibbon(-53f, 100f, 181f, 0.75f, 0.8f)
    val meniscusA = mercuryRibbon(12f, 55f, 169f, 1.4f, 1.8f)
    val meniscusB = mercuryRibbon(195f, 35f, 165f, 0.8f, -1.2f)
    val beadPositions = arrayOf(
        mercuryPoint(83.0 * PI / 180.0, 170f),
        mercuryPoint(181.0 * PI / 180.0, 166f),
        mercuryPoint(309.0 * PI / 180.0, 171f)
    )
    val beadRadii = floatArrayOf(2.8f, 1.8f, 2.2f)
    val gunmetal = Brush.radialGradient(
        0.00f to Color(0xFF080C11),
        0.73f to Color(0xFF080C11),
        0.77f to Color(0xFF53616D),
        0.81f to Color(0xFF10171E),
        0.86f to Color(0xFF293640),
        0.94f to Color(0xFF10171E),
        0.975f to Color(0xFF6D7C88),
        1.00f to Color(0xFF111820),
        center = Offset.Zero,
        radius = 233f
    )
    val reflection = Brush.linearGradient(
        0.00f to Color(0xFF34424D),
        0.25f to Color(0xFFA9B8C6),
        0.43f to Color(0xFFE7F0F6),
        0.55f to Color(0xFF7C8D9B),
        0.73f to Color(0xFF29343F),
        1.00f to Color(0xFFBAC8D4),
        start = Offset(-220f, -180f),
        end = Offset(220f, 130f)
    )
}

@Composable
internal fun LiquidMercuryBackground(
    flowAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { MercuryGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f) return@Canvas
        // Reduce each layer AFTER multiplying the unwrapped phase.
        // Double intermediates avoid unnecessarily losing rotation precision.
        val phase = if (flowAngleDeg.isFinite()) flowAngleDeg.toDouble() else 0.0
        val bodyAngle = (phase % 360.0).toFloat()
        val ribbonRelative = ((-0.3 * phase) % 360.0).toFloat()
        val rearRelative = ((-1.4 * phase) % 360.0).toFloat()
        val satelliteAngle = ((-0.6 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchLight = (drag * 0.12f + flash * 0.08f).coerceIn(0f, 0.2f)
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(bodyAngle, Offset.Zero) {
                drawPath(geometry.body, geometry.gunmetal)
                clipPath(geometry.body) {
                    rotate(ribbonRelative, Offset.Zero) {
                        drawPath(geometry.broad, geometry.reflection)
                        drawPath(geometry.darkCut, Color(0xFF0B1118), alpha = 0.93f)
                        drawPath(geometry.silver, geometry.reflection)
                        drawPath(geometry.whiteEdge, Color(0xFFF0F6FA), alpha = 0.92f)
                        if (catchLight > 0f) {
                            drawPath(geometry.broad, accentColor, alpha = catchLight)
                        }
                    }
                    rotate(rearRelative, Offset.Zero) {
                        drawPath(geometry.backReflection, geometry.reflection, alpha = 0.70f)
                        drawPath(geometry.backEdge, Color(0xFFDCE8F0), alpha = 0.78f)
                    }
                    drawPath(geometry.outerLip, Color(0xFFC9D8E3), alpha = 0.76f)
                    drawPath(geometry.innerLip, Color(0xFFB5C5D3), alpha = 0.70f)
                }
            }
            rotate(satelliteAngle, Offset.Zero) {
                drawPath(geometry.meniscusA, geometry.reflection, alpha = 0.70f)
                drawPath(geometry.meniscusB, Color(0xFF8A9CA9), alpha = 0.62f)
                for (i in geometry.beadPositions.indices) {
                    val point = geometry.beadPositions[i]
                    val r = geometry.beadRadii[i]
                    drawCircle(Color(0xFF536572), r, point)
                    drawCircle(Color(0xFFD9E5EE), r * 0.47f, point + Offset(-0.5f, -0.65f))
                    drawCircle(Color(0xFF10161D), r * 0.40f, point + Offset(0.55f, 0.6f))
                }
            }
            // Guard against accidental future geometry encroachment; foreground is separate.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
```

Static API/type audit: `PathFillType.EvenOdd` belongs to `ui.graphics`; `clipPath`, `rotate`, and `withTransform` are DrawScope extensions; gradient stops use the vararg `Pair<Float, Color>` overloads; path fills default to Fill; all physical radii/alphas/offsets passed to Compose are Float. Trigonometry uses Double locally with explicit Float conversion. `Color(0xFF...)`, `Float.isFinite`, primitive-array iteration, and `remember` use the same Kotlin/Compose conventions as the supplied reference. There are no Android drawing APIs, experimental APIs, bitmap resources, or dependencies beyond Compose and Kotlin. This is a source audit, not a successful compiler run: builds are explicitly delegated to the coordinator.

## Section 3 — Complete LIQUID_MERCURY_AGSL and integration

Paste this constant into SkinShaders.kt and register it in the existing pool. It is intentionally a single child-shader sample per fragment, with analytic pearl dispersion rather than three texture samples. The shader receives physical pixels in the background layer's local coordinates. No additional uniform or time source is required.

```kotlin
private const val LIQUID_MERCURY_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float dim = max(min(uResolution.x, uResolution.y), 1.0);
    float2 center = uResolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float2 tangent = float2(-radial.y, radial.x);
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.07, p)
              * (1.0 - smoothstep(0.68, 1.0, p));

    // Exact input origin, not the dial center. The farthest rim is crossed
    // before fade-out even when the finger starts on the opposite edge.
    float2 fromTouch = fragCoord - uOrigin;
    float touchDistance = length(fromTouch);
    float2 waveNormal = fromTouch / max(touchDistance, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float front = p * (reach + 0.09) * 1.30;
    float wave = touchDistance / dim - front;
    float envelopeX = wave / 0.063;
    float packet = exp(-(envelopeX * envelopeX)) * env;
    float capillary = sin(wave * 225.0) * packet;

    // Three narrow, unequal crests: fluid surface tension rather than a glow disk.
    float c0 = wave / 0.0038;
    float c1 = (wave + 0.027) / 0.0050;
    float c2 = (wave + 0.054) / 0.0065;
    float lead = exp(-(c0 * c0));
    float second = exp(-(c1 * c1));
    float third = exp(-(c2 * c2));
    float crests = (lead + 0.50 * second + 0.23 * third) * env;

    float rim = smoothstep(0.335, 0.365, radius)
              * (1.0 - smoothstep(0.482, 0.498, radius));
    float angle = radius > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float2 originRel = uOrigin - center;
    float originAngle = length(originRel) > 1.0
                      ? atan(originRel.y, originRel.x) : -1.5707963;
    float headAngle = originAngle + dir * 5.20 * p;
    float gap = angle - headAngle;
    // Periodic lobes avoid a visible atan seam at +/- pi.
    float head = exp((cos(gap) - 1.0) * 24.0);
    float wake = exp((cos(gap + dir * 0.36) - 1.0) * 7.0);
    float surge = (0.74 * head + 0.26 * wake) * env;
    float laneX = (radius - 0.424 - 0.006 * sin(3.0 * angle - p * 9.0 * dir)) / 0.023;
    float lane = exp(-(laneX * laneX));
    float thinX = (radius - 0.432 - 0.006 * sin(3.0 * angle - p * 9.0 * dir)) / 0.0038;
    float thinLane = exp(-(thinX * thinX));

    // Drag sheen is continuous through zero; sign is multiplied by |pull|.
    float side = smoothstep(-0.15, 0.42, rel.x * sign(pull));
    float dragSheen = abs(pull) * side * rim;
    float rimWobble = rim * capillary;
    float2 offset = waveNormal * (rimWobble * 0.010 * dim);
    offset += tangent * (rim * surge * sin(gap * 2.0) * 0.005 * dim);
    offset += radial * (rim * surge * 0.003 * dim);
    offset += tangent * (dragSheen * pull * 0.0025 * dim);
    float2 sampleAt = clamp(fragCoord - offset,
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float3 ice = float3(0.80, 0.92, 0.98);
    float3 champagne = float3(0.94, 0.78, 0.71);
    float3 metal = dir > 0.0 ? ice : champagne;
    metal = mix(metal, clamp(uAccent, float3(0.0), float3(1.0)), 0.22);
    float3 pearl = float3(0.94, 0.97, 1.0);
    // Thin-film hue separation is confined to the crest, never rainbow fill.
    float dispersionPhase = wave * 160.0 + angle * 2.0;
    float3 dispersion = float3(
        0.5 + 0.5 * cos(dispersionPhase),
        0.5 + 0.5 * cos(dispersionPhase + 2.0943951),
        0.5 + 0.5 * cos(dispersionPhase + 4.1887902)
    );
    float3 crestColor = mix(pearl, dispersion, 0.16);
    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    // Additive light is essential: multiplying black cannot reveal a ripple.
    // The background is opaque, and alpha multiplication preserves premultiplication.
    float3 light = crestColor * (crests * 0.40 * disk);
    light += metal * (packet * 0.025 * disk);
    light += metal * (surge * rim * lane * 0.26);
    light += pearl * (head * env * rim * thinLane * 0.48);
    light += mix(metal, pearl, 0.55) * (dragSheen * lane * 0.18);
    float boost = rim * (abs(capillary) * 0.26 + surge * lane * 0.25);
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

### Safety and integration checklist

1. **TurnerModels.kt:** add `ReaderBackground.LIQUID_MERCURY` with user-visible name `Liquid Mercury`; follow existing persistence/selection conventions, preserving stored identifiers and defaults. This file was intentionally not read in this design task, so confirm the actual enum constructor and serialization rules before editing. Include the option in any separate settings catalogue and handle exhaustive `when` expressions found during integration. No drawable is needed.
2. **SkinShaders.kt:** add `LIQUID_MERCURY` to `SkinShaderPreset`; map `ReaderBackground.LIQUID_MERCURY` in `resolveShaderPreset`; return `LIQUID_MERCURY_AGSL` from `shaderSourceFor`. Keep the existing pool, failed-preset handling, API 33 gate, and active progress/drag threshold. All seven inputs are actually used: contents→sample, resolution→normalization/clamp, origin→wave distance/orbit origin, progress→envelope/front/head, direction→orbit/color, drag→sheen/displacement, accent→metal color. There is no `pow` call, no reversed smoothstep, no uninitialized half4, and no new uniform to strip. A failure must fall back to the full Canvas artwork.
3. **ReaderScreen.kt:** add the exact style branch from Section 1. Render the new composable inside the existing background-only graphicsLayer branch, sibling to Astral Compass. Use one continuous phase authority; do not normalize `bgDialAngle` each step. The visible sum passed to Canvas is the committed/animated phase plus live drag contribution, with release handoff as specified above. The new Canvas takes `flowAngleDeg`, not separate inner/outer phases.

   Minimal rendering branch (phase handoff belongs in the event/state code):

   ```kotlin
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
   ```

4. **Input ownership:** retain `renderEffect = null` during bezel input even if old progress remains active. Cancel/reset old touch progress on bezel takeover, suppress existing flash/bounce paths for this skin's bezel events, and keep only the original page/haptic dispatch. At touch-down capture `turnOrigin` in the same local physical-pixel coordinates as the shader layer and clear bezel ownership. Ensure `shaderDirSign` and `shaderAccent` follow the current drag sign during a live swipe, not only the last committed page. Preserve existing NEXT/PREVIOUS gesture semantics. Rotary continuous deltas and accepted page detents must not both increment phase for the same physical movement.
5. **Layering/idle:** keep the Canvas opaque black beneath the shader, with foreground labels and pills outside it. The style's transparent idle ring prevents a generic extra ring. Preserve background dimming/visibility policy. Do not bind a runtime effect for idle (`uProgress` inactive and drag below threshold), bezel, reduced-motion mode, or ambient/AOD. Freeze/reduce or hide the art using the app's ambient policy; do not introduce an AOD animation. Clear terminal animation state rather than leaving an almost-finished progress value indefinitely attached.

### Coordinator verification — not performed by this worker

No Kotlin/Gradle source was changed and no Gradle, Android build, or ADB command was run. The imports, numeric types, shader input liveness, finite denominators, coordinate bounds, and layer transforms were reviewed statically. Compile readiness is an implementation intent; actual Kotlin compilation, Skia RuntimeShader compilation, visual quality and performance on Mali-G68 remain integration acceptance gates.

- Compile the new Kotlin file and all exhaustive branches with the project's configured Kotlin 2.x / Compose BOM 2025.03.01 / SDK 36. Instantiate the shader and set all six numeric uniforms plus the child shader; reject any missing-uniform or SkSL compilation error. Use the project's normal CI policy when adding behavior tests.
- At 480 × 480, sample the **background layer** at rest for several positive/negative phases; every pixel within radius 144 must be opaque RGB zero. Repeat with live drag and bezel. During touch progress assert a nonzero narrow crest over otherwise black center, and exact black again after effect removal. Foreground labels are excluded from this pixel assertion.
- Check origins at center and near all four rim quadrants with both directions at progress 0, 0.05, 0.25, 0.5, 0.75, 0.95 and 1; ripple must visibly hit the far rim, warp the metal, and decay without a rectangular edge or colored center residue. Inspect negative and large accumulated angles for seamless layer motion across 360° and the shared 3600° period.
- Exercise drag reversal, cancel, accepted swipe, rapid tap reversal, rotary takeover during ripple, and touch after rotary. No phase jump, double page, duplicate haptic, flash on bezel, or shader binding on bezel is acceptable. At p=0/1 with zero drag the shader formula adds zero light; the pool should already have detached it.
- Profile a sustained 60 fps interaction on Watch 7 after warm-up: frame timing, allocations/GC, and shader failures. Cached Canvas paths avoid app-created geometry churn; clipping and shader evaluation still have real GPU costs. Report measured performance rather than treating this document as hardware proof.
