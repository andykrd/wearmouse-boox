# Chrono Brass — Swiss Dark Chronograph Skin Spec

Target: Boox Turner on Samsung Galaxy Watch 7 (480x480 round AMOLED, 340 dpi, Mali-G68,
Wear OS 6 / API 36, Jetpack Compose Wear). Bitmap assets: **0 KB** — everything is
procedural Canvas geometry plus one AGSL runtime shader.

Status: design + source only. Per task scope nothing here was compiled, built, or run on
a device; the coordinator integrates and verifies. API risk points are listed in the
integration checklist.

---

## Section 1 — Horological Visual & Motion Design Spec

### 1.1 Concept

A black-ceramic chronograph seen through sapphire: an obsidian tachymeter bezel inlaid
with antique gold, a skeletonized brass ratchet wheel turning the other way underneath,
and a pitch-black dial that belongs entirely to the reader controls. Everything is lit by
one imaginary key light at 10:30 and a weaker fill at 4:30. That light is anchored to the
case, so when the bezel turns, the engraving moves *through* the highlights instead of
carrying them around — the single cue that separates "metal" from "a drawing of metal".

Restraint rules: one hue family (black, bronze, brass, champagne) plus neutral dark steel;
no numerals, no logos, no jewels, no glow at rest; nothing brighter than the foreground
labels inside `r < 156`.

### 1.2 Coordinate system

- Design frame is 480 units across, origin at screen centre, `unit = size.minDimension / 480`.
  On Watch 7 one unit is exactly one pixel.
- Angles: `0°` = twelve o'clock, clockwise positive (screen y points down).
- Radii below are design units (= px on Watch 7).

### 1.3 Radial layout

| Radius | Plane | Element |
|---|---|---|
| 0 – 146 | top | **Opaque `#000000` safety disk, painted last.** Covers the required 144 px (`0.30 * minDim`) plus 2 px AA margin |
| 146 – 156.4 | — | Pure black moat between dial and movement |
| 156.4 – 199.5 | fixed | Dark-steel mainplate with Côtes de Genève stripes (11 px pitch, 28° tilt) |
| 157.2 – 163.5 | inner, `-0.42x` | Wheel hub ring, 5 tangential-slot steel screws at `r = 160.35` |
| 162.6 – 182 | inner, `-0.42x` | 5 tapered spokes (10.4 px at hub, 6 px at rim) with polished anglage hairlines |
| 181.2 – 194.6 | inner, `-0.42x` | Brass rim with 72 raked wolf teeth (5° pitch, concave flank, 0.7° land) |
| 197.6 | fixed | Polished brass rehaut hairline separating the two moving planes |
| 199 – 235.6 | outer, `1.0x` | Obsidian ceramic bezel bed |
| 200.4 | outer | Inner polished brass rail |
| 202.7 – 207.3 | outer | Guilloché braid: two antiphase 72-lobe rose-engine waves around `r = 205` |
| 209 | outer | Dark bronze separator hairline |
| 219.5 – 226 | outer | 48 hairline minute ticks (60 divisions minus the 12 index positions) |
| 210.5 – 226 | outer | 11 faceted gold batons every 30° (hexagonal, lit facet / shade facet / ridge) |
| 216.4 – 226.4 | outer | Bezel origin: faceted inverted triangle at bezel 0° (the tachymeter "60") |
| 228.4 | outer | Outer polished brass rail |
| 230.4 – 235 | outer | Coin-edge fluting, 180 low-contrast flutes |
| 156.4 – 236 | fixed | Case light map, `BlendMode.Modulate` (key 10:30, fill 4:30) |
| 224.8 – 239.7 | fixed | 12 o'clock obsidian bridge carrying the polished-gold double baton (`226 – 239`) |
| 237.4 | fixed | 3 / 6 / 9 domed gold micro-studs (`r = 1.75`) in obsidian seats |

Why these choices:

- **72 guilloché lobes** = 6 per baton, so every baton sits on a braid crest; the pattern
  never beats against the indices.
- **72 wolf teeth on 5 spokes** against a 12-fold bezel: the two planes never line up into
  a static moiré, so counter-rotation stays readable at any angle.
- **Stripes on the fixed mainplate**, wheel above them: the stripes sliding past the
  skeleton windows give parallax for free.
- **Bezel origin triangle**: with the bezel zeroed it sits directly under the fixed double
  baton, like a reset chronograph; afterwards it shows cumulative travel at a glance.
