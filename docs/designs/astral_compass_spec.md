# Astral Compass · Boox Turner

## 1. Visual and motion design

On the 480 px Galaxy Watch 7 dial, leave the central 144 px radius solid OLED black for NEXT, SWIPE ← PREV and the existing HUD pills. The engraving begins about 8 px beyond this clearing. All dimensions below use a 480-unit master diameter scaled uniformly by the shorter screen side. This preserves optical stroke weights independently of Android display density. The dial uses 0 KB of bitmap assets.

| Plane | Engraving at rest | Motion |
|---|---|---|
| Outer degree ring | Platinum and midnight-indigo rails at radii 202 and 234. A 72-division scale hangs from the outer rail. Longer quarter-hour groups carry light catches every 15°, with kite-shaped diamond indices at each 45° and a larger cut at each 90°. | One accepted NEXT advances clockwise 15°, PREV reverses by 15°. |
| Inner astrolabe | Two incomplete eccentric brass orbits thread through an icy-indigo star chart. Three irregular linked figures alternate with isolated stars and a small set of lunar phases. A few four-point glints interrupt the otherwise matte metal. | Counter-rotate by 0.48 times the outer travel, including fractional input. |
| Fixed glass | Four small split-facet sapphire notches sit just inside the physical rim, with a bright silver edge and a longer north tip. Black keylines keep them visible as the diamonds pass beneath. | Fixed to the case at 12, 3, 6 and 9 o’clock. |

Use this branch in the existing style resolver.

```kotlin
ReaderBackground.ASTRAL_COMPASS -> ReaderSkinStyle(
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
```

Use one continuous unwrapped angle for both wheels. Add the live horizontal drag preview once at the caller (18° at full deflection, matching the existing dial convention). On release, settle from the displayed angle to the accepted page detent, or back to the original detent on cancellation. Derive the inner angle before reducing either angle modulo 360°. Feed the bezel's signed fractional travel into the same phase, with one full detent worth of travel per page step. Consume each crossed detent once so an accepted rotary page event cannot advance the dial twice. Bezel motion uses geometry alone, with no shader, flash, added sound or idle clock. Touch turns briefly illuminate the center with a moving wave. Keep the HUD and reading glyphs above the effect.


## 2. AstralCompassCanvas.kt

The Canvas draws three planes in one pass. Paths batch the graduations and constellation links by ink. Star coordinates, faceted silhouettes and stroke styles are built once. All drawing commands below the master transform use 480-unit coordinates relative to the center.

