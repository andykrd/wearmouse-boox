# Solar Eclipse — procedural watch-face skin specification

## Section 1: Visual & Motion Design Spec

### 1.1 Target and hard visual invariants

Solar Eclipse is an ultra-minimalist total-eclipse face for Boox Turner on Samsung Galaxy Watch 7: a 480 x 480 round AMOLED canvas, 340 dpi, Mali-G68 GPU, Wear OS 6 / Android API 36, rendered entirely procedurally in Jetpack Compose. It uses **0 KB of bitmap assets** and must remain legible and calm at a glance.

Hard invariants:

- The drawing coordinate system is a 480 x 480 design square centered on `(0, 0)` after Canvas translation; the implementation scales it by `size.minDimension / 480f`.
- The inner 60% diameter is pure black: for `r < 0.30 * minDim` (144 px radius at 480 px), the base face is exactly `#000000` with no texture, stars, ticks, or haze.
- An opaque black **146 px radius safety disk** is painted **last** in the Canvas pass. It represents the lunar silhouette in front of every corona layer and also guards against future geometry encroachment.
- The corona occupies approximately `r = 162..234` design px (`0.3375..0.4875 * minDim`). The 16 px separation between the 146 px lunar safety disk and the inner corona preserves an unmistakable black moon edge.
- The outermost 6 px (`r = 234..240`) stays visually quiet so the circular display edge reads as a clean OLED cutoff.
- No numerals, minute ticks, complication frames, particle noise, star field, or bitmap texture are used.

### 1.2 Visual composition

The face reads as a razor-sharp total solar eclipse rather than a decorative glowing donut.

Layer order, back to front:

1. **Opaque OLED black field.** The entire canvas starts as `#000000`.
2. **Outer corona veil.** A very faint, broad annular wash around `r ≈ 171..233`, barely above black, giving the eye a round silhouette without looking like a bezel.
3. **Counter-rotating outer wisps.** Five long, extremely thin radial streamers reaching as far as `r = 234`. They are asymmetric in length, width, curvature, and angular spacing, and remain low-alpha so they read as silk rather than rays.
4. **Primary corona body.** An EvenOdd annular path with subtle non-repeating radial contour modulation: inner edge near `r = 163` and outer edge near `r = 229`. A radial brush concentrates pearlescent light at the inner edge and falls through pale gold into transparency.
5. **Inner pearl band.** A narrow `r ≈ 164..169` annulus that supplies the crisp “silky ring” highlight. It is bright enough to define the eclipse but restrained enough not to become a white outline.
6. **Seven primary streamers.** Tapered radial filaments span unevenly from `r ≈ 165..167` out to different endpoints in `r = 207..233`. Their angular half-widths stay below about `0.7°`, producing fine hairline structures rather than clutter.
7. **Fine prominence arcs.** Four short, thin arcs sit just outside the moon edge near `r ≈ 158..160`. They use muted rose-gold at low alpha and evoke solar prominences without introducing a strong red accent.
8. **One diamond-ring gleam.** A single small elongated diamond at 12 o'clock in the corona's local frame bridges `r ≈ 145.2..162.4`; the final lunar disk occludes its inner point so the visible gleam emerges exactly from the black limb. A soft 13.5 px halo and one restrained outward ray make it the only bright focal point.
9. **Lunar safety disk.** Opaque black, radius 146 px, drawn last. Nothing is drawn after it.

### 1.3 Material and color language

The corona is pearlescent white with pale gold warmth, never yellow-orange fire. The static material palette is:

| Role | Exact color | Use |
| --- | --- | --- |
| Lunar disk / background | `#FF000000` | opaque OLED black |
| Inner pearl highlight | `#FFF8EED8` | brightest silky corona edge |
| Pearlescent white | `#FFF5F8FF` | cool diamond core and fine highlights |
| Pale solar gold | `#FFE7C88B` | mid/outer corona falloff |
| Muted antique gold | `#FFB99F74` | distant streamer warmth |
| Prominence rose-gold | `#FFE2A48E` | very low-alpha prominence arcs |
| Deep veil silver | `#FF8E96A3` | barely visible outer corona coolness |