- **Clean outer band (228 – 235)** under the fixed double baton, so nothing busy passes
  beneath the reference marker.

### 1.4 Palette

| Role | Hex |
|---|---|
| OLED black (dial, moat, background) | `#000000` |
| Obsidian ceramic | `#080706` … `#1D1810` (bevel catch `#2A2114`) |
| Dark steel mainplate / stripe / stripe edge | `#0A0C0E` / `#151A1F` / `#262E35` |
| Screw steel / slot | `#66727C` / `#14171A` |
| Antique bronze (hub, spokes, guilloché) | `#4E3B1E` … `#7A6034`, `#6B5329`, `#4A3A1E` |
| Brass (rim, teeth) | `#8E6F3A` … `#D2B26A` |
| Antique gold shade facet / chamfer shoulder | `#94722F` / `#33260F` |
| Polished gold gradient | `#FFF0C2 → #E2C077 → #A07C38 → #EED292` |
| Tick gold / coin edge | `#C9A75C` / `#5A4724` |
| Ivory ridge and glints | `#FFF6DA`, `#FFF8E0` |

`ReaderSkinStyle` (values are normative; keep the field order and types of the existing
data class):

```kotlin
ReaderSkinStyle(
    primaryColor = Color(0xFFEBD49A),    // champagne gold, 14.4:1 on black
    secondaryColor = Color(0xFFB79A62),  // antique brass, 7.8:1 on black
    nextFlashColor = Color(0xFFFFD98A),  // warm champagne gold
    prevFlashColor = Color(0xFFC3C9CB),  // cool bronze-silver (maillechort)
    fontFamily = FontFamily.SansSerif,
    nextLabel = "NEXT",
    bouncePeakScale = 1.03f,
    dialStepDegrees = 6f
)
```

- `nextFlashColor` / `prevFlashColor` are the same constants the shader uses for `NEXT` /
  `PREV`, so when the resolver passes them as `uAccent` the sweep colour is exact.
- `dialStepDegrees = 6f`: one page = one of the 60 divisions, a dead-beat seconds tick.
  The wheel answers with `-2.52°`, about half a tooth.
- `bouncePeakScale = 1.03f`: a detent, not a bounce.
- Both text colours stay brighter than any ring element after the light map, so the
  foreground always wins the contrast hierarchy.

### 1.5 Motion

| Input | Canvas | Shader |
|---|---|---|
| Idle | static, no redraw | not bound (`buildRenderEffect` returns null) |
| Tap / swipe `NEXT` | bezel `+6°`, wheel `-2.52°`, lit facets tinted by `flashAlpha` (max 12.5 %) | ivory crest from touch point + clockwise champagne sweep |
| Tap / swipe `PREV` | bezel `-6°`, wheel `+2.52°` | same crest, cooler; anticlockwise bronze-silver sweep |
| Live drag | lit facets tinted by `abs(dragNormalized)` | rail sheen on the side being pulled towards |
| Rotary bezel | smooth 1:1 rotation, nothing else | none |

- `chronoAngleDeg` is the **unwrapped** accumulated angle. The Canvas reduces it in
  `Double` (`phase % 360.0` and `(-0.42 * phase) % 360.0`) before narrowing to `Float`,
  and falls back to `0.0` when it is not finite.
- Suggested step animation: critically damped spring (damping ratio ≈ 0.85,
  stiffness ≈ 380) or a 220 ms decelerate tween. No visible overshoot.
- **Rotary contract (Canvas-only):** while the physical/touch bezel drives the angle the
  call site passes `renderEffect = null`, `dragNormalized = 0f`, `flashAlpha = 0f`, and
  emits no haptic of its own — the system rotary detent is the only haptic. The page-turn
  haptic fires once, from the page-turn path.

---

## Section 2 — `ChronoBrassCanvas.kt`

New file: `app/src/main/java/com/andykrd/booxturner/ui/ChronoBrassCanvas.kt`. It follows
`TitaniumUltraCanvas.kt` conventions: file-private helpers, one instance-owned geometry
class built once in `remember`, a 480-unit centred frame, and the safety disk as the last
draw call.

Per frame there are no `Path`, `Brush`, or `Stroke` allocations: `rotate` and
`withTransform` are inline, and `Color` / `Offset` are value classes.

