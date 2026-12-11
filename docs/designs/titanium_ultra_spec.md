# Titanium Ultra

## Section 1 — Visual & motion design

An original precision tool-watch treatment: dark Grade-5 titanium, recessed carbon, crisp silver tooling, International Orange `#FF5A1F`. No logos, decorative numerals, neon haze, clock hands, bitmap assets, or new labels competing with the reader. Geometry uses a centered 480-unit square scaled by `minDim / 480`; units are physical pixels at the target 480 × 480, not dp. At 340 dpi, do not convert these dimensions to dp before drawing.

| Plane | Geometry at 480 px | Finish and motion |
| --- | --- | --- |
| Outer bezel | Radius 199.2–235.2 (0.415–0.49 × minDim) | Dark titanium radial chamfer, 28 fine concentric machining grooves; 60 ticks at 6°, including 12 heavier five-unit batons. Orange primary baton at 12 and small rotating quarter pips. Absolute unwrapped phase, positive clockwise. |
| Carbon / Vernier | Radius 160.8–196.8 (0.335–0.41 × minDim) | Matte recessed track with alternating short diagonal micro-segments and 120 fine Vernier marks. Phase = −0.35 × outer phase, reduced modulo 360 only after multiplication. No text. |
| Fixed case indices | Triangle at y = −237…−225; side stops radius 237 | Titanium outer triangle with inset orange face, pointing inward; tiny silver stops at 3/6/9. Draw after both rotating planes; never rotate the whole composable. |

The 144 px radius center is pure `#000000` at rest, throughout Canvas drag, and throughout rotary motion. Paint an opaque black safety disk of radius 145 last in the Canvas: the extra pixel protects the strict `r < 144` region from antialiasing. Keep `NEXT`, `SWIPE <- PREV`, and HUD pills in the existing foreground sibling, outside the shader layer. The only intentional transient exception to black is the requested thin sapphire tap/swipe wave, composited by AGSL after the safety disk. A permanently black final center and a visible center shockwave cannot coexist; do not paint another safety disk after AGSL or it will erase the wave.

Exact resolver entry (within ReaderScreen.kt, whose style type is private):

```kotlin
ReaderBackground.TITANIUM_ULTRA -> ReaderSkinStyle(
    bgDrawableRes = null,
    primaryColor = Color(0xFFE4E9EC),
    secondaryColor = Color(0xFF98A6AF),
    nextFlashColor = Color(0xFFFF5A1F),
    prevFlashColor = Color(0xFFB8DBE5),
    ringIdleColor = Color.Transparent,
    fontFamily = FontFamily.SansSerif,
    nextLabel = "NEXT",
    bouncePeakScale = 1.025f,
    motionStyle = SkinMotionStyle.ROTARY_DIAL,
    dialStepDegrees = 12f
)
```

Motion contract: accepted NEXT advances +12°, PREVIOUS −12°, with a suggested 220 ms non-overshooting ease-out. Reuse the app's existing event/animation owner; do not introduce a second event loop. Continuous touch drag contributes `dragVal * 18f` exactly once at the caller. Keep the accumulated phase unwrapped, including across direction changes; Canvas derives its two rotations from that phase. On cancellation, return only the drag contribution to zero. Rotary uses the existing continuous delta accumulator and turn semantics, with no autonomous spring back or shader sweep. Do not separately add another 12° if the rotary handler has already advanced the phase for that event.

For rotary events, set `renderEffect = null`, pass zero drag/flash to this background, suppress flash/bounce triggers in the event path, and retain only the existing page-turn haptic owner. This composable generates no haptics. Fixed pointers are stationary geometry; tap/swipe light may briefly catch them, but rotary never lights them artificially.

Tap/swipe: a 340 ms suggested progress animation drives a 1–2 px sapphire compression crest from the exact touch position and a short directional orange/ice tachometer sweep. No full-screen tint or blurred bloom. Drag adds only a restrained bevel reflection. Canvas flash is a restrained optional fallback; integration passes `flashAlpha = 0f` when using AGSL to avoid double lighting. No infinite transitions, clock uniforms, or idle animation. Zero idle **shader** GPU cost means no bound runtime effect, not zero cost for initial Canvas rasterization or unrelated screen redraws.