```kotlin
package com.andykrd.booxturner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val midnight = Color(0xFF3B4269)
private val platinum = Color(0xFFACBBD0)
private val frost = Color(0xFFE1EBFC)
private val brass = Color(0xFF95734B)
private val gilt = Color(0xFFD8BC87)
private val ice = Color(0xFF8699C8)
private val fine = Stroke(width = 0.9f)
private val medium = Stroke(width = 1.35f)

private fun polar(degrees: Int, radius: Float): Offset {
    val a = (degrees - 90) * PI / 180.0
    return Offset((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
}

private fun divisions(major: Boolean) = Path().apply {
    for (angle in 0 until 360 step 5) {
        if ((angle % 15 == 0) != major) continue
        val root = polar(angle, if (major) 213f else 222f)
        val tip = polar(angle, 230f)
        moveTo(root.x, root.y)
        lineTo(tip.x, tip.y)
    }
}

private val fineTicks = divisions(false)
private val tallTicks = divisions(true)

private fun diamond(width: Float, height: Float) = Path().apply {
    moveTo(0f, -210f - height)
    lineTo(width, -210f)
    lineTo(0f, -210f + height)
    lineTo(-width, -210f)
    close()
}

private val principal = diamond(3.2f, 6.6f)
private val diagonal = diamond(2.1f, 4.1f)

private data class Star(val point: Offset, val radius: Float)
private fun star(deg: Int, r: Int, mass: Float) = Star(polar(deg, r.toFloat()), mass)

private val stars = arrayOf(
    star(8, 177, 2.1f), star(18, 165, 1.15f), star(29, 180, 1.65f),
    star(41, 174, 1.2f), star(53, 190, 1.5f), star(77, 157, 1.1f),
    star(107, 184, 1.4f), star(119, 167, 1.7f), star(129, 178, 2.15f),
    star(143, 169, 1.25f), star(176, 191, 1.1f), star(196, 159, 1.35f),
    star(228, 172, 2.1f), star(237, 187, 1.3f), star(248, 181, 1.6f),
    star(260, 163, 1.2f), star(281, 188, 1.45f), star(315, 162, 1.15f),
    star(339, 191, 1.55f)
)

private val links = Path().apply {
    for (figure in arrayOf(0..4, 6..9, 12..15)) {
        for (i in figure) {
            val p = stars[i].point
            if (i == figure.first) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
    }
}

private fun DrawScope.drawDegrees() {
    drawCircle(midnight, 234f, Offset.Zero, style = fine)
    drawCircle(platinum, 231.5f, Offset.Zero, style = fine, alpha = 0.72f)
    drawCircle(midnight, 202f, Offset.Zero, style = fine)
    drawPath(fineTicks, ice, alpha = 0.74f, style = fine)
    drawPath(tallTicks, platinum, style = medium)
    for (i in 0 until 8) {
        rotate(i * 45f, Offset.Zero) {
            val cut = if (i % 2 == 0) principal else diagonal
            drawPath(cut, midnight)
            drawPath(cut, platinum, style = fine)
            drawLine(frost, Offset(0f, -213f), Offset(0f, -209f), 1f)
        }
    }
}

private fun DrawScope.drawSky() {
    drawArc(brass, -118f, 216f, false, Offset(-190f, -199f),
        Size(386f, 379f), style = fine)
    drawArc(gilt, 111f, 93f, false, Offset(-190f, -199f),
        Size(386f, 379f), alpha = 0.8f, style = fine)
    drawArc(midnight, 28f, 261f, false, Offset(-162f, -153f),
        Size(323f, 316f), style = medium)
    drawPath(links, ice, alpha = 0.64f, style = fine)
    for (s in stars) {
        val p = s.point
        if (s.radius > 2f) {
            drawLine(ice, p - Offset(4.4f, 0f), p + Offset(4.4f, 0f), 0.95f)
            drawLine(platinum, p - Offset(0f, 5.5f), p + Offset(0f, 5.5f), 1f)
        }
        drawCircle(if (s.radius > 1.5f) frost else ice, s.radius, p)
    }
    // A small lunar register, read tangentially along the two o'clock arc.
    for (phase in 0..2) {
        rotate(72f + phase * 7f, Offset.Zero) {
            drawCircle(gilt, 3.3f, Offset(0f, -177f))
            if (phase != 1) {
                val shift = if (phase == 0) 1.8f else -1.8f
                drawCircle(Color.Black, 3.05f, Offset(shift, -177f))
            }
        }
    }
}

private fun indexFacet(reach: Float, left: Boolean) = Path().apply {
    moveTo(0f, -236f)
    lineTo(if (left) -3.4f else 3.4f, -235f)
    lineTo(0f, -reach)
    close()
}

private val northLeft = indexFacet(222f, true)
private val northRight = indexFacet(222f, false)
private val indexLeft = indexFacet(226f, true)
private val indexRight = indexFacet(226f, false)
private val keyline = Stroke(width = 2.4f)
private val sapphire = Color(0xFF516899)

@Composable
internal fun AstralCompassBackground(
    outerAngleDeg: Float,
    innerAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f) return@Canvas
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(outerAngleDeg, Offset.Zero) { drawDegrees() }
            rotate(innerAngleDeg, Offset.Zero) { drawSky() }
            for (i in 0..3) {
                rotate(90f * i, Offset.Zero) {
                    val left = if (i == 0) northLeft else indexLeft
                    val right = if (i == 0) northRight else indexRight
                    drawPath(left, Color.Black, style = keyline)
                    drawPath(right, Color.Black, style = keyline)
                    drawPath(left, platinum)
                    drawPath(right, sapphire)
                    val pull = when (i) {
                        1 -> dragNormalized.coerceIn(0f, 1f)
                        3 -> (-dragNormalized).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    val catchLight = (flashAlpha * 0.45f + pull * 0.24f).coerceIn(0f, 1f)
                    if (catchLight > 0f) drawPath(left, accentColor, alpha = catchLight)
                }
            }
        }
    }
}
```

## 3. ASTRAL_COMPASS_AGSL and integration

The shader takes one background sample per pixel. The ripple has a narrow silver crest inside a broader sapphire halo. Its travel reaches the far edge even from an off-center touch. A signed angular distance gives the comet a rounded nose on either side of the angular seam. The sparse dust catches are attached to the orbit, so each grain brightens and dies as the tail passes.