```kotlin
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// 0 deg is twelve o'clock, clockwise positive. `lateral` shifts along the clockwise
// tangent, so parts keep parallel sides in their own radial frame.
private fun chronoPoint(degrees: Double, radius: Float, lateral: Float = 0f): Offset {
    val a = (degrees - 90.0) * PI / 180.0
    val c = cos(a)
    val s = sin(a)
    return Offset(
        (c * radius - s * lateral).toFloat(),
        (s * radius + c * lateral).toFloat()
    )
}

private fun chronoAnnulus(inner: Float, outer: Float): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    addOval(Rect(-outer, -outer, outer, outer))
    addOval(Rect(-inner, -inner, inner, inner))
}

private fun Path.chronoLine(a: Offset, b: Offset) {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
}

private fun Path.chronoTriangle(a: Offset, b: Offset, c: Offset) {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    close()
}

private fun Path.chronoQuad(a: Offset, b: Offset, c: Offset, d: Offset) {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    close()
}

private fun Path.chronoDot(center: Offset, radius: Float) {
    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
}

// Elongated hexagon: a baton with pointed, bevelled ends.
private fun Path.chronoBaton(
    degrees: Double,
    inner: Float,
    outer: Float,
    halfWidth: Float,
    bevel: Float
) {
    val a = chronoPoint(degrees, inner)
    val b = chronoPoint(degrees, inner + bevel, halfWidth)
    val c = chronoPoint(degrees, outer - bevel, halfWidth)
    val d = chronoPoint(degrees, outer)
    val e = chronoPoint(degrees, outer - bevel, -halfWidth)
    val f = chronoPoint(degrees, inner + bevel, -halfWidth)
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    lineTo(e.x, e.y)
    lineTo(f.x, f.y)
    close()
}

// The half of a baton on one side of its ridge: side = -1f anticlockwise, +1f clockwise.
private fun Path.chronoFacet(
    degrees: Double,
    inner: Float,
    outer: Float,
    halfWidth: Float,
    bevel: Float,
    side: Float
) {
    chronoQuad(
        chronoPoint(degrees, inner),
        chronoPoint(degrees, inner + bevel, side * halfWidth),
        chronoPoint(degrees, outer - bevel, side * halfWidth),
        chronoPoint(degrees, outer)
    )
}

private class ChronoBrassGeometry {
    val bed = chronoAnnulus(156.4f, 199.5f)
    val stripes = Path()
    val stripeEdges = Path()
    val hub = chronoAnnulus(157.2f, 163.5f)
    val spokes = Path()
    val spokeBevels = Path()
    val wheelRim = Path().apply { fillType = PathFillType.EvenOdd }
    val wheelBevels = Path()
    val screws = Path()
    val screwSlots = Path()
    val bezel = chronoAnnulus(199f, 235.6f)
    val guillocheA = Path()
    val guillocheB = Path()
    val coinEdge = Path()
    val minuteTicks = Path()
    val indexBody = Path()
    val indexLit = Path()
    val indexShade = Path()
    val indexRidge = Path()
    val lightMap = chronoAnnulus(156.4f, 236f)
    val bridge = Path().apply { addRect(Rect(-6.6f, -239.7f, 6.6f, -224.8f)) }
    val doubleBaton = Path().apply {
        addRect(Rect(-4.6f, -239f, -1.3f, -226f))
        addRect(Rect(1.3f, -239f, 4.6f, -226f))
    }
    val batonGlints = Path().apply {
        moveTo(-4.25f, -238.4f)
        lineTo(-4.25f, -226.6f)
        moveTo(1.65f, -238.4f)
        lineTo(1.65f, -226.6f)
    }
    val studSeats = Path()
    val studs = Path()
    val studGlints = Path()
    val hairline = Stroke(width = 0.65f)
    val fine = Stroke(width = 1f)
    val rehaut = Stroke(width = 1.1f)
    val railInner = Stroke(width = 1.2f)
    val railOuter = Stroke(width = 1.4f)
    val stripeBand = Stroke(width = 5.5f)
    val ceramic = Brush.radialGradient(
        0.000f to Color(0xFF080706),
        0.845f to Color(0xFF080706),
        0.850f to Color(0xFF2A2114),
        0.860f to Color(0xFF0C0B0A),
        0.900f to Color(0xFF0A0909),
        0.960f to Color(0xFF0F0D0B),
        0.972f to Color(0xFF17130D),
        0.990f to Color(0xFF1D1810),
        1.000f to Color(0xFF0A0806),
        center = Offset.Zero,
        radius = 235.6f
    )
    val wheelBrass = Brush.radialGradient(
        0.000f to Color(0xFF4E3B1E),
        0.806f to Color(0xFF4E3B1E),
        0.815f to Color(0xFF9A7B42),
        0.838f to Color(0xFF6E5630),
        0.842f to Color(0xFF7A6034),
        0.930f to Color(0xFF63492A),
        0.934f to Color(0xFFB6945A),
        0.950f to Color(0xFF8E6F3A),
        0.968f to Color(0xFFA48447),
        1.000f to Color(0xFFD2B26A),
        center = Offset.Zero,
        radius = 194.6f
    )
    val brassPolish = Brush.linearGradient(
        0.00f to Color(0xFFFFF0C2),
        0.38f to Color(0xFFE2C077),
        0.70f to Color(0xFFA07C38),
        1.00f to Color(0xFFEED292),
        start = Offset(-170f, -205f),
        end = Offset(170f, 205f)
    )
    // Each bar runs bright edge to deep edge; the middle stops fall in the gap.
    val fixedGold = Brush.linearGradient(
        0.000f to Color(0xFFFFF6D6),
        0.359f to Color(0xFFC99E4A),
        0.500f to Color(0xFFC99E4A),
        0.641f to Color(0xFFFFF6D6),
        1.000f to Color(0xFFC99E4A),
        start = Offset(-4.6f, 0f),
        end = Offset(4.6f, 0f)
    )
    // Sweep starts at three o'clock and runs clockwise: fill at 4:30, key at 10:30.
    // First and last stops match, so there is no seam.
    val caseLight = Brush.sweepGradient(
        0.000f to Color(0xFFB9AF9C),
        0.125f to Color(0xFFEFE6D2),
        0.250f to Color(0xFFB9AF9C),
        0.375f to Color(0xFF8F8777),
        0.500f to Color(0xFFB9AF9C),
        0.625f to Color(0xFFFFFFFF),
        0.750f to Color(0xFFB9AF9C),
        0.875f to Color(0xFF8F8777),
        1.000f to Color(0xFFB9AF9C),
        center = Offset.Zero
    )

    init {
        // Geneva stripes: full chords of r = 203; the bezel and the moat mask the ends.
        val ux = 0.4695f
        val uy = -0.8829f
        for (k in -18..18) {
            val d = k * 11f
            val half = sqrt(203f * 203f - d * d)
            stripes.chronoLine(
                Offset(-uy * d - ux * half, ux * d - uy * half),
                Offset(-uy * d + ux * half, ux * d + uy * half)
            )
            val e = d + 2.75f
            val edgeHalf = sqrt(203f * 203f - e * e)
            stripeEdges.chronoLine(
                Offset(-uy * e - ux * edgeHalf, ux * e - uy * edgeHalf),
                Offset(-uy * e + ux * edgeHalf, ux * e + uy * edgeHalf)
            )
        }
        // 72 wolf teeth: concave rising flank, short land, steep drop.
        for (i in 0 until 72) {
            val a = i * 5.0
            val root = chronoPoint(a, 188.4f)
            val flank = chronoPoint(a + 2.0, 189.9f)
            val tipA = chronoPoint(a + 3.6, 194.6f)
            val tipB = chronoPoint(a + 4.3, 194.6f)
            if (i == 0) wheelRim.moveTo(root.x, root.y) else wheelRim.lineTo(root.x, root.y)
            wheelRim.lineTo(flank.x, flank.y)
            wheelRim.lineTo(tipA.x, tipA.y)
            wheelRim.lineTo(tipB.x, tipB.y)
        }
        wheelRim.close()
        wheelRim.addOval(Rect(-181.2f, -181.2f, 181.2f, 181.2f))
        wheelBevels.addOval(Rect(-157.8f, -157.8f, 157.8f, 157.8f))
        wheelBevels.addOval(Rect(-181.9f, -181.9f, 181.9f, 181.9f))
        wheelBevels.addOval(Rect(-187.6f, -187.6f, 187.6f, 187.6f))
        for (i in 0 until 5) {
            val a = i * 72.0 + 36.0
            spokes.chronoQuad(
                chronoPoint(a, 162.6f, -5.2f),
                chronoPoint(a, 182f, -3f),
                chronoPoint(a, 182f, 3f),
                chronoPoint(a, 162.6f, 5.2f)
            )
            spokeBevels.chronoLine(chronoPoint(a, 164.4f, -4.1f), chronoPoint(a, 180.4f, -2.1f))
            spokeBevels.chronoLine(chronoPoint(a, 164.4f, 4.1f), chronoPoint(a, 180.4f, 2.1f))
            screws.chronoDot(chronoPoint(a, 160.35f), 2f)
            screwSlots.chronoLine(chronoPoint(a, 160.35f, -1.5f), chronoPoint(a, 160.35f, 1.5f))
        }
        // Rose-engine braid: 72 lobes, so every baton sits on a crest.
        for (i in 0 until 720) {
            val deg = i * 0.5
            val swell = (2.3 * cos(deg * 72.0 * PI / 180.0)).toFloat()
            val pa = chronoPoint(deg, 205f + swell)
            val pb = chronoPoint(deg, 205f - swell)
            if (i == 0) {
                guillocheA.moveTo(pa.x, pa.y)
                guillocheB.moveTo(pb.x, pb.y)
            } else {
                guillocheA.lineTo(pa.x, pa.y)
                guillocheB.lineTo(pb.x, pb.y)
            }
        }
        guillocheA.close()
        guillocheB.close()
        for (i in 0 until 180) {
            val a = i * 2.0
            coinEdge.chronoLine(chronoPoint(a, 230.4f), chronoPoint(a, 235f))
        }
        for (i in 1 until 60) {
            val a = i * 6.0
            if (i % 5 == 0) {
                indexBody.chronoBaton(a, 210.5f, 226f, 2.6f, 2.6f)
                indexLit.chronoFacet(a, 211.6f, 224.9f, 1.75f, 1.9f, -1f)
                indexShade.chronoFacet(a, 211.6f, 224.9f, 1.75f, 1.9f, 1f)
                indexRidge.chronoLine(chronoPoint(a, 212.2f), chronoPoint(a, 224.3f))
            } else {
                minuteTicks.chronoLine(chronoPoint(a, 219.5f), chronoPoint(a, 226f))
            }
        }
        // Bezel origin at 0 deg: inverted triangle, apex towards the dial.
        indexBody.chronoTriangle(
            chronoPoint(0.0, 226.4f, -5.2f),
            chronoPoint(0.0, 226.4f, 5.2f),
            chronoPoint(0.0, 216.4f)
        )
        indexLit.chronoTriangle(
            chronoPoint(0.0, 225.4f),
            chronoPoint(0.0, 225.4f, -3.6f),
            chronoPoint(0.0, 218.2f)
        )
        indexShade.chronoTriangle(
            chronoPoint(0.0, 225.4f),
            chronoPoint(0.0, 225.4f, 3.6f),
            chronoPoint(0.0, 218.2f)
        )
        indexRidge.chronoLine(chronoPoint(0.0, 218.6f), chronoPoint(0.0, 225f))
        for (i in 1..3) {
            val c = chronoPoint(i * 90.0, 237.4f)
            studSeats.chronoDot(c, 2.4f)
            studs.chronoDot(c, 1.75f)
            studGlints.chronoDot(Offset(c.x - 0.55f, c.y - 0.55f), 0.6f)
        }
    }
}

@Composable
internal fun ChronoBrassBackground(
    chronoAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val g = remember { ChronoBrassGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (!unit.isFinite() || unit <= 0f) return@Canvas
        // Reduce the unwrapped angle in Double before narrowing to Float.
        val phase = if (chronoAngleDeg.isFinite()) chronoAngleDeg.toDouble() else 0.0
        val outer = (phase % 360.0).toFloat()
        val inner = ((-0.42 * phase) % 360.0).toFloat()
        val pull = if (dragNormalized.isFinite()) dragNormalized.coerceIn(-1f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchAlpha = (abs(pull) * 0.055f + flash * 0.07f).coerceIn(0f, 0.125f)
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            // Plane 0: case-fixed mainplate. The black disc restores the moat.
            drawPath(g.bed, Color(0xFF0A0C0E))
            drawPath(g.stripes, Color(0xFF151A1F), style = g.stripeBand)
            drawPath(g.stripeEdges, Color(0xFF262E35), style = g.hairline)
            drawCircle(Color.Black, 156.4f, Offset.Zero)
            // Plane 2: skeletonized wheel, counter-rotating at -0.42x.
            rotate(inner, Offset.Zero) {
                drawPath(g.hub, g.wheelBrass)
                drawPath(g.spokes, g.wheelBrass)
                drawPath(g.wheelRim, g.wheelBrass)
                drawPath(g.wheelBevels, Color(0xFFE9D29A), alpha = 0.5f, style = g.hairline)
                drawPath(g.spokeBevels, Color(0xFFE9D29A), alpha = 0.42f, style = g.hairline)
                drawPath(g.screws, Color(0xFF66727C))
                drawPath(g.screwSlots, Color(0xFF14171A), style = g.hairline)
            }
            // Plane 1: the only primary mechanical rotation.
            rotate(outer, Offset.Zero) {
                drawPath(g.bezel, g.ceramic)
                drawCircle(g.brassPolish, 200.4f, Offset.Zero, style = g.railInner)
                drawPath(g.guillocheA, Color(0xFF6B5329), style = g.hairline)
                drawPath(g.guillocheB, Color(0xFF4A3A1E), style = g.hairline)
                drawCircle(Color(0xFF2E2413), 209f, Offset.Zero, style = g.hairline)
                drawPath(g.minuteTicks, Color(0xFFC9A75C), style = g.fine)
                drawPath(g.indexBody, Color(0xFF33260F))
                drawPath(g.indexShade, Color(0xFF94722F))
                drawPath(g.indexLit, g.brassPolish)
                drawPath(g.indexRidge, Color(0xFFFFF6DA), alpha = 0.6f, style = g.hairline)
                drawCircle(g.brassPolish, 228.4f, Offset.Zero, style = g.railOuter)
                drawPath(g.coinEdge, Color(0xFF5A4724), style = g.fine)
                if (catchAlpha > 0f) {
                    drawPath(g.indexLit, accentColor, alpha = catchAlpha)
                }
            }
            // Plane 3: case-anchored, intentionally outside both rotate blocks.
            drawCircle(g.brassPolish, 197.6f, Offset.Zero, style = g.rehaut)
            // Fixed key and fill light. Modulate only darkens, so black stays black.
            drawPath(g.lightMap, g.caseLight, blendMode = BlendMode.Modulate)
            drawPath(g.bridge, Color(0xFF050505))
            drawPath(g.bridge, Color(0xFF4A3A1C), style = g.hairline)
            drawPath(g.doubleBaton, g.fixedGold)
            drawPath(g.batonGlints, Color.White, alpha = 0.6f, style = g.hairline)
            if (catchAlpha > 0f) {
                drawPath(g.doubleBaton, accentColor, alpha = catchAlpha)
            }
            drawPath(g.studSeats, Color(0xFF050505))
            drawPath(g.studs, Color(0xFFE7C77C))
            drawPath(g.studGlints, Color(0xFFFFF8E0))
            // Last Canvas operation. Foreground labels are a separate sibling.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
```

