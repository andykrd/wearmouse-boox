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