Alphas are intentionally low in the annular wash; the final black safety disk is always fully opaque.

### 1.4 Exact `ReaderSkinStyle` palette

Use these exact integration values for the Solar Eclipse skin style:

```kotlin
primaryColor = Color(0xFFF4E5C2)       // pearlescent pale solar gold
secondaryColor = Color(0xFF8E96A3)     // cool eclipse silver
nextFlashColor = Color(0xFFFFF8E3)     // pale solar-white/gold NEXT flash
prevFlashColor = Color(0xFF584870)     // deep eclipsed indigo PREV flash
fontFamily = FontFamily.Default        // zero font assets; system Wear OS face
nextLabel = "NEXT"
bouncePeakScale = 1.04f
dialStepDegrees = 18f
```

The shader additionally deepens PREV with its own amber-indigo blend, so the PREV event reads as an eclipsed amber-indigo rather than a flat purple flash.

### 1.5 Motion design

Motion is continuous, slow, and physical. There is no oscillation, pulsing idle animation, or independent GPU cost when the user is not interacting.

- Input angle `coronaAngleDeg` is an unwrapped bezel/page-turn phase and may be arbitrarily large or negative.
- The implementation first guards non-finite input with `isFinite()`, converts it to `Double`, multiplies for each layer, and only then applies `% 360.0`; this preserves smooth precision over long sessions.
- Primary corona, prominences, inner pearl band, and the diamond-ring gleam rotate at exactly `1.0x` of the input phase.
- The outer faint wisps rotate at exactly **`-0.38x`** in the opposite direction. This produces subtle cosmic parallax without visible noise or busy motion.
- The diamond gleam is a single coherent highlight rigidly attached to the primary corona frame; it glides around the lunar edge rather than jumping between detents.
- During bezel rotation the face is strictly Canvas-only: `renderEffect = null`, `dragNormalized = 0f`, `flashAlpha = 0f`, and no extra skin-level haptic is emitted. The system's existing rotary feedback remains the only haptic source.
- `dragNormalized` and `flashAlpha` may add only a very small accent catchlight in Canvas when a non-bezel swipe is active. They never move the moon disk and never invalidate the pure-black idle state.

### 1.6 Performance and power budget

- One remembered `EclipseGeometry` instance owns every `Path`, brush, alpha array, and fixed point.
- No `Path` is allocated inside the Canvas draw pass; rotations are transform-only.
- Static geometry is generated once in a 480-unit design space and reused for the life of the composition instance.
- The idle GPU shader cost is zero because bezel rotation does not bind a `RuntimeShader`; the AGSL effect is reserved for tap/swipe feedback.
- The design avoids dense noise, blur shadows, bitmap sampling, large translucent fullscreen fills, and multi-pass composition. AMOLED black remains truly black.

## Section 2: Complete Compile-Ready `SolarEclipseCanvas.kt`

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

private fun eclipsePoint(angle: Double, radius: Float): Offset = Offset(
    (cos(angle) * radius).toFloat(),
    (sin(angle) * radius).toFloat()
)

