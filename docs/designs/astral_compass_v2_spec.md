# Astral Compass v2 — procedural horological material specification

## Section 1 — Horological material and motion upgrade

Target: Galaxy Watch 7, 480 × 480 round AMOLED, 340 dpi, Mali-G68, API 36. All dimensions below are design pixels scaled by `size.minDimension / 480`; do not convert them to dp. Zero bitmap assets. This document supplies replacement source, not a verified device build. Only the three requested source references were consulted; builds, Gradle and ADB are intentionally reserved for integration.

### Visual construction

1. **Platinum and midnight enamel, radius 200–235.** An EvenOdd annulus gives the enamel bed a true hole. Closely spaced radial color stops create recessed gunmetal shoulders, blue-black enamel and a thin reflective lip. Fine concentric machining strokes stay subordinate to the 72 five-degree divisions. A broad diagonal platinum reflection supplies studio contrast without washing out the enamel. Eight indices have separate frost and platinum-indigo facets, a black silhouette and a crisp ridge. Cardinal diamonds are larger than diagonal diamonds.
2. **Celestial rete, radius 154–198.** Two eccentric elliptical arc pairs form double rails. A black undercut, broad antique-brass gradient and displaced fine gilt edge give each rail a sculpted section. A remembered annular clipping path bounds all moving celestial geometry. Nineteen fixed, deterministic stars retain v1's constellations, with three color temperatures and multiple magnitudes. Only the three brightest have four tapered diffraction rays. A five-disc lunar register centered on 60 degrees (two o'clock) uses clipped dark shadow discs and a fine upper-left rim. It is decorative, not a computed ephemeris.
3. **Fixed sapphire pointers.** Four stationary split facets sit above both moving planes. Black keylines protect the silhouette over moving ticks. The north pointer reaches farther inward. Drag brightens only its corresponding horizontal pointer; flash gives a restrained catchlight. The accent tint is capped so the platinum still reads as metal.

### Motion, ownership and black clearing

- Retain the exact composable signature. `outerAngleDeg` and `innerAngleDeg` are independent unwrapped angles, as in v1. The caller must supply `innerAngleDeg = (-0.48 * outerUnwrappedDouble).toFloat()` for this design. Do not multiply an already scaled inner angle a second time. Reduce each supplied angle in Double, after the caller's ratio multiplication; finite-guard both inputs. Float inputs cannot recover precision already lost by a very large caller accumulator: retain the caller accumulator in Double when integrating.
- `remember { AstralGeometry() }` owns every Path, Brush, Stroke and fixed point array. No mutable Path singleton and no Path construction or mutation during drawing. Geometry is in 480-pixel coordinates; a resize changes only the transform.
- Paint an opaque black **146-pixel radius disk last inside the Canvas**, after the pointers. This fully protects the nominal 144-pixel (`0.30 * minDim`) clearing from geometry and antialiasing. Text and HUD must be separate, later siblings, outside the background RenderEffect.
- The touch shader intentionally paints a transient silver-sapphire wave across that black clearing. Thus the center is exactly black in the Canvas and at rest; it cannot simultaneously remain output-black during an additive center-crossing wave. The disk precedes the RenderEffect. Do not paint another disk after that effect, which would erase the requested wave. Foreground labels/pills stay unaffected by refraction.
- Rotary input is **Canvas-only**: caller sets `renderEffect = null`, `dragNormalized = 0f`, `flashAlpha = 0f`. This composable installs no RenderEffect and cannot enforce the parent's input-source policy itself.
- Lighting is deterministic: fixed diagonal studio lighting on the bed; engraved facets and rete gradients rotate with their hardware. No random flicker, clock, bitmap upload or continuous animation at rest.

### Shader engineering contract

All seven original uniforms retain their names and types. `uOrigin` is the actual touch point in the background layer's pixel coordinates, not normalized coordinates or a screen-global offset. Resolution must match that layer. The host supplies finite inputs, progress in 0–1, positive direction for NEXT and negative for PREV. A touch-relative Gaussian crest and trailing sapphire packet expand beyond the farthest dial edge before the envelope closes. A single displaced source sample ignites existing material detail. Angular lobes use dot products of unit vectors (equivalent to cosine of the gap), so there is no atan branch cut at all. Integer complex harmonics give periodic stardust. No pow, texture noise, additional samples or dynamic loops.

