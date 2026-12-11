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
