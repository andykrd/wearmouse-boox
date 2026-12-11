# Night Ember — procedural midnight reading skin

## Section 1 — Visual & motion design

Target: Boox Turner, Galaxy Watch 7, Wear OS 6/API 36, 480 × 480 round AMOLED at 340 dpi, Mali-G68. This is a background for the existing reader controls, not a separate watch-face service. Bitmap payload: **0 KB**.

A low, sculptural annulus of warm obsidian carries broken copper seams, like banked embers beneath volcanic glass. The face is quiet and asymmetric: no ticks, chrome highlights, white sparks, or animated idle shimmer. The visual hierarchy is parchment-gold reader text, a restrained inner lip, then scattered fissures in nearly black rock.

Coordinates below are physical pixels on the 480-pixel reference face, scaled by `minDim / 480`; do not convert the artwork to dp. Center is `(240, 240)`. The body extends approximately 168–235 px (`r = 0.35..0.49 * minDim`); an irregular edge and broad low-contrast radial shading create volume. The inner smolder is centered at 170 px, and seven dim motes sit at 157–175 px. All geometry is deterministic and owned by the composable instance.

**Black safety disk:** the Canvas paints opaque `#000000` last at radius 146 reference pixels, protecting the entire required `r < 144 px` / inner 60% diameter even at the antialiased boundary. It is the last background draw, before separate foreground glyphs and HUD pills. At rest and during rotary motion the central background is exactly black. During an active tap/swipe only, the subsequent background-only shader adds the requested faint moving heat crest over this disk. This transient exception is necessary for a ripple to be visible on black; the foreground is never shaded. Do not repaint the safety disk after the shader, which would erase that requested effect.

Palette: warm charcoal `#100B08`, umber `#24130B`, copper `#9A3412`, ember `#D97724`, and amber `#F59E42`. Typography uses muted parchment gold. “Zero-blue-light” here means no blue/cyan/white visual accents; the requested amber hex values contain a nonzero blue channel and cannot guarantee zero physical blue-spectrum emission. This is an appearance specification, not a spectral or sleep-health claim.

Exact branch to add inside the existing `resolveSkinStyle` (the private types remain in ReaderScreen):

```kotlin
ReaderBackground.NIGHT_EMBER -> ReaderSkinStyle(
    bgDrawableRes = null,
    primaryColor = Color(0xFFC9A66B),
    secondaryColor = Color(0xFF947044),
    nextFlashColor = Color(0xFFF59E42),
    prevFlashColor = Color(0xFF9A3412),
    ringIdleColor = Color.Transparent,
    fontFamily = FontFamily.Serif,
    nextLabel = "NEXT",
    bouncePeakScale = 1.015f,
    motionStyle = SkinMotionStyle.ROTARY_DIAL,
    dialStepDegrees = 12f
)
```

Keep the existing `SWIPE <- PREV` wording and pill layout; apply the secondary palette to supporting text without changing hit targets. No new fonts or assets are required.

Motion contract:

- Feed `emberPhaseDeg = bgDialAngle.value + dragVal * 18f`, where `dragVal = 0f` for bezel input, otherwise the existing normalized horizontal drag. Keep the upstream phase unwrapped, including across page turns. Reduce each harmonic modulo 360 only **after** multiplication in Double precision.
- Rock rotates at `+1.00 × phase`; the clipped fissure field at absolute `+0.75 × phase` (relative `-0.25` within the body); the inner smolder at `+0.50 × phase`; motes at `-0.50 × phase`. These harmonic layers move continuously through both directions and the 360-degree boundary. Never normalize the shared phase or animate a wrapped target through zero. Float phase eventually loses precision after very many accumulated turns; a future rebase must remove a common 1440-degree period from every upstream phase/target together while idle.
- Page turns advance the existing continuous dial by signed 12 degrees; preserve the app's input direction mapping. Tap/swipe shader progress should span approximately 700 ms with linear progress, with the shader's own gentle attack/fade. No idle timer, infinite transition, twinkle, random regeneration, or scheduled redraw.
- Rotary is geometric drift only: retain `lastTurnWasBezel` gating, force `renderEffect = null`, Canvas `dragNormalized = 0f` and `flashAlpha = 0f`, and suppress any existing generic burst overlay. The background emits no haptic; keep the existing single page-step haptic and add none on micro-rotation.
- Feed Canvas `flashAlpha = 0f` in normal integration too: the AGSL breath owns the tap/swipe illumination. The Canvas parameter supports a bounded low-intensity ring accent if explicitly used elsewhere; it never creates a full-screen flash.

Comfort budget: no additive white, no full-face bright wash, no high-frequency flicker. The shader center crest adds at most roughly 0.067 red / 0.044 green in normalized color values before background alpha; radial refraction is limited to the annulus. Actual perceived brightness and low-level OLED banding require Watch 7 validation at the user's night brightness.