At progress 0 or 1 and drag 0, the shader is an identity at pixel centers; the production host should remove the effect entirely when idle. Refraction is restricted to the material annulus, at most about 1.2 design pixels; the additive wave can cross the center. Preserve premultiplied alpha by scaling added light by source alpha and clamping RGB to alpha. This is a material proposal, not a claim of measured GPU cost or AMOLED luminance.

## Section 2 — Complete replacement `AstralCompassCanvas.kt`

Replace the entire file with this block. Private helper names are prefixed to avoid clashes with other skin files. No Android framework drawing APIs or external dependencies are required.

```kotlin
package com.andykrd.booxturner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun astralPoint(degrees: Double, radius: Float): Offset {
    val a = (degrees - 90.0) * PI / 180.0
    return Offset((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
}

private fun astralAnnulus(inner: Float, outer: Float) = Path().apply {
    fillType = PathFillType.EvenOdd
    addOval(Rect(-outer, -outer, outer, outer))
    addOval(Rect(-inner, -inner, inner, inner))
}

private fun astralTicks(major: Boolean) = Path().apply {
    for (a in 0 until 360 step 5) {
        if ((a % 15 == 0) != major) continue
        val root = astralPoint(a.toDouble(), if (major) 216f else 223f)
        val tip = astralPoint(a.toDouble(), 230f)
        moveTo(root.x, root.y)
        lineTo(tip.x, tip.y)
    }
}

// Center line divides two triangular facets. All contours are built once.
private class AstralFacet(y: Float, width: Float, halfHeight: Float) {
    val left = Path().apply {
        moveTo(0f, y - halfHeight)
        lineTo(0f, y + halfHeight)
        lineTo(-width, y)
        close()
    }
    val right = Path().apply {
        moveTo(0f, y - halfHeight)
        lineTo(width, y)
        lineTo(0f, y + halfHeight)
        close()
    }
    val outline = Path().apply {
        moveTo(0f, y - halfHeight)
        lineTo(width, y)
        lineTo(0f, y + halfHeight)
        lineTo(-width, y)
        close()
    }
    val top = Offset(0f, y - halfHeight + 0.6f)
    val bottom = Offset(0f, y + halfHeight - 0.6f)
}

private class AstralPointer(reach: Float) {
    val left = Path().apply {
        moveTo(0f, -237f)
        lineTo(-3.6f, -234.5f)
        lineTo(0f, -reach)
        close()
    }
    val right = Path().apply {
        moveTo(0f, -237f)
        lineTo(3.6f, -234.5f)
        lineTo(0f, -reach)
        close()
    }
    val outline = Path().apply {
        moveTo(0f, -237f)
        lineTo(3.6f, -234.5f)
        lineTo(0f, -reach)
        lineTo(-3.6f, -234.5f)
        close()
    }
    val tip = Offset(0f, -reach)
}

private data class AstralStar(val point: Offset, val radius: Float, val color: Color)

private class AstralGeometry {
    val frost = Color(0xFFF0F4FF)
    val platinum = Color(0xFFB5C4D8)
    val ice = Color(0xFF8DA8D7)
    val fine = Stroke(0.75f)
    val tickStroke = Stroke(1.15f)
    val keyline = Stroke(2.2f)
    val railBody = Stroke(2.4f)
    val railShadow = Stroke(4f)
    val bed = astralAnnulus(200f, 235f)
    val skyClip = astralAnnulus(154f, 198f)
    val minorTicks = astralTicks(false)
    val majorTicks = astralTicks(true)
    val principal = AstralFacet(-210f, 3.4f, 6.2f)
    val diagonal = AstralFacet(-210f, 2.4f, 4.4f)
    val north = AstralPointer(221f)
    val cardinal = AstralPointer(226f)
    val enamel = Brush.radialGradient(
        0.00f to Color(0xFF020306),
        0.850f to Color(0xFF020306),
        0.857f to Color(0xFF697386),
        0.866f to Color(0xFF151B2A),
        0.885f to Color(0xFF26334B),
        0.910f to Color(0xFF0A1224),
        0.960f to Color(0xFF080D18),
        0.984f to Color(0xFF353F51),
        0.991f to Color(0xFF8A96A7),
        1.000f to Color(0xFF111721),
        center = Offset.Zero, radius = 235f
    )
    val silver = Brush.linearGradient(
        0f to Color(0xFF52617B),
        0.24f to Color(0xFFDCE6F3),
        0.39f to Color(0xFFF6F8FF),
        0.48f to Color(0xFF8696AE),
        0.65f to Color(0xFF28334D),
        1f to Color(0xFFA8B9D2),
        start = Offset(-220f, -200f), end = Offset(220f, 190f)
    )
    val brass = Brush.linearGradient(
        0f to Color(0xFF4D3521),
        0.22f to Color(0xFFAE8551),
        0.38f to Color(0xFFF2D99C),
        0.49f to Color(0xFF9A723C),
        0.64f to Color(0xFF463323),
        0.83f to Color(0xFFC9A66C),
        1f to Color(0xFF73512F),
        start = Offset(-190f, -180f), end = Offset(190f, 190f)
    )
    val giltEdge = Brush.linearGradient(
        colors = listOf(Color(0xFF977246), Color(0xFFFFE6AC), Color(0xFF725131)),
        start = Offset(-190f, -180f), end = Offset(190f, 190f)
    )
    val moonGold = Brush.linearGradient(
        0f to Color(0xFFFFE9AE),
        0.35f to Color(0xFFD6B371),
        0.65f to Color(0xFFA3793E),
        1f to Color(0xFF4C3523),
        start = Offset(-4f, -182f), end = Offset(4f, -174f)
    )
    val machining = Path().apply {
        for (i in 0..10) {
            val r = 202.8f + i * 2.65f
            addOval(Rect(-r, -r, r, r))
        }
    }
    val rails = Path().apply {
        arcTo(Rect(-191f, -197f, 193f, 183f), -122f, 245f, true)
        arcTo(Rect(-187.5f, -193.5f, 189.5f, 179.5f), -122f, 245f, true)
        arcTo(Rect(-173f, -158f, 163f, 178f), 24f, 258f, true)
        arcTo(Rect(-169.5f, -154.5f, 159.5f, 174.5f), 24f, 258f, true)
    }
    val stars = arrayOf(
        AstralStar(astralPoint(8.0, 177f), 2.1f, frost),
        AstralStar(astralPoint(18.0, 165f), 1.15f, ice),
        AstralStar(astralPoint(29.0, 180f), 1.65f, Color(0xFFFFE6B4)),
        AstralStar(astralPoint(41.0, 174f), 1.2f, ice),
        AstralStar(astralPoint(53.0, 190f), 1.5f, frost),
        AstralStar(astralPoint(77.0, 157f), 1.1f, ice),
        AstralStar(astralPoint(107.0, 184f), 1.4f, Color(0xFFFFE6B4)),
        AstralStar(astralPoint(119.0, 167f), 1.7f, frost),
        AstralStar(astralPoint(129.0, 178f), 2.15f, ice),
        AstralStar(astralPoint(143.0, 169f), 1.25f, frost),
        AstralStar(astralPoint(176.0, 191f), 1.1f, ice),
        AstralStar(astralPoint(196.0, 159f), 1.35f, Color(0xFFFFE6B4)),
        AstralStar(astralPoint(228.0, 172f), 2.1f, Color(0xFFFFE6B4)),
        AstralStar(astralPoint(237.0, 187f), 1.3f, ice),
        AstralStar(astralPoint(248.0, 181f), 1.6f, frost),
        AstralStar(astralPoint(260.0, 163f), 1.2f, ice),
        AstralStar(astralPoint(281.0, 188f), 1.45f, frost),
        AstralStar(astralPoint(315.0, 162f), 1.15f, ice),
        AstralStar(astralPoint(339.0, 191f), 1.55f, Color(0xFFFFE6B4))
    )
    val links = Path().apply {
        for (figure in arrayOf(0..4, 6..9, 12..15)) {
            for (i in figure) {
                val p = stars[i].point
                if (i == figure.first) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
    }
    val glints = Path().apply {
        for (s in stars) {
            if (s.radius < 2f) continue
            val x = s.point.x
            val y = s.point.y
            moveTo(x, y - 5.2f)
            lineTo(x + 0.65f, y - 0.65f)
            lineTo(x + 4f, y)
            lineTo(x + 0.65f, y + 0.65f)
            lineTo(x, y + 5.2f)
            lineTo(x - 0.65f, y + 0.65f)
            lineTo(x - 4f, y)
            lineTo(x - 0.65f, y - 0.65f)
            close()
        }
    }
    val moonClip = Path().apply { addOval(Rect(-3.6f, -181.6f, 3.6f, -174.4f)) }
    val moonRim = Path().apply {
        arcTo(Rect(-3.6f, -181.6f, 3.6f, -174.4f), 195f, 110f, true)
    }
    val moonShifts = floatArrayOf(1.2f, 2.7f, 0f, -2.7f, -1.2f)
}

private fun DrawScope.astralBezel(g: AstralGeometry) {
    // Bed is lit in stationary studio space; only graduations rotate above it.
    drawPath(g.bed, g.enamel)
    drawPath(g.machining, g.silver, alpha = 0.12f, style = g.fine)
    drawCircle(Color.Black, 200.6f, Offset.Zero, style = g.tickStroke)
    drawCircle(g.silver, 202f, Offset.Zero, alpha = 0.72f, style = g.fine)
    drawCircle(g.silver, 234.5f, Offset.Zero, alpha = 0.85f, style = g.fine)
}

private fun DrawScope.astralDegrees(g: AstralGeometry) {
    drawPath(g.minorTicks, g.ice, alpha = 0.7f, style = g.fine)
    drawPath(g.majorTicks, g.platinum, style = g.tickStroke)
    for (i in 0..7) rotate(i * 45f, Offset.Zero) {
        val d = if (i % 2 == 0) g.principal else g.diagonal
        drawPath(d.outline, Color.Black, style = g.keyline)
        drawPath(d.left, g.frost)
        drawPath(d.right, Color(0xFF65748F))
        drawLine(g.platinum, d.top, d.bottom, 0.65f)
    }
}

private fun DrawScope.astralSky(g: AstralGeometry) {
    clipPath(g.skyClip) {
        drawPath(g.links, g.ice, alpha = 0.34f, style = g.fine)
        drawPath(g.rails, Color.Black, style = g.railShadow)
        drawPath(g.rails, g.brass, style = g.railBody)
        withTransform({ translate(-0.45f, -0.5f) }) {
            drawPath(g.rails, g.giltEdge, alpha = 0.85f, style = g.fine)
        }
        drawPath(g.glints, g.platinum, alpha = 0.6f)
        for (s in g.stars) {
            drawCircle(Color.Black, s.radius + 0.45f, s.point)
            drawCircle(s.color, s.radius, s.point)
            if (s.radius >= 1.6f) {
                drawCircle(g.frost, s.radius * 0.4f, s.point + Offset(-0.25f, -0.25f))
            }
        }
        for (phase in 0..4) rotate(44f + phase * 8f, Offset.Zero) {
            val p = Offset(0f, -178f)
            drawCircle(Color.Black, 4.6f, p)
            drawCircle(g.moonGold, 3.6f, p)
            if (phase != 2) clipPath(g.moonClip) {
                drawCircle(Color(0xFF05070C), 3.65f, p + Offset(g.moonShifts[phase], 0f))
            }
            drawPath(g.moonRim, Color(0xFFFFE3A0), alpha = 0.65f, style = g.fine)
        }
    }
}

@Composable
internal fun AstralCompassBackground(
    outerAngleDeg: Float,
    innerAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { AstralGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (!unit.isFinite() || unit <= 0f) return@Canvas
        val outer = if (outerAngleDeg.isFinite()) outerAngleDeg.toDouble() else 0.0
        val inner = if (innerAngleDeg.isFinite()) innerAngleDeg.toDouble() else 0.0
        val outerReduced = (outer % 360.0).toFloat()
        val innerReduced = (inner % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) dragNormalized.coerceIn(-1f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val origin = center
        val g = geometry
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            astralBezel(g)
            rotate(outerReduced, Offset.Zero) { astralDegrees(g) }
            rotate(innerReduced, Offset.Zero) { astralSky(g) }
            for (i in 0..3) rotate(i * 90f, Offset.Zero) {
                val pointer = if (i == 0) g.north else g.cardinal
                drawPath(pointer.outline, Color.Black, style = g.keyline)
                drawPath(pointer.left, g.platinum)
                drawPath(pointer.right, Color(0xFF344F7A))
                drawLine(g.frost, Offset(0f, -236f), pointer.tip, 0.65f)
                val pull = when (i) {
                    1 -> drag.coerceAtLeast(0f)
                    3 -> (-drag).coerceAtLeast(0f)
                    else -> 0f
                }
                val catchLight = (flash * 0.16f + pull * 0.22f).coerceIn(0f, 0.38f)
                if (catchLight > 0f) {
                    drawPath(pointer.left, g.frost, alpha = catchLight)
                    drawPath(pointer.right, accentColor, alpha = catchLight * 0.3f)
                }
            }
            // Final Canvas operation: opaque safety disk, including AA margin.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
```

