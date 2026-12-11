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
    drawArc(
        brass, -118f, 216f, false, Offset(-190f, -199f),
        Size(386f, 379f), style = fine
    )
    drawArc(
        gilt, 111f, 93f, false, Offset(-190f, -199f),
        Size(386f, 379f), alpha = 0.8f, style = fine
    )
    drawArc(
        midnight, 28f, 261f, false, Offset(-162f, -153f),
        Size(323f, 316f), style = medium
    )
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