Notes for the integrator:

- No `vararg` of `Offset` anywhere: Kotlin rejects varargs of value classes, hence the
  explicit `chronoTriangle` / `chronoQuad` helpers.
- No Bézier calls, so the file does not depend on `quadraticBezierTo` vs `quadraticTo`
  across Compose versions; the concave tooth flank is two straight segments.
- The light map is a single draw call. If it has to go (for example a device where
  `Modulate` misbehaves), delete that one `drawPath`; nothing else depends on it.

---

## Section 3 — `CHRONO_BRASS_AGSL`

Add to `SkinShaders.kt` next to the other presets. Same uniform contract as every other
skin (`SkinShaderPool.buildApi33Effect` already sets all six uniforms), so no pool changes
beyond the enum and the two `when` branches.

What it does:

- **Sapphire crest.** A ~1 px warm-ivory line expands from the exact touch point, trailed
  by a soft champagne shoulder and a faint wide gold wave. Its brightness follows the
  squared dot product with the 10:30 key-light axis, so it flares along the same axis the
  Canvas light map uses and thins out across it — a caustic on a domed crystal rather
  than a uniform ring. It has crossed the whole dial by `uProgress = 0.74`.
- **Polished-metal sweep.** A specular lobe starts at the touch bearing and glides 252°
  around the bezel in direction `uDir`: tight ivory core, broad metal lobe, short wake
  behind it, and a faint twin lobe diametrically opposite (the two-lobe highlight of
  circular-brushed metal). Champagne gold on `NEXT`, bronze-silver on `PREV`.
