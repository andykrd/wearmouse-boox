# Night Ember v2 — carved obsidian over a counter-rotating magma channel

Target: Boox Turner on Wear OS 6, Galaxy Watch 7 (480×480 round OLED, 340 dpi, Mali-G68).
All dimensions below are in design units on a 480-unit dial (1 unit = 1 px on the Watch 7), measured from the centre.

## Status and what was checked

| Check | Result |
|---|---|
| `NightEmberCanvas.kt` (Section 2) compiles | Yes. `:app:compileDebugKotlin` passed in a scratch copy of `HEAD` with only this file replaced, so the existing call site still compiles. |
| `NIGHT_EMBER_AGSL` (Section 3) compiles | Yes, under the SkSL compiler of Skia m144 (skia-python 144.1). All six uniforms and the `contents` child survive compilation. Not yet compiled by the watch's own driver. |
| Idle contract | Output is bit-identical to the input at `uProgress = 0, uDrag = 0` and at `uProgress = 0.001, uDrag = 0.001`. |
| Safety disk | Every pixel with `r <= 146` is exactly `#000000` in the Canvas render (four dial angles, with and without drag/flash lift) and in six shader frames. |
| Forbidden calls | Zero `pow()`, zero `atan()` in the shader. |
| On-device look and frame rate | **Not tested.** The look was tuned on a Skia render of the same draw list (a line-by-line Python transliteration), not on a watch. |

Two things to know before integrating:

1. **The v1 composable is not named `NightEmberCanvas`.** The file on `HEAD` exposes `internal fun NightEmberBackground(emberPhaseDeg, dragNormalized, flashAlpha, accentColor, modifier)`. Section 2 keeps that signature unchanged, so nothing else needs editing, and adds `NightEmberCanvas(dialAngleDegrees, modifier)` from the brief as a thin wrapper.
2. **The black disk is drawn at r = 147, not 146.** At 146 the antialiased edge let the channel glow reach 4/255 on a few boundary pixels. One extra unit makes the whole `r <= 146` disk pure black.

---

## Section 1 — Visual, lighting and motion design

### 1.1 Concept

v1 painted dim lines on a rotating ring. v2 is built the way the real thing is: a glowing layer underneath, and dark stone on top with cracks cut through it.

- The **bezel** is a ring of carved obsidian that turns 1:1 with the rotary bezel. Twelve jagged fissures split it into twelve plates, and each fissure ends in a straight carved hour mark.
- The fissures are **windows**, not strokes. What you see inside them is a heat map that belongs to the magma channel below and turns the other way at −0.35×. So when the bezel moves, hot and cool zones slide along every crack. Each fissure brightens to white-gold and settles back to deep orange as it passes over a hot lobe.
- The **magma channel** is a sunken trough between the black centre and the bezel. A molten river meanders around it, swelling into pools and pinching to a thread, with short cracks running off it.
- **Light stays fixed to the case.** A key light sits at 10:30. Plate facets brighten as they turn to face it, and two specular arcs on the stone edges do not move at all. This is what makes the stone read as a solid object rather than a texture.

### 1.2 Layer stack

| Radius | Layer | Frame |
|---|---|---|
| 0 – 146 | Safety disk, pure `#000000` (drawn at 147) | case |
| 147.4 – 152 | Floor fades in from black: the only "rim shadow" at the boundary | channel |
| 147 – 179.6 | Channel floor, `#080201` → `#190603` → `#020100` | channel |
| 157.5 – 170.5 | Molten river centreline (half-width 0.5 – 3.95) | channel |
| 179 – 184 | Bezel inner lip, lit from below by the river | bezel + channel light |
| 185.2 – 215.6 | Plate tops: one low four-sided pyramid per plate | bezel |
| 179 – 229.8 | Twelve fissures; the last 15 units are the straight hour mark | bezel |
| 217.8 – 219.5 | Carved groove with a lit ridge either side | bezel |
| 223 – 228.7 | 48 minute-tick windows, 1.5 wide | bezel |
| 229.7 – 236 | Outer chamfer and rim | bezel |
| 231.2 – 240.5 | Keystone index at twelve with a pilot ember | case |

### 1.3 Vein anatomy

A fissure is built from five nested zones. Zones 1–4 are drawn first as a **glow field**, then multiplied by the heat map, then the stone is added on top.

| Zone | Geometry | Glow-field colour | Role |
|---|---|---|---|
| 1. Deep ember underglow | Six round strokes on the fissure centreline, widths 36 / 28 / 21 / 16 / 12 / 9, alpha 0.020 – 0.075, additive | `#FF7026` → `#99330D` towards the rim | Soft warm light cast across the plate. Stacked additive strokes stand in for blur. |
| 2. Lit chamfer | Strokes 9.2 and 4.4 on the fissure walls, 1.8 on the outline, additive | same | A crisp step where the plate top ends, brightest at the lip. This is the "light on the stone bevels". |
| 3. Molten body | The fissure polygon itself, opaque | `#FFAD4D` throat → `#FF9438` → `#EB6B21` at the hour mark | Rich orange. Wide at the throat (4.6 – 6.8), tapering to 1.8. |
| 4. Incandescent core | 1.5 round stroke on the centreline, opaque | white → `#FFEDC7` → `#F5AD57` | White in the field, so on screen it takes the heat map's own colour. |
| 5. Hot spots | At every branch node: 6.5 halo, 2.7 bloom `#FFDB99`, 1.05 white core | — | Gold-white points where a crack forks. |

Heat map (channel frame, multiplies zones 1–5):

| Lobe | Heat colour | Core on screen | Body on screen (throat) |
|---|---|---|---|
| Hot | `#FFF2C7` | `#FFF2C7` white-gold | `#FFA53C` |
| Mid | `#FFC270` | `#FFC270` gold | `#FF8422` |
| Cool | `#EB8A36` | `#EB8A36` amber | `#EB5E10` |