## Section 2 — Complete `NightEmberCanvas.kt`

Copy this entire block into the UI package as a new Kotlin file during integration. The only paths, brushes, strokes, arrays and geometry are constructed in `remember`; no path construction, mutation, or random sampling occurs in the draw callback. Clip/transform operations are standard Compose draw-scope operations, not offscreen blur layers. This avoids per-frame **path** allocations; it is not a claim that the framework itself allocates nothing.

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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun emberPoint(degrees: Double, radius: Float): Offset {
    val a = degrees * PI / 180.0
    return Offset((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
}

private fun emberBody(): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (edge in 0..1) {
        for (i in 0 until 256) {
            val a = i * 2.0 * PI / 256.0
            val radius = if (edge == 0) {
                233f + (1.3 * sin(5.0 * a) + 0.6 * cos(11.0 * a)).toFloat()
            } else {
                170f + (1.2 * sin(3.0 * a + 0.7) + 0.6 * cos(7.0 * a)).toFloat()
            }
            val x = (cos(a) * radius).toFloat()
            val y = (sin(a) * radius).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun emberVein(index: Int): Path = Path().apply {
    val start = index * 30.0 + 5.0 * sin(index * 2.3)
    // Branches are part of the same remembered path, with separate contours.
    for (branch in 0..1) {
        for (j in 0..24) {
            val t = j / 24.0
            val radius = if (branch == 0) 173.0 + 63.0 * t else 198.0 + 33.0 * t
            val a = start + 7.0 * sin(t * 5.3 + index) +
                2.0 * sin(t * 17.0 + index * 0.7) +
                (if (branch == 0) 0.0 else 13.0 * t)
            val point = emberPoint(a, radius.toFloat())
            if (j == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
    }
}

private fun emberLip(start: Double, sweep: Double, radius: Float): Path = Path().apply {
    for (i in 0..72) {
        val t = i / 72.0
        val point = emberPoint(start + sweep * t, radius + sin(t * PI).toFloat())
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
}

private class EmberGeometry {
    val body = emberBody()
    val veins = Array(12) { emberVein(it) }
    val strengths = FloatArray(12) { 0.32f + (it % 4) * 0.12f }
    val lipA = emberLip(-158.0, 104.0, 170f)
    val lipB = emberLip(28.0, 66.0, 171f)
    val motePositions = Array(7) { i ->
        emberPoint(i * 51.428571 + 8.0 * sin(i * 1.7), 157f + (i % 4) * 6f)
    }
    val moteRadii = floatArrayOf(0.85f, 1.15f, 0.7f, 1.0f, 0.75f, 1.2f, 0.8f)
    val sootStroke = Stroke(width = 5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val haloStroke = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val seamStroke = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val coreStroke = Stroke(width = 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val lipHalo = Stroke(width = 5f, cap = StrokeCap.Round)
    val lipCore = Stroke(width = 0.85f, cap = StrokeCap.Round)
    val rock = Brush.radialGradient(
        0.00f to Color(0xFF080503),
        0.71f to Color(0xFF080503),
        0.74f to Color(0xFF24130B),
        0.80f to Color(0xFF100B08),
        0.88f to Color(0xFF1B100A),
        0.97f to Color(0xFF0D0906),
        1.00f to Color(0xFF21120B),
        center = Offset.Zero,
        radius = 235f
    )
}

@Composable
internal fun NightEmberBackground(
    emberPhaseDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { EmberGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f || !unit.isFinite()) return@Canvas
        val phase = if (emberPhaseDeg.isFinite()) emberPhaseDeg.toDouble() else 0.0
        val bodyAngle = (phase % 360.0).toFloat()
        val seamRelative = ((-0.25 * phase) % 360.0).toFloat()
        val lipAngle = ((0.5 * phase) % 360.0).toFloat()
        val moteAngle = ((-0.5 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val lift = 0.045f * drag + 0.035f * flash
        // Bound caller accent to warm copper, even if an unrelated skin color leaks in.
        val safeAccent = if (accentColor == Color.Unspecified) Color(0xFFD97724) else accentColor
        val warmAccent = Color(
            red = safeAccent.red.coerceIn(0.45f, 0.96f),
            green = safeAccent.green.coerceIn(0.15f, 0.55f),
            blue = safeAccent.blue.coerceIn(0f, 0.14f),
            alpha = 1f
        )
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(bodyAngle, Offset.Zero) {
                drawPath(geometry.body, geometry.rock)
                clipPath(geometry.body) {
                    rotate(seamRelative, Offset.Zero) {
                        for (i in geometry.veins.indices) {
                            val vein = geometry.veins[i]
                            val strength = geometry.strengths[i]
                            drawPath(vein, Color(0xFF050302), style = geometry.sootStroke)
                            drawPath(vein, Color(0xFF9A3412), alpha = strength * 0.22f,
                                style = geometry.haloStroke)
                            drawPath(vein, Color(0xFFD97724), alpha = strength * 0.48f,
                                style = geometry.seamStroke)
                            drawPath(vein, Color(0xFFF59E42), alpha = strength * 0.32f,
                                style = geometry.coreStroke)
                            if (lift > 0f) {
                                drawPath(vein, warmAccent, alpha = lift, style = geometry.haloStroke)
                            }
                        }
                    }
                }
            }
            rotate(lipAngle, Offset.Zero) {
                drawPath(geometry.lipA, Color(0xFF9A3412), alpha = 0.10f, style = geometry.lipHalo)
                drawPath(geometry.lipB, Color(0xFF9A3412), alpha = 0.07f, style = geometry.lipHalo)
                drawPath(geometry.lipA, Color(0xFFD97724), alpha = 0.24f, style = geometry.lipCore)
                drawPath(geometry.lipB, Color(0xFFD97724), alpha = 0.16f, style = geometry.lipCore)
            }
            rotate(moteAngle, Offset.Zero) {
                for (i in geometry.motePositions.indices) {
                    val point = geometry.motePositions[i]
                    val radius = geometry.moteRadii[i]
                    drawCircle(Color(0xFF9A3412), radius * 2.6f, point, alpha = 0.08f)
                    drawCircle(Color(0xFFD97724), radius, point, alpha = 0.38f)
                    drawCircle(Color(0xFFF59E42), radius * 0.45f, point, alpha = 0.28f)
                }
            }
            // LAST background primitive. Extra 2 px protect the required 144 px disk.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
```

Static API/type review: `Canvas` is foundation; `Composable`/`remember` are runtime; `Modifier` is ui; `Offset` is ui.geometry; `Brush`, `Color`, `Path`, `PathFillType`, `StrokeCap`, and `StrokeJoin` are ui.graphics; `Stroke`, `clipPath`, `rotate`, and `withTransform` are ui.graphics.drawscope. `translate` and `scale` are DrawTransform receiver members and need no extra imports. `drawPath`/`drawCircle` are DrawScope members. Every listed import is used. Trigonometry uses Double, geometry coordinates are explicitly Float, and alpha inputs are bounded Float. These are established Compose APIs consistent with the supplied LiquidMercuryCanvas convention and Kotlin 2.x; no experimental or API-36-only calls are used. Compilation against the requested BOM remains a coordinator verification step, not a result of this design-only task.

## Section 3 — Complete `NIGHT_EMBER_AGSL` and integration

Add this Kotlin string beside the other private shader constants in `SkinShaders.kt`. It uses exactly the existing pool's seven inputs; no time, texture, noise image, extra sampler, or new uniform setter is needed.

```kotlin
private const val NIGHT_EMBER_AGSL = """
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
    float env = smoothstep(0.0, 0.12, p)
              * (1.0 - smoothstep(0.65, 1.0, p));

    // Exact touch origin, including off-center and edge taps.
    float2 fromTouch = fragCoord - uOrigin;
    float distancePx = length(fromTouch);
    float2 normal = fromTouch / max(distancePx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float front = p * (reach + 0.04) * 1.35;
    float wave = distancePx / dim - front;
    float wideX = wave / 0.043;
    float crestX = wave / 0.010;
    float packet = exp(-(wideX * wideX)) * env;
    float crest = exp(-(crestX * crestX)) * env;
    float haze = sin(wave * 90.0) * packet;

    float rim = smoothstep(0.335, 0.365, radius)
              * (1.0 - smoothstep(0.480, 0.495, radius));
    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    float angle = radius > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float2 originRel = uOrigin - center;
    float originAngle = length(originRel) > 1.0
                      ? atan(originRel.y, originRel.x) : -1.5707963;
    // Soft 210-degree surge, periodic at the atan seam in both directions.
    float headAngle = originAngle + dir * 3.6651914 * p;
    float gap = angle - headAngle;
    float head = exp((cos(gap) - 1.0) * 9.0);
    float wake = exp((cos(gap + dir * 0.42) - 1.0) * 4.0);
    float surge = (head * 0.65 + wake * 0.35) * env;
    float laneX = (radius - 0.415 - 0.006 * sin(3.0 * angle - dir * p * 3.0)) / 0.035;
    float lane = exp(-(laneX * laneX));
    float side = smoothstep(-0.12, 0.43, rel.x * sign(pull));
    float dragGlow = abs(pull) * side * rim;

    // Maximum wave displacement about 1.4 px at 480 px; zero in central disk.
    float2 offset = normal * (rim * haze * dim * 0.003);
    offset += tangent * (rim * surge * sin(gap) * dim * 0.0015);
    offset += tangent * (dragGlow * pull * dim * 0.0008);
    float2 sampleAt = clamp(fragCoord - offset,
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float3 amber = float3(0.9608, 0.6196, 0.2588);
    float3 copper = float3(0.6039, 0.2039, 0.0706);
    // Keep every accent component active while limiting accidental cold input.
    float3 accent = clamp(uAccent, float3(0.45, 0.12, 0.0),
                                   float3(0.97, 0.64, 0.26));
    float3 ember = mix(dir > 0.0 ? amber : copper, accent, 0.18);
    float3 crestColor = float3(0.95, 0.62, 0.20);
    // Multiplication stokes existing fissures; additive light reveals the black-center crest.
    float stoke = rim * (packet * 0.34 + surge * lane * 0.22 + dragGlow * 0.10);
    float3 light = crestColor * (crest * 0.060 + packet * 0.010) * disk;
    light += ember * (surge * rim * lane * 0.055 + dragGlow * lane * 0.030);
    col.rgb = clamp(col.rgb * half(1.0 + stoke) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

Safety review: exactly one `contents.eval(sampleAt)`; explicitly initialized `src` and `col`; no `pow`, derivatives, loops, division by an unguarded distance, chromatic multi-sampling, or reversed-edge `smoothstep`. The Gaussian exponents are nonpositive and bounded at their maxima. The periodic cosine surge is continuous across the angular seam. The source and final color preserve premultiplied alpha. All seven inputs participate in `main`: contents supplies source color; resolution sets scale/center/sample bounds; origin sets wave and surge origin; progress sets envelope/front/surge; direction sets travel and palette; drag sets glow and displacement; all three accent channels enter the warm color mix. Use the existing pool's finite, valid dimensions and finite animation values; retain its failed-preset fallback.

At `p = 0` or `p = 1` with zero drag the equations reduce to the unchanged source. More importantly, **do not bind the shader at idle**: use the existing pool's active-turn (`0.002 < progress < 0.998`) and active-drag (`abs(drag) > 0.012`) gates. Zero idle cost here means zero additional RuntimeShader work, not zero GPU cost for displaying the app. No idle animation is introduced. Rotary must bypass the pool entirely and set the graphics-layer effect to null, even if a tap animation has not yet finished.

Integration checklist for the coordinator (no existing source changes were made by this worker):

1. Add `NIGHT_EMBER` to the background model and skin selection/persistence paths, then audit exhaustive branches and stable stored identifiers. Add `NIGHT_EMBER` to `SkinShaderPreset`, `resolveShaderPreset`, and `shaderSourceFor`; use the constant above. Preserve compile-failure logging and fallback to Canvas.
2. Add the palette branch from Section 1. Add the new Canvas file from Section 2. In the background-only Box's existing `when`, use the following branch, keeping text and HUD outside that shaded Box:

   ```kotlin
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
   ```

3. Keep the existing bezel null-effect gate, use only continuous geometric phase changes on bezel, and suppress generic flash/burst paths for this skin. Retain one existing haptic per committed bezel step. Ensure a fresh touch/drag clears the bezel suppression flag. On interrupted/repeated taps restart progress and update origin without snapping the accumulated dial phase; do not let an old coroutine reset a newer gesture.
4. Verify 700 ms tap/swipe progress and the 12-degree step without changing other skins' timing. Drag release must merge the drag contribution into the animated phase or use the existing continuous handoff, rather than abruptly discarding `dragVal * 18f`. Preserve no-motion/accessibility and ambient lifecycle handling: no shader or timer should survive the reader becoming inactive.
5. Build against Kotlin 2.x, Compose BOM 2025.03.01, compileSdk 36 using the project's authorized build/CI route. Before CI, read the current shared CI guide and project CI instructions as required by the owner. Compile RuntimeShader on the Watch 7; verify no failed-preset logs and no silent fallback. A Kotlin build alone cannot validate AGSL on Mali-G68.
6. On Watch 7 inspect idle and bezel screenshots for exactly black center pixels away from foreground text; tap/swipe captures may show only the low-amplitude copper wave there. Check central/edge/corner origins, NEXT/PREV, both drag signs, repeated taps, tap-to-bezel interruption, long rotation through 360/720/1440 degrees, and several simultaneous reader instances. Inspect text/HUD legibility, warm-only colors, clipping at the round perimeter, low-brightness banding and frame pacing. Confirm shader null at rest and on bezel and no duplicate haptic. Device performance, luminance, AGSL compilation, and interaction regression are not claimed verified by this document.

Delivery status: complete source-form design, Canvas and shader supplied; source references reviewed statically. No Gradle, Android build, ADB, runtime shader compilation, or physical-watch test was performed, as required by the dispatch.