- **Engraving catch.** The sweep is mostly multiplicative, and its additive part is gated
  by the luminance of the sampled pixel, so batons, ticks, and rails flare while the
  ceramic between them stays dark.
- **Counter sweep.** The wheel band gets a weaker multiply-only lobe moving the other way
  at `0.42x`, matching the Canvas counter-rotation.
- **Drag.** With `uProgress = 0` only a rail sheen on the pulled side remains; it goes to
  zero continuously with `uDrag`.

Rule compliance: all seven inputs are declared and read in `main()`; exactly one
`contents.eval`; no exponent-function calls (squares are written as products); no inverse
trigonometry — bearings are unit vectors combined by complex multiplication, so there is
no branch cut anywhere on the ring; every `exp` argument is clamped non-positive; `col`
is explicitly initialised from the sample; the result is clamped to `[0, col.a]`, which
keeps premultiplied alpha valid.

```kotlin
/**
 * CHRONO BRASS (designed by Claude Fable 5.2):
 * - Fine warm-ivory sapphire crest + champagne shoulder from the exact touch origin
 * - Directional polished-metal specular sweep around the brass bezel (champagne gold on
 *   NEXT, bronze-silver on PREV) that catches the engraved gold indices
 * - Counter-moving sheen on the skeleton wheel + live drag rail response
 */
private const val CHRONO_BRASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex product: adds two bearings without ever unwrapping an angle.
float2 chronoMul(float2 a, float2 b) {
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
    float env = smoothstep(0.0, 0.06, p)
              * (1.0 - smoothstep(0.74, 1.0, p));

    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    float material = smoothstep(0.322, 0.328, radius) * disk;
    float bezel = smoothstep(0.4125, 0.4165, radius)
                * (1.0 - smoothstep(0.4885, 0.4925, radius));
    float gear = smoothstep(0.324, 0.329, radius)
               * (1.0 - smoothstep(0.4045, 0.4095, radius));

    // Crest from the exact touch origin; the far edge is crossed by p = 0.74.
    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float2 normal = delta / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.03) / 0.74;
    float c0 = wave / (1.15 * px);
    float c1 = (wave + 5.0 * px) / (4.0 * px);
    float c2 = (wave + 15.0 * px) / (15.0 * px);
    float lead = exp(-c0 * c0) * env;
    float shoulder = exp(-c1 * c1) * env;
    float glow = exp(-c2 * c2) * env;
    // Crystal caustic: strongest along the 10:30 key-light axis.
    float2 keyLight = float2(-0.7071068, -0.7071068);
    float facet = dot(normal, keyLight);
    float glint = 0.40 + 0.60 * facet * facet;

    // Sub-pixel compression on the metal only; the black centre is never displaced.
    float2 sampleAt = clamp(
        fragCoord - normal * ((lead * 0.70 + shoulder * 0.30) * material),
        float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);
    float lum = dot(float3(src.r, src.g, src.b), float3(0.2126, 0.7152, 0.0722));
    float engraved = smoothstep(0.14, 0.58, lum);

    // Specular head starts at the touch bearing. Centre taps use twelve o'clock.
    // Screen y points down, so a positive turn is clockwise.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 4.40 * p;
    float2 heading = chronoMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(bearing - head), gap.y = sin(bearing - head).
    float2 gap = float2(dot(radial, heading),
                        radial.y * heading.x - radial.x * heading.y);
    float gx = clamp(gap.x, -1.0, 1.0);
    float core = exp((gx - 1.0) * 300.0);
    float lobe = exp((gx - 1.0) * 16.0);
    float2 behind = chronoMul(gap, float2(cos(0.22), dir * sin(0.22)));
    float wake = exp((clamp(behind.x, -1.0, 1.0) - 1.0) * 44.0);
    float twin = exp((-gx - 1.0) * 22.0);
    float sweep = (0.90 * core + 0.40 * lobe + 0.22 * wake + 0.14 * twin) * env;

    // The wheel answers the other way at 0.42x, like the Canvas plane beneath it.
    float counterTravel = -0.42 * travel;
    float2 counterHeading = chronoMul(start, float2(cos(counterTravel),
                                                    sin(counterTravel)));
    float counterLobe = exp((clamp(dot(radial, counterHeading), -1.0, 1.0) - 1.0)
                            * 9.0) * env;

    // Polished rails at r = 228.4 and r = 200.4 of the 480-unit dial.
    float railA = (radius - 0.4758) / (1.5 * px);
    float railB = (radius - 0.4175) / (1.3 * px);
    float rails = max(exp(-railA * railA), exp(-railB * railB));

    // Pull magnitude removes the sign discontinuity at zero.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * bezel;

    float3 ivory = float3(1.0, 0.957, 0.863);
    float3 champagne = float3(1.0, 0.851, 0.541);
    float3 bronzeSilver = float3(0.765, 0.788, 0.796);
    float3 accent = clamp(uAccent, float3(0.0), float3(1.0));
    // Matching resolver accents give exactly champagne / bronze-silver.
    float3 metal = mix(dir > 0.0 ? champagne : bronzeSilver, accent, 0.18);
    float3 crestTint = mix(ivory, metal, 0.24);

    float3 light = disk * (crestTint * lead * glint * 0.50
                         + metal * shoulder * 0.13
                         + metal * glow * 0.035);
    light += metal * sweep * bezel * (rails * 0.46 + engraved * 0.40 + 0.03);
    light += ivory * core * env * bezel * (rails * 0.40 + engraved * 0.30);
    light += mix(metal, ivory, 0.35) * dragLight
           * (rails * 0.16 + engraved * 0.07 + 0.02);
    // Multiplication lifts sampled engraving; addition is what reads on OLED black.
    float boost = material * (lead * 0.60 + shoulder * 0.22)
                + bezel * sweep * 0.90
                + gear * counterLobe * 0.34
                + dragLight * 0.18;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""
```