```kotlin
private const val ASTRAL_COMPASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float dim = max(min(uResolution.x, uResolution.y), 1.0);
    float2 center = 0.5 * uResolution;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float p = clamp(uProgress, 0.0, 1.0);
    float env = smoothstep(0.0, 0.085, p) * (1.0 - smoothstep(0.58, 1.0, p));

    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * reach;
    float narrow = wave / 0.0075;
    float broad = wave / 0.025;
    float crest = exp(-narrow * narrow) * env;
    float halo = exp(-broad * broad) * env;
    float2 normal = delta / max(distPx, 1.0);
    float2 sampleAt = clamp(fragCoord - normal * (halo * 0.005 * dim),
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float tau = 6.2831853;
    float angle = radius > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float headAngle = -1.5707963 + dir * (4.72 * p);
    float signedGap = dir * (angle - headAngle);
    float gap = signedGap - tau * floor(signedGap / tau + 0.5);
    float lane = (radius - 0.463) / 0.0038;
    float orbit = exp(-lane * lane);
    float nose = gap / 0.031;
    float head = exp(-nose * nose) * orbit;
    float tail = smoothstep(-1.30, -0.02, gap) * (1.0 - smoothstep(-0.02, 0.012, gap));
    tail = tail * tail;
    float dustLane = (radius - 0.468 - 0.0025 * sin(23.0 * angle)) / 0.0019;
    float grains = smoothstep(0.71, 0.99, cos(83.0 * angle + sin(9.0 * angle)));
    float dust = exp(-dustLane * dustLane) * grains * tail;

    float rim = smoothstep(0.408, 0.453, radius) * (1.0 - smoothstep(0.48, 0.493, radius));
    float pull = clamp(uDrag, -1.0, 1.0);
    float side = smoothstep(0.05, 0.44, rel.x * sign(pull));
    float dragLight = 0.16 * abs(pull) * side * rim;
    float boost = halo * smoothstep(0.30, 0.32, radius) * 0.87
                + env * rim * (head + tail * 0.32);

    float3 silver = float3(0.84, 0.93, 1.0);
    float3 metal = dir > 0.0 ? float3(0.57, 0.79, 1.0) : float3(0.96, 0.70, 0.39);
    metal = mix(metal, uAccent, 0.28);
    float3 light = float3(0.14, 0.32, 0.76) * halo * 0.23 + silver * crest * 0.28;
    light += metal * (env * (orbit * tail * 0.56 + dust * 0.46) + dragLight);
    light += mix(metal, silver, 0.72) * head * env * 0.92;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

### Integration checklist

- **TurnerModels.kt** — Add `ASTRAL_COMPASS` to `ReaderBackground` and expose “Astral Compass” through the existing skin selector. Preserve existing stored selections when adding the enum value.
- **SkinShaders.kt** — Add the matching preset and both exhaustive mappings. Use the existing cached shader pool, six numeric uniform setters and the `contents` child supplied by the render effect. Keep its active-turn and drag thresholds.
- **ReaderScreen.kt** — Install the Section 1 style and a dedicated background branch. Pass `Modifier.fillMaxSize()`, the displayed outer phase, `-0.48f * outerPhase`, signed live drag, background flash alpha and the direction-specific accent. Draw directly inside the background effect Box with the existing foreground above it. Use the Canvas black fill as the opaque input for additive light.
- **Input routing** — Track the visual event source where touch and rotary events are still distinguishable. Use the actual touch-down point in background-local pixels for taps and swipes. Latch mechanical-only mode on the first rotary delta, cancel any outstanding touch effect, set the Box render effect to null before the pool call, and pass zero drag/flash to the Canvas while rotary drives the phase. Re-enable touch effects on the next touch interaction. Idle uses a null effect and static geometry.
- **Watch 7 acceptance** — At rest, sample the unobstructed center for black and inspect the north tip at low brightness. Try alternating page turns, reversing a partial drag, crossing the 360° boundary and interrupting a touch ripple with the bezel. Look for an anchored glass index, continuous counter-rotation, a wave centered on the contact, and exactly one page per accepted detent. Confirm null effect during rotary and idle, then measure active frame times against 16.7 ms at 60 Hz. Compilation, RuntimeShader creation and device timing are integration checks.