Even the coolest fissure is a saturated orange. Nothing drops back to the faint lines of v1.

Branches are thin wedges cut into the neighbouring plate (one or two per fissure), with their own three-pass underglow. Minute ticks are 1.5-wide windows filled `#D6611F` with a small `#FF661F` halo; the heat map makes the ring of ticks shimmer like coals as it turns.

The river uses the same idea with fills instead of strokes: five additive glow bands, a molten body (`#FA8A1E` / `#E2600F` / `#A83808` by lobe) and a hot centre (`#FFDFA0` / `#FFA53C` / `#D06A16`). It is deliberately a step redder and dimmer than the fissures, so it reads as deeper.

### 1.4 Palette

| Role | Hex |
|---|---|
| OLED black, safety disk | `#000000` |
| Obsidian face | `#0A0807` – `#0C0A09` |
| Obsidian ridges (inner, groove, outer chamfer) | `#1B1512`, `#1A1511`, `#241E19` |
| Carved groove | `#020101` |
| Facet glint (additive, alpha 0.03 – 0.165) | `#C2B5A8` |
| Channel floor | `#080201`, `#140502`, `#190603` |
| Deep ember underglow | `#99330D` – `#FF7026` at low alpha |
| Molten orange | `#EB5E10`, `#FF8422`, `#FFA53C` |
| Amber gold | `#FFB648`, `#FFC270` |
| White-gold hot spots | `#FFDB99`, `#FFF2C7`, `#FFFFFF` (1 px node cores only) |
| Keystone | body `#070505`, edge `#3B2A1E`, pilot `#7A1C04` / `#FF7A14` / `#FFE2A0` |

### 1.5 Bezel kinematics

| Plane | Content | Rate |
|---|---|---|
| Bezel | Stone, plates, fissures, ticks, facets | +1.0 × `dialAngleDegrees` |
| Channel | River, tributaries, lip light, **heat map** | −0.35 × |
| Case | Key light, speculars, keystone, safety disk | fixed |

- The heat map slips against the fissures at 1.35×. Its four hot lobes sit at uneven bearings (40°, 119°, 216°, 310° of the sweep), so no two fissures peak together and the pattern never looks like a regular chase.
- A 30° step moves the next hour fissure under the keystone, where its straight hour mark lines up with the pilot ember. The heat pattern has moved 40.5° relative to the stone by then, so every detent looks different.
- All angles are reduced modulo 360 in `Double` before narrowing to `Float`, so a long unwrapped dial angle does not lose precision.
- Facet light per class: `alpha = 0.030 + 0.050·k + 0.085·k³ + 0.022·f²`, where `k` is the positive part of the cosine between the facet bearing and 10:30, and `f` the negative part.

Drag and flash add a short additive lift on the fissures (`0.16·|drag| + 0.12·flash`, capped at 0.24), tinted by `accentColor` clamped to warm amber.

### 1.6 Recommended `ReaderSkinStyle`

I could not read the style definition (outside the permitted files), so the field names are the ones in the brief.

| Field | Value | Note |
|---|---|---|
| `primaryColor` | `#FFB648` | Molten gold. About 11:1 on black. |
| `secondaryColor` | `#D9742B` | Ember copper. About 6.5:1 on black. |
| `nextFlashColor` | `#FFB648` | Equals the shader's NEXT colour exactly. |
| `prevFlashColor` | `#C2410C` | Equals the shader's PREV colour exactly. |
| `dialStepDegrees` | `30f` | One fissure per step. Any multiple of 30 keeps the keystone docking. |
| Shader duration | 640 ms | |
| Shader easing | `LinearEasing` | The shader shapes its own envelope. |

### 1.7 Cost

- 58 draw calls per frame (60 while dragging), no `clipPath`, no layers. v1 used 76 (88 while dragging) plus a path clip.
- No per-frame allocation in the draw lambda: every `Path`, `Stroke`, `Brush` and array lives in one remembered `EmberGeometry`.
- 0 KB of bitmap assets.
- Mean level across the lit ring is about 12% (30/255), so about 7% over the whole display.

---

## Section 2 — Complete NightEmberCanvas.kt

``kotlin
package com.andykrd.booxturner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Vertices per fissure: seven wandering ones plus two on the straight hour tick.
private const val EMBER_VERTICES = 9

// Plate tops stop this far short of a fissure edge; the gap is the ember-lit chamfer.
private const val EMBER_INSET = 4.6

private const val EMBER_DEG = 0.017453292f

private val EmberMoltenAmber = Color(0xFFFF8A1F)
private val EmberStoneGlint = Color(0xFFC2B5A8)
private val EmberTickGlow = Color(1f, 0.40f, 0.12f)
private val EmberTickFill = Color(0.84f, 0.38f, 0.12f)
private val EmberNodeBloom = Color(1f, 0.86f, 0.60f)
private val EmberLiftCore = Color(0xFFFFF2D0)

// 0 deg is twelve o'clock, clockwise positive. `lateral` shifts along the clockwise tangent.
private fun emberPoint(degrees: Double, radius: Double, lateral: Double = 0.0): Offset {
    val a = (degrees - 90.0) * PI / 180.0
    val c = cos(a)
    val s = sin(a)
    return Offset(
        (c * radius - s * lateral).toFloat(),
        (s * radius + c * lateral).toFloat()
    )
}

// Deterministic 0..1 hash: the same stone is carved on every launch.
private fun emberHash(n: Int): Double {
    val x = sin(n * 12.9898 + 4.1414) * 43758.5453
    return x - floor(x)
}

private fun emberLerp(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun emberAnnulus(inner: Float, outer: Float): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    addOval(Rect(-outer, -outer, outer, outer))
    addOval(Rect(-inner, -inner, inner, inner))
}