---

## Integration Checklist

Every place `TITANIUM_ULTRA` / `TitaniumUltraBackground` is wired needs a Chrono Brass
twin; `rg -n "TITANIUM_ULTRA|TitaniumUltraBackground" app/src` lists them.

1. `model/ReaderBackground`: add `CHRONO_BRASS` (plus its display name wherever skins
   are listed for the picker).
2. Add `ui/ChronoBrassCanvas.kt` from Section 2 unchanged.
3. `SkinShaders.kt`:
   - `SkinShaderPreset`: add `CHRONO_BRASS`.
   - `resolveShaderPreset`: `ReaderBackground.CHRONO_BRASS -> SkinShaderPreset.CHRONO_BRASS`.
   - `shaderSourceFor`: `SkinShaderPreset.CHRONO_BRASS -> CHRONO_BRASS_AGSL`.
   - Paste the Section 3 constant. Both `when`s are exhaustive, so a missed branch is a
     compile error rather than a silent fallback.
4. Skin style resolver: add the `ReaderSkinStyle` from 1.4.
5. Background dispatch: call
   `ChronoBrassBackground(chronoAngleDeg, dragNormalized, flashAlpha, accentColor, modifier)`
   with the same unwrapped angle state, drag, flash, and accent the Titanium branch uses.
   Pass `nextFlashColor` / `prevFlashColor` as the accent by turn direction.