## Section 3 — Complete replacement `ASTRAL_COMPASS_AGSL`

Replace only the existing constant in `SkinShaders.kt`; retain its preset mapping and host plumbing. The helper is inside this shader's source string, so it cannot collide with helpers in other shader strings.

```kotlin
private const val ASTRAL_COMPASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex multiplication: integer harmonics stay periodic at every angle.
float2 astralMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.065, p)
              * (1.0 - smoothstep(0.76, 1.0, p));
    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    float material = smoothstep(0.305, 0.325, radius)
                   * (1.0 - smoothstep(0.490, 0.500, radius));

    // Touch-relative propagation; maximum dial distance is offset + 0.5 dim.
    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float2 normal = delta / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.035) * 1.40;
    float c0 = wave / 0.0038;
    float c1 = (wave + 0.016) / 0.0065;
    float h0 = (wave + 0.009) / 0.025;
    float lead = exp(-c0 * c0) * env;
    float echo = exp(-c1 * c1) * env;
    float halo = exp(-h0 * h0) * env;
    // Bound displacement; no source refraction in the central clearing.
    float displacement = sin(wave * 145.0) * halo * material * 0.0025 * dim;
    float2 sampleAt = clamp(fragCoord - normal * displacement,
                            float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    // Start near the touch bearing. Center taps use twelve o'clock.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 5.20 * p;
    float2 heading = astralMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(angle - head), gap.y = sin(angle - head).
    // Clamp only roundoff: exponents must never become positive.
    float2 gap = float2(dot(radial, heading),
                        radial.y * heading.x - radial.x * heading.y);
    float head = exp((clamp(gap.x, -1.0, 1.0) - 1.0) * 920.0);
    float2 behindA = astralMul(gap, float2(cos(0.13), dir * sin(0.13)));
    float2 behindB = astralMul(gap, float2(cos(0.36), dir * sin(0.36)));
    float2 behindC = astralMul(gap, float2(cos(0.70), dir * sin(0.70)));
    float wakeA = exp((clamp(behindA.x, -1.0, 1.0) - 1.0) * 170.0);
    float wakeB = exp((clamp(behindB.x, -1.0, 1.0) - 1.0) * 48.0);
    float wakeC = exp((clamp(behindC.x, -1.0, 1.0) - 1.0) * 24.0);
    float wake = 0.55 * wakeA + 0.29 * wakeB + 0.12 * wakeC;
    float laneX = (radius - 0.466) / 0.0032;
    float orbit = exp(-laneX * laneX);
    float auraX = (radius - 0.466) / 0.012;
    float aura = exp(-auraX * auraX);

    // 73 grains per revolution. Integer complex powers avoid angle wrapping.
    float2 z2 = astralMul(radial, radial);
    float2 z4 = astralMul(z2, z2);
    float2 z8 = astralMul(z4, z4);
    float2 z16 = astralMul(z8, z8);
    float2 z32 = astralMul(z16, z16);
    float2 z64 = astralMul(z32, z32);
    float2 z73 = astralMul(astralMul(z64, z8), radial);
    float grain = smoothstep(0.80, 0.995, z73.x);
    float shimmer = 0.35 + 0.65 * (0.5 + 0.5 * cos(p * 39.0 + z8.y * 3.0));
    float dustX = (radius - 0.472 - 0.0022 * z8.y) / 0.0019;
    float dust = exp(-dustX * dustX) * grain * shimmer * (wakeB + 0.5 * wakeC);

    float rim = smoothstep(0.414, 0.445, radius)
              * (1.0 - smoothstep(0.485, 0.496, radius));
    // Pull magnitude kills the sign discontinuity at zero exactly.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * rim;
    float3 silver = float3(0.89, 0.96, 1.0);
    float3 sapphire = float3(0.10, 0.24, 0.62);
    float3 metal = dir > 0.0 ? float3(0.61, 0.80, 1.0)
                            : float3(1.0, 0.73, 0.37);
    metal = mix(metal, clamp(uAccent, float3(0.0), float3(1.0)), 0.10);
    float3 light = disk * (silver * (lead * 0.46 + echo * 0.12)
                          + sapphire * halo * 0.17);
    light += env * disk * (silver * head * orbit * 0.80
                         + metal * (wake * orbit * 0.43
                                  + head * aura * 0.10 + dust * 0.44));
    light += mix(metal, silver, 0.65) * dragLight * (0.035 + aura * 0.13);
    // Multiplication reveals sampled tick/arc/star detail; addition reveals black.
    float boost = material * (lead * 0.70 + halo * 0.24)
                + rim * env * (head * aura * 0.30 + wake * orbit * 0.22)
                + dragLight * 0.16;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

### Diff and integration notes

- Canvas: replace top-level mutable geometry with one remembered owner; introduce solid annulus/chamfers, split diamond facets, double brass rails, refined stars, five clipped lunar discs and fixed pointers; add final 146 px safety disk and finite Double angle reduction. The function name, visibility, parameter order/default and package remain unchanged.
- Shader: replace wrapped angular subtraction and discontinuous tail windows with periodic unit-vector lobes; retain one source sample, original uniforms and premultiplied output. Touch displacement is annulus-only, while additive crests traverse the black background. NEXT remains cool and PREV warm even with accent tinting.
- Host: confirm the existing inner angle already has the −0.48 ratio; use an unwrapped Double accumulator before multiplying and independently reducing phases. Do not derive the inner angle from the outer angle after modulo, which would jump on wrap. Keep foreground content outside the effect and map touch coordinates into the effect's local bounds. The user-facing signature accepts Float, so any future extreme-duration precision guarantee must also address the caller.
- Rotary: explicitly bypass the background effect and send zero drag/flash for rotary events; do not infer touch animation from angle changes. No change to shader registration, manifests, Gradle or dependencies is required by these blocks.

### Coordinator validation gates (not executed here)

1. Compile the two extracted replacements with the project's Kotlin 2.x / Compose BOM 2025.03.01 / SDK 36 configuration. Compile the runtime shader on API 36; source review cannot substitute for SkSL compiler validation.
2. Canvas screenshots at 480 × 480: verify exact black pixels throughout radius 144 before the effect, visible enamel shoulders, eight facets, 72 ticks, clipped moons, fixed pointers and no intrusion into foreground HUD. Test a second size and non-square bounds for centering/scaling.
3. Test unwrapped positive/negative angle sequences across outer 360 degrees and outer 750 degrees (the latter completes one -360-degree inner revolution), separate instances, resize, and NaN/infinite angle/drag/flash inputs. Verify no per-frame Path construction and no shared geometry mutation. Float.MAX_VALUE must remain finite after modulo; it is not expected to preserve sub-degree information.
4. Shader identity at progress 0 and 1 with drag 0; center and edge origins; both directions; live drag −1, 0, +1; repeated transitions crossing the left-hand axis. Check samples on both sides of that axis approach the same color. Inspect the comet direction and trailing dust, not only still frames.
5. On Watch 7, inspect readability during the center-crossing crest, check alpha/fringe behavior, and measure GPU/frame timing versus v1 and Liquid Mercury on the same display settings. The narrowest features are roughly one design pixel: assess shimmer and aliasing at actual watch size. If needed, lower dust/crest intensity before widening geometry; avoid extra samples or blur layers.

### Static review performed

The proposed shader contains one `contents.eval(sampleAt)`, zero `pow` calls and zero `atan` calls; every uniform participates in main's output. Gaussian exponents are nonpositive and angular quantities are periodic functions of vectors. All Path constructors are in helpers called by the remembered geometry owner or its own initialization, never in the Canvas draw lambda. Existing Kotlin/Gradle source was not modified; compilation, rendering and device performance remain unverified.