private fun Path.emberPolygon(points: List<Offset>, close: Boolean = true) {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    if (close) close()
}

private fun Path.emberDot(center: Offset, radius: Float) {
    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
}

// Molten river centreline and half-width; `theta` is in radians.
private fun emberRiverRadius(theta: Double): Double =
    164.0 + 3.8 * sin(7.0 * theta + 0.4) + 1.9 * sin(13.0 * theta + 1.9) +
        0.8 * sin(23.0 * theta + 4.0)

private fun emberRiverHalfWidth(theta: Double): Double =
    max(0.5, 1.25 + 1.9 * sin(5.0 * theta + 1.1) + 0.8 * sin(11.0 * theta + 0.3))

// Closed band around the river: `scale` thins the molten body, `grow` adds glow reach.
private fun emberRiverBand(scale: Double, grow: Double): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (edge in 0..1) {
        val side = if (edge == 0) 1.0 else -1.0
        for (q in 0 until 480) {
            val theta = q * 2.0 * PI / 480.0
            val w = emberRiverHalfWidth(theta)
            val r = emberRiverRadius(theta) + side * (w * scale + grow * min(1.0, 0.35 + w / 2.6))
            val x = (cos(theta) * r).toFloat()
            val y = (sin(theta) * r).toFloat()
            if (q == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

// Heat lobes shared by every channel-frame brush, so river pools, lip light and the
// fissure heat map all agree. First and last stops match: no seam.
private fun emberLobes(hot: Color, mid: Color, cool: Color): Brush = Brush.sweepGradient(
    0.00f to cool,
    0.06f to mid,
    0.11f to hot,
    0.17f to mid,
    0.25f to cool,
    0.33f to hot,
    0.40f to mid,
    0.47f to cool,
    0.53f to mid,
    0.60f to hot,
    0.66f to mid,
    0.72f to cool,
    0.80f to mid,
    0.86f to hot,
    0.93f to mid,
    1.00f to cool,
    center = Offset.Zero
)

private class EmberGeometry {
    // Bezel frame (+1.0x).
    val stone = Path().apply { fillType = PathFillType.EvenOdd }
    val slots = Path()
    val chamfer = Path()
    val fissureLines = Path()
    val branchLines = Path()
    val nodeHalo = Path()
    val nodeMid = Path()
    val nodeCore = Path()
    val tickSlots = Path()
    val tickLines = Path()
    val facets = Array(12) { Path() }
    val facetRidges = Path()

    // Channel frame (-0.35x).
    val heatBand = emberAnnulus(177f, 238f)
    val floorBand = emberAnnulus(145f, 179.6f)
    val riverGlows = arrayOf(
        emberRiverBand(1.0, 12.0),
        emberRiverBand(1.0, 8.6),
        emberRiverBand(1.0, 5.8),
        emberRiverBand(1.0, 3.5),
        emberRiverBand(1.0, 1.6)
    )
    val riverGlowAlphas = floatArrayOf(0.030f, 0.042f, 0.060f, 0.085f, 0.130f)
    val riverBody = emberRiverBand(1.0, 0.0)
    val riverHot = emberRiverBand(0.40, 0.0)
    val tributaries = Path()

    // Case frame.
    val keystone = Path().apply {
        moveTo(-6.4f, -240.5f)
        lineTo(6.4f, -240.5f)
        lineTo(3f, -231.2f)
        lineTo(-3f, -231.2f)
        close()
    }
    val pilot = Path().apply {
        moveTo(0f, -238.6f)
        lineTo(0f, -233.4f)
    }

    val spillStrokes = arrayOf(
        Stroke(width = 36f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 28f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 21f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    val spillAlphas = floatArrayOf(0.020f, 0.028f, 0.038f, 0.048f, 0.060f, 0.075f)
    val branchStrokes = arrayOf(
        Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 8.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    val branchAlphas = floatArrayOf(0.030f, 0.060f, 0.110f)
    val tickHalo = Stroke(width = 8f, cap = StrokeCap.Round)
    val tickGlow = Stroke(width = 4f, cap = StrokeCap.Round)
    val chamferWide = Stroke(width = (2.0 * EMBER_INSET).toFloat(), join = StrokeJoin.Round)
    val chamferMid = Stroke(width = 4.4f, join = StrokeJoin.Round)
    val lipEdge = Stroke(width = 1.8f, join = StrokeJoin.Round)
    val coreStroke = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val liftStroke = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ridgeStroke = Stroke(width = 0.6f)
    val specOuter = Stroke(width = 2f)
    val specInner = Stroke(width = 0.9f)
    val tributaryGlow = Stroke(width = 4.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val tributaryBody = Stroke(width = 1.5f, join = StrokeJoin.Round)
    val lipWide = Stroke(width = 5.2f)
    val lipMid = Stroke(width = 2.6f)
    val lipHot = Stroke(width = 1.2f)
    val maskStroke = Stroke(width = 13.2f)
    val keystoneEdge = Stroke(width = 0.65f)
    val pilotHalo = Stroke(width = 4.2f, cap = StrokeCap.Round)
    val pilotBody = Stroke(width = 1.9f, cap = StrokeCap.Round)
    val pilotCore = Stroke(width = 0.75f, cap = StrokeCap.Round)

    // Radial brushes are rotation-invariant, so they are valid in every frame.
    // Light cast on the stone: deep ember, cooling towards the rim.
    val spill = Brush.radialGradient(
        0.000f to Color(1f, 0.44f, 0.15f),
        0.758f to Color(1f, 0.44f, 0.15f),
        0.900f to Color(0.84f, 0.33f, 0.10f),
        1.000f to Color(0.60f, 0.20f, 0.05f),
        center = Offset.Zero,
        radius = 236f
    )
    // Fissure interior before the heat map multiplies it.
    val slotFill = Brush.radialGradient(
        0.000f to Color(1f, 0.68f, 0.30f),
        0.758f to Color(1f, 0.68f, 0.30f),
        0.870f to Color(1f, 0.58f, 0.22f),
        0.975f to Color(0.92f, 0.42f, 0.13f),
        1.000f to Color(0.92f, 0.42f, 0.13f),
        center = Offset.Zero,
        radius = 236f
    )
    // White at the throat, so the incandescent core takes the heat map's own colour.
    val core = Brush.radialGradient(
        0.000f to Color.White,
        0.758f to Color.White,
        0.860f to Color(1f, 0.93f, 0.78f),
        0.975f to Color(0.96f, 0.68f, 0.34f),
        1.000f to Color(0.96f, 0.68f, 0.34f),
        center = Offset.Zero,
        radius = 236f
    )
    // Carved obsidian profile: inner ridge, domed face, groove, tick track, outer chamfer.
    val stoneBrush = Brush.radialGradient(
        0.0000f to Color(0xFF0A0706),
        0.7585f to Color(0xFF0A0706),
        0.7780f to Color(0xFF0D0A09),
        0.7840f to Color(0xFF1B1512),
        0.7880f to Color(0xFF0A0807),
        0.8686f to Color(0xFF0C0A09),
        0.9120f to Color(0xFF090706),
        0.9160f to Color(0xFF15110E),
        0.9230f to Color(0xFF020101),
        0.9300f to Color(0xFF030202),
        0.9345f to Color(0xFF1A1511),
        0.9400f to Color(0xFF0B0908),
        0.9703f to Color(0xFF0C0A09),
        0.9735f to Color(0xFF241E19),
        0.9873f to Color(0xFF110E0C),
        1.0000f to Color(0xFF040303),
        center = Offset.Zero,
        radius = 236f
    )
    // Black out to r = 147.4, then a whisper of ember on the channel floor.
    val floor = Brush.radialGradient(
        0.0000f to Color.Black,
        0.8189f to Color.Black,
        0.8450f to Color(0xFF080201),
        0.8950f to Color(0xFF140502),
        0.9170f to Color(0xFF190603),
        0.9500f to Color(0xFF100402),
        0.9780f to Color(0xFF060201),
        1.0000f to Color(0xFF020100),
        center = Offset.Zero,
        radius = 180f
    )
    // The heat map: multiplies the glow field, so its lobes drift along every fissure.
    val heat = emberLobes(
        hot = Color(1f, 0.95f, 0.78f),
        mid = Color(1f, 0.76f, 0.44f),
        cool = Color(0.92f, 0.54f, 0.21f)
    )
    val riverGlow = emberLobes(
        hot = Color(1f, 0.50f, 0.15f),
        mid = Color(0.92f, 0.34f, 0.08f),
        cool = Color(0.66f, 0.19f, 0.04f)
    )
    val riverMolten = emberLobes(Color(0xFFFA8A1E), Color(0xFFE2600F), Color(0xFFA83808))
    val riverWhiteHot = emberLobes(Color(0xFFFFDFA0), Color(0xFFFFA53C), Color(0xFFD06A16))
    val tributaryMolten = emberLobes(Color(0xFFF07A18), Color(0xFFC8500C), Color(0xFF8E2C06))
    val lipLight = emberLobes(
        hot = Color(1f, 0.36f, 0.09f),
        mid = Color(0.80f, 0.25f, 0.05f),
        cool = Color(0.50f, 0.14f, 0.03f)
    )
    // Sweep starts at three o'clock and runs clockwise: fill at 4:30, key at 10:30.
    val specular = Brush.sweepGradient(
        0.000f to Color(0.85f, 0.81f, 0.77f, 0f),
        0.065f to Color(0.85f, 0.81f, 0.77f, 0f),
        0.125f to Color(0.85f, 0.81f, 0.77f, 0.16f),
        0.185f to Color(0.85f, 0.81f, 0.77f, 0f),
        0.545f to Color(0.85f, 0.81f, 0.77f, 0f),
        0.625f to Color(0.95f, 0.92f, 0.88f, 0.55f),
        0.705f to Color(0.85f, 0.81f, 0.77f, 0f),
        1.000f to Color(0.85f, 0.81f, 0.77f, 0f),
        center = Offset.Zero
    )

    init {
        buildBezel()
        buildChannel()
    }

    private fun buildBezel() {
        val deg = Array(12) { DoubleArray(EMBER_VERTICES) }
        val rad = Array(12) { DoubleArray(EMBER_VERTICES) }
        val half = Array(12) { DoubleArray(EMBER_VERTICES) }
        for (i in 0 until 12) {
            val base = 30.0 * i
            val mouth = (emberHash(i * 7 + 1) - 0.5) * 7.0
            val sway = 1.2 + 2.0 * emberHash(i * 7 + 2)
            val freq = 0.9 + 1.1 * emberHash(i * 7 + 3)
            val phase = 6.2831853 * emberHash(i * 7 + 4)
            val throat = 2.3 + 1.1 * emberHash(i * 7 + 5)
            for (k in 0..6) {
                val t = k / 6.0
                val pinned = k == 0 || k == 6
                val kink = if (k == 6) 0.0 else {
                    (emberHash(i * 17 + k) - 0.5) * 2.6 * (0.5 + 0.5 * (1.0 - t))
                }
                // The wander dies out at t = 1, so every fissure docks on its hour.
                deg[i][k] = base + (1.0 - t * t) * (mouth + sway * sin(t * PI * freq + phase)) + kink
                rad[i][k] = 179.0 + 35.0 * t +
                    (if (pinned) 0.0 else (emberHash(i * 31 + k) - 0.5) * 3.0)
                half[i][k] = throat * (1.0 - t) + 1.2 * t +
                    (if (pinned) 0.0 else (emberHash(i * 13 + k) - 0.5) * 0.8)
            }
            deg[i][7] = base
            rad[i][7] = 219.0
            half[i][7] = 1.05
            deg[i][8] = base
            rad[i][8] = 226.5
            half[i][8] = 0.9
        }

        stone.addOval(Rect(-236f, -236f, 236f, 236f))
        val innerLoop = ArrayList<Offset>()
        for (i in 0 until 12) {
            val tip = emberPoint(30.0 * i, 229.8)
            val left = List(EMBER_VERTICES) { k -> emberPoint(deg[i][k], rad[i][k], -half[i][k]) }
            val right = List(EMBER_VERTICES) { k -> emberPoint(deg[i][k], rad[i][k], half[i][k]) }

            // Branches are thin wedges cut into the neighbouring plate: (ma, tip, mb, eb).
            val notchLeft = arrayOfNulls<List<Offset>>(EMBER_VERTICES)
            val notchRight = arrayOfNulls<List<Offset>>(EMBER_VERTICES)
            val branches = if (emberHash(i * 5 + 9) > 0.35) 2 else 1
            for (j in 0 until branches) {
                val kb = (if (j == 0) 1 else 3) + (emberHash(i * 11 + j) * 2.0).toInt()
                val s = if ((i + j) % 2 == 0) 1.0 else -1.0
                val reach = 7.0 + 8.0 * emberHash(i * 23 + j)
                val lateral = 6.5 + 6.0 * emberHash(i * 29 + j)
                val jag = (emberHash(i * 37 + j) - 0.5) * 4.0
                val edge = if (s < 0.0) left else right
                val ea = edge[kb]
                val next = edge[kb + 1]
                val segment = hypot((next.x - ea.x).toDouble(), (next.y - ea.y).toDouble())
                val eb = emberLerp(ea, next, min(0.8, 2.6 / segment).toFloat())
                val hk = half[i][kb]
                val midRadius = rad[i][kb] + 0.45 * reach + jag
                val ma = emberPoint(deg[i][kb], midRadius + 0.3, s * (hk + 0.5 * lateral))
                val mb = emberPoint(deg[i][kb], midRadius + 1.9, s * (hk + 0.5 * lateral))
                val branchTip = emberPoint(deg[i][kb], rad[i][kb] + reach, s * (hk + lateral))
                val notch = listOf(ma, branchTip, mb, eb)
                if (s < 0.0) notchLeft[kb] = notch else notchRight[kb] = notch
                val root = emberLerp(ea, eb, 0.5f)
                val waist = emberLerp(ma, mb, 0.5f)
                branchLines.moveTo(root.x, root.y)
                branchLines.lineTo(waist.x, waist.y)
                branchLines.lineTo(branchTip.x, branchTip.y)
                val node = emberPoint(deg[i][kb], rad[i][kb] + 1.3)
                nodeHalo.emberDot(node, 6.5f)
                nodeMid.emberDot(node, 2.7f)
                nodeCore.emberDot(node, 1.05f)
            }

            // One fissure outline: out along the left edge, round the tip, back in.
            val loop = ArrayList<Offset>()
            for (k in 0 until EMBER_VERTICES) {
                loop.add(left[k])
                notchLeft[k]?.let { loop.addAll(it) }
            }
            loop.add(tip)
            for (k in EMBER_VERTICES - 1 downTo 0) {
                notchRight[k]?.let {
                    loop.add(it[3])
                    loop.add(it[2])
                    loop.add(it[1])
                    loop.add(it[0])
                }
                loop.add(right[k])
            }
            innerLoop.addAll(loop)

            // Slot and chamfer start below the bezel's inner edge; the channel floor
            // is painted later and trims them flush.
            val sillLeft = emberPoint(deg[i][0], 175.5, -half[i][0])
            val sillRight = emberPoint(deg[i][0], 175.5, half[i][0])
            val slot = ArrayList<Offset>(loop.size + 2)
            slot.add(sillLeft)
            slot.addAll(loop)
            slot.add(sillRight)
            slots.emberPolygon(slot)
            val walls = ArrayList<Offset>(2 * EMBER_VERTICES + 3)
            walls.add(sillLeft)
            walls.addAll(left)
            walls.add(tip)
            for (k in EMBER_VERTICES - 1 downTo 0) walls.add(right[k])
            walls.add(sillRight)
            chamfer.emberPolygon(walls, close = false)

            val sill = emberPoint(deg[i][0], 175.5)
            fissureLines.moveTo(sill.x, sill.y)
            for (k in 0 until EMBER_VERTICES) {
                val c = emberPoint(deg[i][k], rad[i][k])
                fissureLines.lineTo(c.x, c.y)
            }
            fissureLines.lineTo(tip.x, tip.y)

            // Inner bezel edge (r = 179) on to the next fissure mouth.
            val n = (i + 1) % 12
            val a0 = deg[i][0] + atan(half[i][0] / 179.0) * 180.0 / PI
            val a1 = deg[n][0] - atan(half[n][0] / 179.0) * 180.0 / PI +
                (if (i == 11) 360.0 else 0.0)
            val steps = ((a1 - a0) / 1.5).toInt() + 1
            for (q in 1 until steps) {
                innerLoop.add(emberPoint(a0 + (a1 - a0) * q / steps, 179.0))
            }
        }
        // Even-odd: disc minus the slotted inner loop, minus the minute-tick windows.
        stone.emberPolygon(innerLoop)

        for (m in 0 until 60) {
            if (m % 5 == 0) continue
            val d = 6.0 * m
            val window = listOf(
                emberPoint(d, 223.0, -0.75),
                emberPoint(d, 228.7, -0.75),
                emberPoint(d, 228.7, 0.75),
                emberPoint(d, 223.0, 0.75)
            )
            tickSlots.emberPolygon(window)
            stone.emberPolygon(window)
            val a = emberPoint(d, 223.4)
            val b = emberPoint(d, 228.3)
            tickLines.moveTo(a.x, a.y)
            tickLines.lineTo(b.x, b.y)
        }

        // Plate tops: one low four-sided pyramid per plate. Facets are pooled by the
        // bearing they face (plate bearing + 0 / 90 / 180 / 270 deg), which always
        // lands on one of twelve 30-degree classes: one draw call per class.
        for (i in 0 until 12) {
            val n = (i + 1) % 12
            val wrap = if (i == 11) 360.0 else 0.0
            val leftWall = MutableList(7) { k ->
                emberPoint(deg[i][k], max(rad[i][k], 185.2), half[i][k] + EMBER_INSET)
            }
            val rightWall = MutableList(7) { k ->
                emberPoint(deg[n][k] + wrap, max(rad[n][k], 185.2), -(half[n][k] + EMBER_INSET))
            }
            leftWall[6] = emberPoint(deg[i][6], 215.6, half[i][6] + EMBER_INSET)
            rightWall[6] = emberPoint(deg[n][6] + wrap, 215.6, -(half[n][6] + EMBER_INSET))
            val apex = emberPoint(
                30.0 * i + 15.0 + (emberHash(i * 41) - 0.5) * 9.0,
                199.0 + (emberHash(i * 41 + 1) - 0.5) * 9.0
            )
            val in0 = deg[i][0] + (half[i][0] + EMBER_INSET) / 185.2 * 180.0 / PI
            val in1 = deg[n][0] + wrap - (half[n][0] + EMBER_INSET) / 185.2 * 180.0 / PI
            val out0 = deg[i][6] + (half[i][6] + EMBER_INSET) / 215.6 * 180.0 / PI
            val out1 = deg[n][6] + wrap - (half[n][6] + EMBER_INSET) / 215.6 * 180.0 / PI

            val towardsPrevious = ArrayList<Offset>()
            towardsPrevious.add(apex)
            towardsPrevious.addAll(leftWall)
            facets[(i + 9) % 12].emberPolygon(towardsPrevious)

            val outward = ArrayList<Offset>()
            outward.add(apex)
            outward.add(leftWall[6])
            for (q in 1..7) outward.add(emberPoint(out0 + (out1 - out0) * q / 8.0, 215.6))
            outward.add(rightWall[6])
            facets[i].emberPolygon(outward)

            val towardsNext = ArrayList<Offset>()
            towardsNext.add(apex)
            for (k in 6 downTo 0) towardsNext.add(rightWall[k])
            facets[(i + 3) % 12].emberPolygon(towardsNext)

            val inward = ArrayList<Offset>()
            inward.add(apex)
            inward.add(rightWall[0])
            for (q in 7 downTo 1) inward.add(emberPoint(in0 + (in1 - in0) * q / 8.0, 185.2))
            inward.add(leftWall[0])
            facets[(i + 6) % 12].emberPolygon(inward)

            facetRidges.moveTo(apex.x, apex.y)
            facetRidges.lineTo(leftWall[0].x, leftWall[0].y)
            facetRidges.moveTo(apex.x, apex.y)
            facetRidges.lineTo(leftWall[6].x, leftWall[6].y)
            facetRidges.moveTo(apex.x, apex.y)
            facetRidges.lineTo(rightWall[6].x, rightWall[6].y)
            facetRidges.moveTo(apex.x, apex.y)
            facetRidges.lineTo(rightWall[0].x, rightWall[0].y)
        }
    }

    private fun buildChannel() {
        // Thirteen cracks climb from the river to the bezel, seven fall towards the centre.
        for (j in 0 until 13) {
            val d = j * 360.0 / 13.0 + (emberHash(j * 3 + 100) - 0.5) * 14.0
            val r0 = emberRiverRadius((d - 90.0) * PI / 180.0)
            val drift = (emberHash(j + 300) - 0.5) * 5.0
            val start = emberPoint(d, r0)
            tributaries.moveTo(start.x, start.y)
            for (q in 1..3) {
                val t = q / 3.0
                val kink = if (q == 3) 0.0 else (emberHash(j * 7 + q + 200) - 0.5) * 3.4
                val p = emberPoint(d + kink + t * drift, r0 + (178.9 - r0) * t)
                tributaries.lineTo(p.x, p.y)
            }
        }
        for (j in 0 until 7) {
            val d = j * 360.0 / 7.0 + 17.0 + (emberHash(j * 5 + 400) - 0.5) * 20.0
            val r0 = emberRiverRadius((d - 90.0) * PI / 180.0)
            val r1 = 152.5 + 3.0 * emberHash(j + 500)
            val start = emberPoint(d, r0)
            val knee = emberPoint(d + (emberHash(j + 600) - 0.5) * 3.0, (r0 + r1) * 0.5)
            val end = emberPoint(d + (emberHash(j + 700) - 0.5) * 4.0, r1)
            tributaries.moveTo(start.x, start.y)
            tributaries.lineTo(knee.x, knee.y)
            tributaries.lineTo(end.x, end.y)
        }
    }
}

/**
 * Night Ember v2: a carved obsidian bezel (+1.0x) cut by molten fissures, over a magma
 * channel that counter-rotates at -0.35x. The fissures are true windows: their colour is
 * the product of a bezel-frame glow field and a channel-frame heat map, so heat visibly
 * drifts along every crack while the bezel turns.
 */
@Composable
internal fun NightEmberBackground(
    emberPhaseDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val g = remember { EmberGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (!unit.isFinite() || unit <= 0f) return@Canvas
        // Reduce the unwrapped angle in Double before narrowing to Float.
        val phase = if (emberPhaseDeg.isFinite()) emberPhaseDeg.toDouble() else 0.0
        val bezel = (phase % 360.0).toFloat()
        val channel = ((-0.35 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val lift = (0.16f * drag + 0.12f * flash).coerceIn(0f, 0.24f)
        // Bound caller accent to warm amber, even if an unrelated skin color leaks in.
        val safeAccent = if (accentColor == Color.Unspecified) EmberMoltenAmber else accentColor
        val warmAccent = Color(
            red = safeAccent.red.coerceIn(0.60f, 1f),
            green = safeAccent.green.coerceIn(0.20f, 0.62f),
            blue = safeAccent.blue.coerceIn(0f, 0.16f),
            alpha = 1f
        )
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            // Pass 1, bezel frame: the glow field on black. Additive stacks of round
            // strokes stand in for blur; nothing here is final colour yet.
            rotate(bezel, Offset.Zero) {
                for (i in g.spillStrokes.indices) {
                    drawPath(
                        g.fissureLines, g.spill, alpha = g.spillAlphas[i],
                        style = g.spillStrokes[i], blendMode = BlendMode.Plus
                    )
                }
                for (i in g.branchStrokes.indices) {
                    drawPath(
                        g.branchLines, g.spill, alpha = g.branchAlphas[i],
                        style = g.branchStrokes[i], blendMode = BlendMode.Plus
                    )
                }
                drawPath(
                    g.tickLines, EmberTickGlow, alpha = 0.05f,
                    style = g.tickHalo, blendMode = BlendMode.Plus
                )
                drawPath(
                    g.tickLines, EmberTickGlow, alpha = 0.12f,
                    style = g.tickGlow, blendMode = BlendMode.Plus
                )
                drawPath(g.nodeHalo, g.spill, alpha = 0.10f, blendMode = BlendMode.Plus)
                // Ember-lit chamfer: a crisp step at the plate-top edge, hottest at the lip.
                drawPath(
                    g.chamfer, g.spill, alpha = 0.17f,
                    style = g.chamferWide, blendMode = BlendMode.Plus
                )
                drawPath(
                    g.chamfer, g.spill, alpha = 0.20f,
                    style = g.chamferMid, blendMode = BlendMode.Plus
                )
                drawPath(
                    g.slots, g.spill, alpha = 0.26f,
                    style = g.lipEdge, blendMode = BlendMode.Plus
                )
                drawPath(g.slots, g.slotFill)
                drawPath(g.tickSlots, EmberTickFill)
                drawPath(g.fissureLines, g.core, style = g.coreStroke)
                drawPath(g.nodeMid, EmberNodeBloom, alpha = 0.55f)
                drawPath(g.nodeCore, Color.White)
            }
            // Pass 2, channel frame: the heat map multiplies the glow field.
            rotate(channel, Offset.Zero) {
                drawPath(g.heatBand, g.heat, blendMode = BlendMode.Modulate)
            }
            // Pass 3, bezel frame: the stone is added on top. Its slots and tick windows
            // are holes, so the lit fissures show through untouched.
            rotate(bezel, Offset.Zero) {
                drawPath(g.stone, g.stoneBrush, blendMode = BlendMode.Plus)
                // Case-fixed key light at 10:30: each facet class brightens as it turns
                // to face it, and falls back to a faint fill glint when facing away.
                for (i in 0 until 12) {
                    val facing = cos((30f * i + 15f + bezel - 315f) * EMBER_DEG)
                    val key = if (facing > 0f) facing else 0f
                    val fill = if (facing < 0f) -facing else 0f
                    drawPath(
                        g.facets[i], EmberStoneGlint,
                        alpha = 0.030f + 0.050f * key + 0.085f * key * key * key +
                            0.022f * fill * fill,
                        blendMode = BlendMode.Plus
                    )
                }
                drawPath(
                    g.facetRidges, EmberStoneGlint, alpha = 0.09f,
                    style = g.ridgeStroke, blendMode = BlendMode.Plus
                )
                if (lift > 0f) {
                    drawPath(
                        g.fissureLines, warmAccent, alpha = lift,
                        style = g.liftStroke, blendMode = BlendMode.Plus
                    )
                    drawPath(
                        g.fissureLines, EmberLiftCore, alpha = lift * 2f,
                        style = g.coreStroke, blendMode = BlendMode.Plus
                    )
                }
            }
            // Case frame: glassy speculars that stay put while the stone turns.
            drawCircle(
                g.specular, 232.6f, Offset.Zero,
                style = g.specOuter, blendMode = BlendMode.Plus
            )
            drawCircle(
                g.specular, 185f, Offset.Zero, alpha = 0.5f,
                style = g.specInner, blendMode = BlendMode.Plus
            )
            // Pass 4, channel frame: the magma channel. The opaque floor also trims
            // the bezel glow field flush with the bezel's inner edge.
            rotate(channel, Offset.Zero) {
                drawPath(g.floorBand, g.floor)
                for (i in g.riverGlows.indices) {
                    drawPath(
                        g.riverGlows[i], g.riverGlow, alpha = g.riverGlowAlphas[i],
                        blendMode = BlendMode.Plus
                    )
                }
                drawPath(
                    g.tributaries, g.riverGlow, alpha = 0.20f,
                    style = g.tributaryGlow, blendMode = BlendMode.Plus
                )
                drawPath(g.tributaries, g.tributaryMolten, style = g.tributaryBody)
                drawPath(g.riverBody, g.riverMolten)
                drawPath(g.riverHot, g.riverWhiteHot)
                // The river lights the bezel's inner lip from below.
                drawCircle(
                    g.lipLight, 181.6f, Offset.Zero, alpha = 0.13f,
                    style = g.lipWide, blendMode = BlendMode.Plus
                )
                drawCircle(
                    g.lipLight, 180.4f, Offset.Zero, alpha = 0.20f,
                    style = g.lipMid, blendMode = BlendMode.Plus
                )
                drawCircle(
                    g.lipLight, 179.7f, Offset.Zero, alpha = 0.30f,
                    style = g.lipHot, blendMode = BlendMode.Plus
                )
            }
            // Case frame: trim glow outside the bezel, then the keystone index at twelve.
            drawCircle(Color.Black, 242.6f, Offset.Zero, style = g.maskStroke)
            drawPath(g.keystone, Color(0xFF070505))
            drawPath(g.keystone, Color(0xFF3B2A1E), style = g.keystoneEdge)
            drawPath(g.pilot, Color(0xFF7A1C04), alpha = 0.55f, style = g.pilotHalo)
            drawPath(g.pilot, Color(0xFFFF7A14), style = g.pilotBody)
            drawPath(g.pilot, Color(0xFFFFE2A0), style = g.pilotCore)
            // LAST background primitive. One px beyond 146 keeps the whole r <= 146 disk,
            // antialiased edge included, at pure #000000.
            drawCircle(Color.Black, 147f, Offset.Zero)
        }
    }
}

/** Dial-only entry point: the bezel angle drives everything, with no drag or flash lift. */
@Composable
fun NightEmberCanvas(
    dialAngleDegrees: Float,
    modifier: Modifier = Modifier
) {
    NightEmberBackground(
        emberPhaseDeg = dialAngleDegrees,
        dragNormalized = 0f,
        flashAlpha = 0f,
        accentColor = EmberMoltenAmber,
        modifier = modifier
    )
}

``

---

## Section 3 — Complete NIGHT_EMBER_AGSL Shader

``glsl
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex product: adds two bearings without ever unwrapping an angle.
float2 emberMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    // Idle contract: untouched content, bit for bit.
    if (p <= 0.001 && abs(pull) <= 0.001) {
        half4 idle = contents.eval(fragCoord);
        return half4(idle.r, idle.g, idle.b, idle.a);
    }

    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.08, p)
              * (1.0 - smoothstep(0.68, 1.0, p));

    // Stone ring only. The safety disk (r <= 146 / 480 = 0.3042) has ring = 0.
    float ring = smoothstep(0.3065, 0.3185, radius)
               * (1.0 - smoothstep(0.4925, 0.4995, radius));
    float bezel = smoothstep(0.3705, 0.3755, radius)
                * (1.0 - smoothstep(0.4885, 0.4925, radius));
    float channel = ring * (1.0 - smoothstep(0.3705, 0.3755, radius));

    // Radiant heat front from the exact touch origin; crosses the far rim by p = 0.72.
    float2 fromTouch = fragCoord - uOrigin;
    float distPx = length(fromTouch);
    float2 normal = fromTouch / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.04) / 0.72;
    float wideX = wave / 0.052;
    float crestX = wave / 0.013;
    float packet = exp(-(wideX * wideX)) * env;
    float crest = exp(-(crestX * crestX)) * env;
    float haze = sin(wave * 84.0) * packet;

    // Heat shimmer: at most about 1.2 px at 480 px, and none in the safety disk.
    float2 sampleAt = clamp(fragCoord - normal * (ring * haze * dim * 0.0025),
                            float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);
    // Molten pixels are red without blue; obsidian is neutral and near black.
    float warm = src.r - src.b;
    float vein = smoothstep(0.30, 0.80, warm);
    float halo = smoothstep(0.03, 0.40, warm);

    // Ember surge: starts at the touch bearing (twelve o'clock for centre taps)
    // and glides around the bezel. Screen y points down, so positive is clockwise.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 4.40 * p;
    float2 heading = emberMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(bearing - head), gap.y = sin(bearing - head).
    float2 gap = float2(clamp(dot(radial, heading), -1.0, 1.0),
                        radial.y * heading.x - radial.x * heading.y);
    float head = exp((gap.x - 1.0) * 30.0);
    float lobe = exp((gap.x - 1.0) * 5.0);
    float2 behind = emberMul(gap, float2(cos(0.55), dir * sin(0.55)));
    float wake = exp((clamp(behind.x, -1.0, 1.0) - 1.0) * 9.0);
    float surge = (0.50 * head + 0.28 * lobe + 0.34 * wake) * env;

    // The magma channel answers the other way at 0.35x, like the Canvas layer.
    float counterTravel = -0.35 * travel;
    float2 counterHeading = emberMul(start, float2(cos(counterTravel),
                                                   sin(counterTravel)));
    float counter = exp((clamp(dot(radial, counterHeading), -1.0, 1.0) - 1.0)
                        * 7.0) * env;

    // Pull magnitude removes the sign discontinuity at zero.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * ring;

    float3 gold = float3(1.0, 0.714, 0.282);
    float3 copper = float3(0.761, 0.255, 0.047);
    float3 whiteGold = float3(1.0, 0.925, 0.745);
    float3 deepEmber = float3(0.48, 0.11, 0.016);
    // Keep every accent component active while limiting accidental cold input.
    float3 accent = clamp(uAccent, float3(0.45, 0.12, 0.0),
                                   float3(1.0, 0.75, 0.32));
    // Matching resolver accents give exactly molten gold / ember copper.
    float3 ember = mix(dir > 0.0 ? gold : copper, accent, 0.18);

    float lift = bezel * surge + channel * counter * 0.55;
    // Multiplication stokes what already glows; black stays black.
    float boost = ring * packet * 0.32
                + lift * (0.30 + 0.60 * halo)
                + dragLight * 0.26;
    // Addition is the incandescent bloom, gated by the sampled veins.
    float3 light = ember * vein * (lift * 0.42 + ring * packet * 0.20
                                 + dragLight * 0.22);
    light += whiteGold * vein * bezel * head * env * 0.30;
    light += ember * halo * (lift * 0.13 + dragLight * 0.05);
    light += deepEmber * (lift * 0.11 + ring * crest * 0.13 + dragLight * 0.04);
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}

``