6. Rotary path: Canvas only — `renderEffect = null`, `dragNormalized = 0f`,
   `flashAlpha = 0f`, no second haptic.
7. Foreground (`NEXT`, `SWIPE <- PREV`, HUD pills) stays a sibling drawn above the
   Canvas; nothing in this skin draws inside `r < 146` except black.

Verify on Watch 7 (none of this was run here):

- Builds clean. The APIs not already used by `TitaniumUltraCanvas.kt` are
  `BlendMode.Modulate`, `Brush.sweepGradient(vararg stops, center)`, and
  `drawCircle(brush, radius, center, style = ...)`.
- Logcat shows no `Failed to run AGSL shader CHRONO_BRASS`; the pool would otherwise
  blacklist the preset and the skin would silently run without its shader.
- Screenshot at rest: sample pixels at `r < 144` are exactly `#000000`; labels and pills
  are untouched.
- Bezel zeroed: origin triangle sits directly under the fixed double baton.
- Rotate several turns each way: wheel runs opposite at visibly less than half speed, no
  jump at 360° multiples, double baton and 3/6/9 studs never move.
- `NEXT` vs `PREV`: sweep direction and colour temperature flip; crest starts under the
  finger; no seam or flicker anywhere on the ring, including the 9 o'clock side.
- Slow drag and release: rail sheen grows and fades with no pop at zero.
- Tuning knobs if it reads too strong or too weak on glass: light-map dark stop
  `0xFF8F8777`, guilloché colours, shader `sweep` weights, crest gain `0.50`.