// EvenOdd produces a true annular hole for both fill and clipping.
private fun eclipseAnnulus(
    innerRadius: Float,
    outerRadius: Float,
    innerWobble: Float,
    outerWobble: Float,
    phase: Float
): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    val phaseD = phase.toDouble()
    for (edge in 0..1) {
        for (i in 0 until 288) {
            val a = i * (2.0 * PI / 288.0)
            val radialOffset = if (edge == 0) {
                outerWobble.toDouble() * sin(5.0 * a + phaseD) +
                    outerWobble.toDouble() * 0.44 * cos(2.0 * a - phaseD)
            } else {
                innerWobble.toDouble() * sin(4.0 * a - phaseD) +
                    innerWobble.toDouble() * 0.50 * cos(2.0 * a + phaseD)
            }
            val baseRadius = if (edge == 0) outerRadius else innerRadius
            val point = eclipsePoint(a, baseRadius + radialOffset.toFloat())
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
}

// Closed tapered arc; width is the radial half-width at the center of the ribbon.
private fun eclipseRibbon(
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
            val point = eclipsePoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

// Pointed radial corona filament. Angular half-width is largest near mid-radius.
private fun eclipseStreamer(
    centerDegrees: Float,
    innerRadius: Float,
    outerRadius: Float,
    halfWidthDegrees: Float,
    skewDegrees: Float
): Path = Path().apply {
    val steps = 32
    for (side in 0..1) {
        for (j in 0..steps) {
            val i = if (side == 0) j else steps - j
            val t = i / steps.toDouble()
            val taper = sin(PI * t)
            val curvedCenter = centerDegrees.toDouble() +
                skewDegrees.toDouble() * (t - 0.5)
            val offsetDegrees = (if (side == 0) 1.0 else -1.0) *
                halfWidthDegrees.toDouble() * taper
            val a = (curvedCenter + offsetDegrees) * PI / 180.0
            val r = innerRadius + (outerRadius - innerRadius) * t.toFloat()
            val point = eclipsePoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

private fun eclipseDiamond(
    centerDegrees: Double,
    innerRadius: Float,
    middleRadius: Float,
    outerRadius: Float,
    halfWidthDegrees: Double
): Path = Path().apply {
    val center = centerDegrees * PI / 180.0
    val width = halfWidthDegrees * PI / 180.0
    val inner = eclipsePoint(center, innerRadius)
    val left = eclipsePoint(center - width, middleRadius)
    val outer = eclipsePoint(center, outerRadius)
    val right = eclipsePoint(center + width, middleRadius)
    moveTo(inner.x, inner.y)
    lineTo(left.x, left.y)
    lineTo(outer.x, outer.y)
    lineTo(right.x, right.y)
    close()
}

private class EclipseGeometry {
    val outerVeil = eclipseAnnulus(171f, 233f, 0.55f, 1.05f, -0.35f)
    val coronaBody = eclipseAnnulus(163f, 229f, 1.15f, 2.35f, 0.55f)
    val innerPearlBand = eclipseAnnulus(164f, 169f, 0.28f, 0.46f, 0.18f)

    val mainStreamers = arrayOf(
        eclipseStreamer(-164f, 166f, 222f, 0.66f, 7.5f),
        eclipseStreamer(-109f, 165f, 207f, 0.43f, -5.0f),
        eclipseStreamer(-58f, 167f, 232f, 0.58f, 6.5f),
        eclipseStreamer(-7f, 166f, 214f, 0.38f, -4.2f),
        eclipseStreamer(47f, 165f, 228f, 0.64f, 7.0f),
        eclipseStreamer(101f, 167f, 218f, 0.41f, -5.8f),
        eclipseStreamer(152f, 166f, 233f, 0.54f, 5.0f)
    )
    val mainStreamerAlphas = floatArrayOf(0.44f, 0.32f, 0.41f, 0.28f, 0.45f, 0.31f, 0.39f)

    val outerWisps = arrayOf(
        eclipseStreamer(-145f, 184f, 234f, 0.82f, 12.0f),
        eclipseStreamer(-62f, 176f, 226f, 0.68f, -9.0f),
        eclipseStreamer(16f, 188f, 234f, 0.78f, 10.0f),
        eclipseStreamer(88f, 180f, 228f, 0.61f, -8.0f),
        eclipseStreamer(154f, 186f, 232f, 0.70f, 7.0f)
    )
    val outerWispAlphas = floatArrayOf(0.16f, 0.13f, 0.15f, 0.12f, 0.14f)

    val prominences = arrayOf(
        eclipseRibbon(-151f, 31f, 159f, 0.62f, 1.0f),
        eclipseRibbon(-24f, 22f, 158.5f, 0.48f, -0.8f),
        eclipseRibbon(72f, 28f, 159.5f, 0.56f, 0.9f),
        eclipseRibbon(139f, 18f, 158.7f, 0.44f, -0.6f)
    )
    val prominenceAlphas = floatArrayOf(0.34f, 0.25f, 0.29f, 0.22f)

    val diamondCenter = eclipsePoint(-PI / 2.0, 154.2f)
    val diamondCore = eclipseDiamond(-90.0, 145.2f, 154.0f, 162.4f, 1.34)
    val diamondRay = eclipseStreamer(-90f, 157.5f, 202f, 0.30f, 5.5f)

    val coronaBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.675f to Color(0x00000000L),
        0.700f to Color(0x66FFF3D6L),
        0.735f to Color(0x3DF5F8FFL),
        0.820f to Color(0x28E7C88BL),
        0.920f to Color(0x14B99F74L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val veilBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.710f to Color(0x00000000L),
        0.770f to Color(0x0A8E96A3L),
        0.865f to Color(0x10E7C88BL),
        0.970f to Color(0x0899A7B8L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val pearlBandBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.696f to Color(0x00000000L),
        0.705f to Color(0x8AFFF8E3L),
        0.716f to Color(0x38F5F8FFL),
        0.728f to Color(0x00000000L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val streamerBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.690f to Color(0x00000000L),
        0.720f to Color(0x9AFFF3D6L),
        0.835f to Color(0x48E7C88BL),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val diamondHaloBrush = Brush.radialGradient(
        0.00f to Color(0xAFFFFDF2L),
        0.32f to Color(0x5AFFF0C0L),
        0.68f to Color(0x1AE7C88BL),
        1.00f to Color(0x00000000L),
        center = diamondCenter,
        radius = 13.5f
    )
}

@Composable
internal fun SolarEclipseBackground(
    coronaAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { EclipseGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f) return@Canvas

        // Reduce each layer after multiplying the unwrapped phase. Double
        // intermediates preserve smooth bezel rotation over long sessions.
        val phase = if (coronaAngleDeg.isFinite()) coronaAngleDeg.toDouble() else 0.0
        val coronaAngle = (phase % 360.0).toFloat()
        val wispAngle = ((-0.38 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchLight = (drag * 0.10f + flash * 0.14f).coerceIn(0f, 0.22f)
        val origin = center

        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(wispAngle, Offset.Zero) {
                drawPath(geometry.outerVeil, geometry.veilBrush, alpha = 0.78f)
                for (i in geometry.outerWisps.indices) {
                    drawPath(
                        geometry.outerWisps[i],
                        Color(0xFFD9E2EC),
                        alpha = geometry.outerWispAlphas[i]
                    )
                }
            }

            rotate(coronaAngle, Offset.Zero) {
                drawPath(geometry.coronaBody, geometry.coronaBrush)
                clipPath(geometry.coronaBody) {
                    drawPath(geometry.innerPearlBand, geometry.pearlBandBrush, alpha = 0.92f)
                    for (i in geometry.mainStreamers.indices) {
                        drawPath(
                            geometry.mainStreamers[i],
                            geometry.streamerBrush,
                            alpha = geometry.mainStreamerAlphas[i]
                        )
                    }
                    if (catchLight > 0f) {
                        drawPath(geometry.coronaBody, accentColor, alpha = catchLight * 0.38f)
                    }
                }

                // Prominences sit in the narrow gap inside the annulus's inner
                // edge, just outside the lunar limb, so they are drawn after the clipped corona.
                for (i in geometry.prominences.indices) {
                    drawPath(
                        geometry.prominences[i],
                        Color(0xFFE2A48E),
                        alpha = geometry.prominenceAlphas[i]
                    )
                }

                // The single diamond-ring gleam bridges the black lunar limb and inner corona.
                drawPath(
                    geometry.diamondRay,
                    Color(0xFFFFE6B3),
                    alpha = 0.30f + catchLight
                )
                drawCircle(geometry.diamondHaloBrush, 13.5f, geometry.diamondCenter, alpha = 0.82f)
                drawPath(geometry.diamondCore, Color(0xFFFFFDF2), alpha = 0.90f)
                if (catchLight > 0f) {
                    drawPath(
                        geometry.diamondCore,
                        accentColor,
                        alpha = (catchLight * 1.6f).coerceAtMost(0.35f)
                    )
                }
            }

            // The opaque lunar silhouette is intentionally final: no corona layer
            // may encroach on the pure-black center or reading surface.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
```

## Section 3: Complete Compile-Ready `SOLAR_ECLIPSE_AGSL` Shader

The shader below is a tap/swipe-only accent layer. It has exactly one child sample, uses no power-function calls, has no angular branch-cut seam, and preserves premultiplied alpha by scaling all additive light by the sampled alpha and clamping RGB to that alpha.

```kotlin
private const val SOLAR_ECLIPSE_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex multiplication: integer rotations stay periodic at every angle.
float2 eclipseMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float px = 1.0 / dim;
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.075, p)
              * (1.0 - smoothstep(0.72, 1.0, p));

    // Crisp shockwave propagating from the exact touch origin. The reach term
    // includes off-center and edge origins, so the wave crosses the far rim.
    float2 fromTouch = fragCoord - uOrigin;
    float distancePx = length(fromTouch);
    float2 normal = fromTouch / max(distancePx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float front = p * (reach + 0.07) * 1.32;
    float wave = distancePx / dim - front;
    float crestX = wave / (2.4 * px);
    float echoX = (wave + 0.018) / (4.8 * px);
    float haloX = (wave + 0.008) / 0.026;
    float packetX = wave / 0.042;
    float crest = exp(-(crestX * crestX)) * env;
    float echo = exp(-(echoX * echoX)) * env;
    float halo = exp(-(haloX * haloX)) * env;
    float packet = exp(-(packetX * packetX)) * env;
    float ripple = sin(wave * 165.0) * packet;

    // Subpixel compression only. This is the shader's single contents sample.
    float2 sampleAt = clamp(
        fragCoord - normal * (ripple * dim * 0.0015 + crest * 0.25),
        float2(0.5),
        resolution - float2(0.5)
    );
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    // Bearing of the flare without a branch-cut angle. Center taps begin at twelve o'clock.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0)
                 : float2(0.0, -1.0);
    float travel = dir * 5.35 * p;
    float2 heading = eclipseMul(start, float2(cos(travel), sin(travel)));

    // gap.x = cos(angle - heading), gap.y = sin(angle - heading), so every
    // lobe is periodic and there is no branch-cut flash at +/- pi.
    float2 gap = float2(
        dot(radial, heading),
        radial.y * heading.x - radial.x * heading.y
    );
    float head = exp((clamp(gap.x, -1.0, 1.0) - 1.0) * 560.0);
    float2 behindA = eclipseMul(gap, float2(cos(0.12), dir * sin(0.12)));
    float2 behindB = eclipseMul(gap, float2(cos(0.32), dir * sin(0.32)));
    float2 behindC = eclipseMul(gap, float2(cos(0.62), dir * sin(0.62)));
    float tailA = exp((clamp(behindA.x, -1.0, 1.0) - 1.0) * 180.0);
    float tailB = exp((clamp(behindB.x, -1.0, 1.0) - 1.0) * 70.0);
    float tailC = exp((clamp(behindC.x, -1.0, 1.0) - 1.0) * 34.0);
    float flareHead = head * env;
    float flareWake = (0.58 * tailA + 0.27 * tailB + 0.15 * tailC) * env;

    // Corona lanes: a razor line at the inner edge plus a restrained broad aura.
    float rim = smoothstep(0.330, 0.345, radius)
              * (1.0 - smoothstep(0.470, 0.488, radius));
    float lane = 1.0 - smoothstep(0.8 * px, 2.2 * px, abs(radius - 0.338));
    float auraX = (radius - 0.370) / 0.048;
    float aura = exp(-(auraX * auraX)) * rim;
    float disk = 1.0 - smoothstep(0.488, 0.500, radius);

    // Integer harmonic filaments give the gliding flare a silk-like corona
    // texture while remaining periodic without angular branch cuts or noise.
    float2 z2 = eclipseMul(radial, radial);
    float2 z3 = eclipseMul(z2, radial);
    float2 z4 = eclipseMul(z2, z2);
    float2 z7 = eclipseMul(z4, z3);
    float filament = 0.62 + 0.38 * (0.60 * z3.x + 0.40 * z7.x);
    float flare = (flareHead + 0.45 * flareWake) * lane * filament;

    // Drag catchlight approaches zero continuously at pull = 0.
    float side = smoothstep(-0.08, 0.45, rel.x * sign(pull));
    float dragLight = abs(pull) * side * rim;

    float3 silver = float3(0.91, 0.95, 1.0);
    float3 paleGold = float3(1.0, 0.82, 0.48);
    float3 waveColor = mix(silver, paleGold, 0.36);
    float3 accent = clamp(uAccent, float3(0.0), float3(1.0));
    float3 nextColor = mix(mix(silver, paleGold, 0.58), accent, 0.12);
    float3 amber = float3(0.86, 0.42, 0.14);
    float3 indigo = float3(0.23, 0.18, 0.48);
    float3 prevColor = mix(mix(indigo, amber, 0.32), accent, 0.18);
    float3 flareColor = dir > 0.0 ? nextColor : prevColor;

    // Multiplication catches the existing corona artwork; additive light is
    // required to reveal the shockwave over the opaque black lunar center.
    float waveLight = crest * 0.40 + echo * 0.14 + halo * 0.09;
    float3 light = waveColor * (waveLight * disk);
    light += flareColor * (flare * 0.46 + flareWake * aura * 0.15);
    light += silver * (flareHead * lane * 0.14);
    light += mix(flareColor, silver, 0.68)
           * (dragLight * (lane * 0.12 + aura * 0.045));

    float boost = rim * (halo * 0.20 + flare * 0.42 + dragLight * 0.12)
                + disk * packet * 0.05;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

### Concise integration checklist

- Add the Section 2 implementation as `app/src/main/java/com/andykrd/booxturner/ui/SolarEclipseCanvas.kt` with package `com.andykrd.booxturner.ui`.
- Add `SOLAR_ECLIPSE_AGSL` to `SkinShaders.kt`, add a `SOLAR_ECLIPSE` shader preset, and route the corresponding `ReaderBackground` enum value through `resolveShaderPreset()` and `shaderSourceFor()` in the same way as the existing skins.
- Add the exact Section 1 `ReaderSkinStyle` values to the skin registry, using `nextFlashColor` as the NEXT accent and `prevFlashColor` as the PREV accent.
- Feed `coronaAngleDeg` as an unwrapped bezel/page-turn phase. For rotary bezel motion, force Canvas-only operation: `renderEffect = null`, `dragNormalized = 0f`, `flashAlpha = 0f`, and do not emit a duplicate skin haptic.
- For tap/swipe shader feedback, pass `uDir = +1f` for NEXT and `uDir = -1f` for PREV, the exact touch origin in pixels, and the active accent color; keep the shader unbound when idle.
- Verify on Watch 7 at 480 x 480: the static inner 144 px radius is pure black, the final opaque safety disk radius is 146 px, the diamond gleam remains singular, outer wisps counter-rotate at `-0.38x`, and no bitmap assets or per-frame `Path` allocations are present.