## Section 2 — Complete TitaniumUltraCanvas.kt

Copy this block into a new UI source file. All paths, brushes, and stroke styles belong to one remembered geometry instance; draw frames allocate no paths, lists, brushes, or geometry arrays. Carbon segments and marks are batched into paths. A single Canvas implements all three planes; no offscreen compositing is needed by Canvas itself.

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun titaniumPoint(degrees: Double, radius: Float): Offset {
    val a = (degrees - 90.0) * PI / 180.0
    return Offset((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
}

private fun titaniumAnnulus(inner: Float, outer: Float): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    addOval(Rect(-outer, -outer, outer, outer))
    addOval(Rect(-inner, -inner, inner, inner))
}

private fun Path.titaniumLine(a: Offset, b: Offset) {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
}

// Rectangular baton with parallel sides in its local radial frame.
private fun Path.titaniumBaton(degrees: Double, inner: Float, outer: Float, width: Float) {
    val a = titaniumPoint(degrees, inner)
    val b = titaniumPoint(degrees, outer)
    val t = titaniumPoint(degrees + 90.0, width * 0.5f)
    moveTo(a.x - t.x, a.y - t.y)
    lineTo(b.x - t.x, b.y - t.y)
    lineTo(b.x + t.x, b.y + t.y)
    lineTo(a.x + t.x, a.y + t.y)
    close()
}

private class TitaniumGeometry {
    val bezel = titaniumAnnulus(199.2f, 235.2f)
    val carbon = titaniumAnnulus(160.8f, 196.8f)
    val grooves = Path()
    val weaveA = Path()
    val weaveB = Path()
    val minorTicks = Path()
    val majorTicks = Path()
    val majorEdges = Path()
    val vernier = Path()
    val vernierMajor = Path()
    val orangeIndex = Path()
    val quarterPips = Path()
    val fixedStops = Path()
    val pointer = Path().apply {
        moveTo(-5f, -237f)
        lineTo(5f, -237f)
        lineTo(0f, -225f)
        close()
    }
    val pointerInset = Path().apply {
        moveTo(-2.8f, -235.4f)
        lineTo(2.8f, -235.4f)
        lineTo(0f, -228f)
        close()
    }
    val hairline = Stroke(width = 0.65f)
    val fine = Stroke(width = 1f)
    val tickStroke = Stroke(width = 1.15f)
    val orange = Color(0xFFFF5A1F)
    val titanium = Brush.radialGradient(
        0.00f to Color(0xFF090B0D),
        0.845f to Color(0xFF090B0D),
        0.850f to Color(0xFF75818A),
        0.861f to Color(0xFF343C42),
        0.89f to Color(0xFF23292E),
        0.96f to Color(0xFF30383E),
        0.986f to Color(0xFF68757E),
        1.00f to Color(0xFF14191D),
        center = Offset.Zero,
        radius = 235.2f
    )
    val batonMetal = Brush.linearGradient(
        0.00f to Color(0xFFE0E7EB),
        0.42f to Color(0xFFABB8C0),
        0.72f to Color(0xFF71818C),
        1.00f to Color(0xFFC6D1D8),
        start = Offset(-180f, -210f),
        end = Offset(180f, 210f)
    )

    init {
        for (i in 0 until 28) {
            val r = 203f + i * 0.94f
            grooves.addOval(Rect(-r, -r, r, r))
        }
        for (i in 0 until 180) {
            val a = i * 2.0
            weaveA.titaniumLine(titaniumPoint(a, 165f), titaniumPoint(a + 1.3, 174f))
            weaveB.titaniumLine(titaniumPoint(a + 1.3, 175f), titaniumPoint(a, 183f))
        }
        for (i in 0 until 60) {
            val a = i * 6.0
            if (i % 5 == 0) {
                majorTicks.titaniumBaton(a, 209f, 229.5f, 3.8f)
                // Narrow raised face, leaving dark chamfer shoulders visible.
                majorEdges.titaniumBaton(a, 211f, 228f, 1.15f)
            } else {
                minorTicks.titaniumLine(titaniumPoint(a, 219f), titaniumPoint(a, 229f))
            }
        }
        orangeIndex.titaniumBaton(0.0, 208f, 230f, 4.8f)
        for (i in 1..3) {
            quarterPips.titaniumBaton(i * 90.0, 203f, 206f, 2.1f)
            fixedStops.titaniumBaton(i * 90.0, 235.8f, 238f, 2.5f)
        }
        for (i in 0 until 120) {
            val a = i * 3.0
            if (i % 10 == 0) {
                vernierMajor.titaniumLine(titaniumPoint(a, 185f), titaniumPoint(a, 193.5f))
            } else {
                vernier.titaniumLine(titaniumPoint(a, 189.5f), titaniumPoint(a, 193.5f))
            }
        }
    }
}

@Composable
internal fun TitaniumUltraBackground(
    bezelAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val g = remember { TitaniumGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (!unit.isFinite() || unit <= 0f) return@Canvas
        val phase = if (bezelAngleDeg.isFinite()) bezelAngleDeg.toDouble() else 0.0
        val outer = (phase % 360.0).toFloat()
        val inner = ((-0.35 * phase) % 360.0).toFloat()
        val pull = if (dragNormalized.isFinite()) dragNormalized.coerceIn(-1f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchAlpha = (abs(pull) * 0.055f + flash * 0.07f).coerceIn(0f, 0.125f)
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            // Plane 2: recessed carbon and counter-moving Vernier.
            rotate(inner, Offset.Zero) {
                drawPath(g.carbon, Color(0xFF0B0E10))
                drawPath(g.weaveA, Color(0xFF1B2227), style = g.hairline)
                drawPath(g.weaveB, Color(0xFF13191D), style = g.hairline)
                drawCircle(Color(0xFF303B43), 161.5f, Offset.Zero, style = g.fine)
                drawCircle(Color(0xFF252F36), 195.5f, Offset.Zero, style = g.fine)
                drawPath(g.vernier, Color(0xFF44535E), style = g.fine)
                drawPath(g.vernierMajor, Color(0xFF7E919E), style = g.tickStroke)
            }
            // Plane 1: the only primary mechanical rotation.
            rotate(outer, Offset.Zero) {
                drawPath(g.bezel, g.titanium)
                drawPath(g.grooves, Color(0xFF080C0F), alpha = 0.35f, style = g.hairline)
                drawPath(g.minorTicks, Color(0xFF9BAAB5), style = g.tickStroke)
                drawPath(g.majorTicks, Color(0xFF55616A))
                drawPath(g.majorEdges, g.batonMetal)
                drawPath(g.orangeIndex, g.orange)
                drawPath(g.quarterPips, g.orange, alpha = 0.72f)
                if (catchAlpha > 0f) {
                    drawPath(g.majorEdges, accentColor, alpha = catchAlpha)
                }
            }
            // Plane 3: case-anchored, intentionally outside both rotate blocks.
            drawPath(g.fixedStops, Color(0xFF91A2AD))
            drawPath(g.pointer, Color(0xFFCAD5DC))
            drawPath(g.pointerInset, g.orange)
            // Last Canvas operation. Foreground labels are a separate sibling.
            drawCircle(Color.Black, 145f, Offset.Zero)
        }
    }
}
```

Static API/type audit: `Canvas` is foundation; `Composable` and `remember` are runtime; `Modifier` is ui; `Offset` and `Rect` are ui.geometry; `Brush`, `Color`, `Path`, `PathFillType` are ui.graphics; `Stroke`, `rotate`, `withTransform` are ui.graphics.drawscope. `drawPath`, `drawCircle`, `drawRect`, `center`, and `size` are DrawScope members, requiring no imports. Gradient varargs are `Pair<Float, Color>`; `Rect` and `Stroke` receive Floats; trig accepts Double and converts to Float for Offset. All helper names are private and Titanium-prefixed; no Android native canvas, bitmap, resource, experimental API, or external dependency is used. This matches the API patterns in LiquidMercuryCanvas.kt and targets Kotlin 2.x / Compose BOM 2025.03.01 / compileSdk 36. This is a source review, not a compiler or device verification; those are explicitly reserved for integration.

## Section 3 — Complete TITANIUM_ULTRA_AGSL and integration

Paste this constant into SkinShaders.kt. It uses exactly the pool's seven inputs. The shader never rotates geometry: Canvas owns rotation, the shader owns transient light and subpixel sapphire compression. It samples the opaque Canvas once and keeps premultiplied alpha valid. The foreground must remain outside this effect.

```kotlin
private const val TITANIUM_ULTRA_AGSL = """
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
    float px = 1.0 / dim;
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.065, p)
              * (1.0 - smoothstep(0.78, 1.0, p));

    // Exact local touch origin; far edge is crossed by p = 0.76.
    float2 delta = fragCoord - uOrigin;
    float distancePx = length(delta);
    float2 normal = delta / max(distancePx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distancePx / dim - p * reach / 0.76;
    float crest = (1.0 - smoothstep(0.45 * px, 1.45 * px, abs(wave))) * env;
    float shoulder = (1.0 - smoothstep(0.50 * px, 1.65 * px,
                                      abs(wave + 2.0 * px))) * env;
    float disk = 1.0 - smoothstep(0.490, 0.498, radius);
    // Subpixel compression only: no blurry multi-sample RGB split.
    float2 sampleAt = clamp(fragCoord - normal * (crest * 0.65 * disk),
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float angle = radius > 0.0001 ? atan(rel.y, rel.x) : 0.0;
    float2 originRel = uOrigin - center;
    float originAngle = length(originRel) > 1.0
                      ? atan(originRel.y, originRel.x) : -1.5707963;
    // Screen y points down, so positive angular movement is clockwise.
    float headAngle = originAngle + dir * 6.2831853 * p;
    float gap = angle - headAngle;
    // Periodic functions eliminate the atan branch-cut seam in both directions.
    float head = exp((cos(gap) - 1.0) * 420.0);
    float tail = exp((cos(gap + dir * 0.14) - 1.0) * 85.0);
    float pulse = (head + 0.24 * tail) * env;
    float bezel = smoothstep(0.415, 0.419, radius)
                * (1.0 - smoothstep(0.486, 0.490, radius));
    float outerBevel = 1.0 - smoothstep(0.8 * px, 2.0 * px, abs(radius - 0.483));
    float innerBevel = 1.0 - smoothstep(0.6 * px, 1.7 * px, abs(radius - 0.420));
    float bevel = max(outerBevel, innerBevel);
    float lane = 1.0 - smoothstep(0.8 * px, 1.8 * px, abs(radius - 0.432));

    // Pull approaches zero continuously. There is no flash during drag-only p=0.
    float side = smoothstep(0.02, 0.43, rel.x * sign(pull));
    float dragLight = abs(pull) * side * bezel;
    float3 orange = float3(1.0, 0.35294118, 0.12156863);
    float3 ice = float3(0.72156863, 0.85882353, 0.89803922);
    float3 silver = float3(0.88, 0.95, 1.0);
    float3 sapphire = float3(0.29, 0.48, 0.65);
    float3 accent = clamp(uAccent, float3(0.0), float3(1.0));
    // Matching resolver accents yield exactly International Orange / tactical ice.
    float3 metal = mix(dir > 0.0 ? orange : ice, accent, 0.22);

    // Multiplication catches existing ticks; additive light also reads on OLED black.
    float glint = bezel * pulse * 0.85 + dragLight * bevel * 0.14;
    float3 light = (silver * crest * 0.36 + sapphire * shoulder * 0.09) * disk;
    light += metal * pulse * bezel * (lane * 0.38 + bevel * 0.24);
    light += silver * head * env * bezel * bevel * 0.18;
    light += mix(ice, accent, 0.12) * dragLight * bevel * 0.10;
    col.rgb = clamp(col.rgb * half(1.0 + glint) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

Safety audit: `contents` is evaluated exactly once at `sampleAt`; `uResolution` determines coordinates and pixel widths; `uOrigin` drives wave center and pulse start; `uProgress` drives radius, envelope, and sweep; `uDir` chooses angular direction and metal palette; `uDrag` drives directional bevel light; `uAccent` contributes to visible pulse/drag color. Every uniform is consumed inside `main`, preventing unused-uniform elimination from breaking the existing setters. `half4 col` is explicitly initialized from `src`; there is no `pow`, no unbounded normalization, no zero-edge-width smoothstep, no reversed smoothstep, no dynamic loop, no new sampler, and no division by touch distance without a guard. All exponential arguments are nonpositive. Alpha is preserved, and RGB is clamped to alpha. Host inputs must be finite, resolution greater than 1 px, and touch origin in this layer's local pixel coordinates, matching the existing pool contract.

### Concise coordinator integration checklist

1. Add `TITANIUM_ULTRA` to the app's background model and skin selection/persistence mapping; identify those locations during integration (outside this worker's permitted reads). Use the exact display name **Titanium Ultra** and no drawable. Add the Section 1 style resolver branch.
2. Create TitaniumUltraCanvas.kt from Section 2. Add `TITANIUM_ULTRA` to `SkinShaderPreset`, map the new background in `resolveShaderPreset`, and map the preset to this constant in `shaderSourceFor`. Keep the existing per-preset cache, failure fallback, API guard, finite host inputs, and active progress/drag thresholds.
3. Add this branch inside the existing background-only shader Box, alongside Liquid Mercury:

   ```kotlin
   ReaderBackground.TITANIUM_ULTRA -> {
       val dragVal = if (lastTurnWasBezel) 0f else liveDrag.value
       TitaniumUltraBackground(
           bezelAngleDeg = bgDialAngle.value + dragVal * 18f,
           dragNormalized = dragVal,
           flashAlpha = 0f,
           accentColor = shaderAccent,
           modifier = Modifier.fillMaxSize()
       )
   }
   ```

4. Preserve `renderEffect = if (lastTurnWasBezel) null else shaderPool.buildRenderEffect(...)`. Clear stale turn progress/flash on entering rotary mode; suppress rotary flash/bounce and avoid additional haptic calls. A fresh touch interaction must clear the rotary flag so drag and tap effects work again. Keep caller-owned rotation continuous, with drag applied only once. At idle, let the existing pool return null; do not retain the last active effect or run an infinite transition.
5. Keep labels and HUD outside the filtered layer. Use exact local touch coordinates, including for edge touches, and preserve the original touch origin through the turn animation. New palette and motion settings must not change page direction, Bluetooth delivery, accessibility, or touch target sizes.
6. Coordinator validation: compile Kotlin, instantiate RuntimeShader and set all six numeric uniforms plus the child shader on API 36; verify that no failed-preset fallback occurs. Cover next/previous, all cardinal touch origins, canceled drag, rotary→touch transition, and idle/unbound effect with meaningful regression assertions in the project's required CI. Confirm the uniform contract and single child sample with source assertions where useful, but do not substitute those for RuntimeShader compilation.
7. Watch 7 visual/runtime acceptance: black center at rest/rotary, 60 outer marks, one orange primary index, readable 1 px marks at 480 px, stationary top pointer, smooth outer phase through ±360°, and continuous −0.35× Vernier phase across multiple revolutions. Confirm touch-origin wave visible on black while labels stay undistorted, orange CW / ice CCW sweep, no branch-cut seam, no duplicate haptic, and no flash on rotary. Capture frame timing during rapid alternation and check allocation traces for per-frame Path creation; GPU performance and antialiasing remain device-verification items.

Delivery scope: only this Markdown file is authored. No app Kotlin/Gradle edits, builds, Gradle invocation, ADB, runtime shader compilation, or physical-watch verification were performed. Compile-ready source is provided for coordinator integration; successful compilation and Watch 7 rendering are not claimed.
