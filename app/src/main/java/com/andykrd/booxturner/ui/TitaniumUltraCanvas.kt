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
