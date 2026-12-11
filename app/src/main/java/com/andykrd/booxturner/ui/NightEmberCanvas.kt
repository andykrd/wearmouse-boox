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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun emberPoint(degrees: Double, radius: Float): Offset {
    val a = degrees * PI / 180.0
    return Offset((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
}

private fun emberBody(): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (edge in 0..1) {
        for (i in 0 until 256) {
            val a = i * 2.0 * PI / 256.0
            val radius = if (edge == 0) {
                233f + (1.3 * sin(5.0 * a) + 0.6 * cos(11.0 * a)).toFloat()
            } else {
                170f + (1.2 * sin(3.0 * a + 0.7) + 0.6 * cos(7.0 * a)).toFloat()
            }
            val x = (cos(a) * radius).toFloat()
            val y = (sin(a) * radius).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun emberVein(index: Int): Path = Path().apply {
    val start = index * 30.0 + 5.0 * sin(index * 2.3)
    // Branches are part of the same remembered path, with separate contours.
    for (branch in 0..1) {
        for (j in 0..24) {
            val t = j / 24.0
            val radius = if (branch == 0) 173.0 + 63.0 * t else 198.0 + 33.0 * t
            val a = start + 7.0 * sin(t * 5.3 + index) +
                2.0 * sin(t * 17.0 + index * 0.7) +
                (if (branch == 0) 0.0 else 13.0 * t)
            val point = emberPoint(a, radius.toFloat())
            if (j == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
    }
}

private fun emberLip(start: Double, sweep: Double, radius: Float): Path = Path().apply {
    for (i in 0..72) {
        val t = i / 72.0
        val point = emberPoint(start + sweep * t, radius + sin(t * PI).toFloat())
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
}

private class EmberGeometry {
    val body = emberBody()
    val veins = Array(12) { emberVein(it) }
    val strengths = FloatArray(12) { 0.32f + (it % 4) * 0.12f }
    val lipA = emberLip(-158.0, 104.0, 170f)
    val lipB = emberLip(28.0, 66.0, 171f)
    val motePositions = Array(7) { i ->
        emberPoint(i * 51.428571 + 8.0 * sin(i * 1.7), 157f + (i % 4) * 6f)
    }
    val moteRadii = floatArrayOf(0.85f, 1.15f, 0.7f, 1.0f, 0.75f, 1.2f, 0.8f)
    val sootStroke = Stroke(width = 5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val haloStroke = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val seamStroke = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val coreStroke = Stroke(width = 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val lipHalo = Stroke(width = 5f, cap = StrokeCap.Round)
    val lipCore = Stroke(width = 0.85f, cap = StrokeCap.Round)
    val rock = Brush.radialGradient(
        0.00f to Color(0xFF080503),
        0.71f to Color(0xFF080503),
        0.74f to Color(0xFF24130B),
        0.80f to Color(0xFF100B08),
        0.88f to Color(0xFF1B100A),
        0.97f to Color(0xFF0D0906),
        1.00f to Color(0xFF21120B),
        center = Offset.Zero,
        radius = 235f
    )
}

@Composable
internal fun NightEmberBackground(
    emberPhaseDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { EmberGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f || !unit.isFinite()) return@Canvas
        val phase = if (emberPhaseDeg.isFinite()) emberPhaseDeg.toDouble() else 0.0
        val bodyAngle = (phase % 360.0).toFloat()
        val seamRelative = ((-0.25 * phase) % 360.0).toFloat()
        val lipAngle = ((0.5 * phase) % 360.0).toFloat()
        val moteAngle = ((-0.5 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val lift = 0.045f * drag + 0.035f * flash
        // Bound caller accent to warm copper, even if an unrelated skin color leaks in.
        val safeAccent = if (accentColor == Color.Unspecified) Color(0xFFD97724) else accentColor
        val warmAccent = Color(
            red = safeAccent.red.coerceIn(0.45f, 0.96f),
            green = safeAccent.green.coerceIn(0.15f, 0.55f),
            blue = safeAccent.blue.coerceIn(0f, 0.14f),
            alpha = 1f
        )
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(bodyAngle, Offset.Zero) {
                drawPath(geometry.body, geometry.rock)
                clipPath(geometry.body) {
                    rotate(seamRelative, Offset.Zero) {
                        for (i in geometry.veins.indices) {
                            val vein = geometry.veins[i]
                            val strength = geometry.strengths[i]
                            drawPath(vein, Color(0xFF050302), style = geometry.sootStroke)
                            drawPath(
                                vein, Color(0xFF9A3412), alpha = strength * 0.22f,
                                style = geometry.haloStroke
                            )
                            drawPath(
                                vein, Color(0xFFD97724), alpha = strength * 0.48f,
                                style = geometry.seamStroke
                            )
                            drawPath(
                                vein, Color(0xFFF59E42), alpha = strength * 0.32f,
                                style = geometry.coreStroke
                            )
                            if (lift > 0f) {
                                drawPath(vein, warmAccent, alpha = lift, style = geometry.haloStroke)
                            }
                        }
                    }
                }
            }
            rotate(lipAngle, Offset.Zero) {
                drawPath(geometry.lipA, Color(0xFF9A3412), alpha = 0.10f, style = geometry.lipHalo)
                drawPath(geometry.lipB, Color(0xFF9A3412), alpha = 0.07f, style = geometry.lipHalo)
                drawPath(geometry.lipA, Color(0xFFD97724), alpha = 0.24f, style = geometry.lipCore)
                drawPath(geometry.lipB, Color(0xFFD97724), alpha = 0.16f, style = geometry.lipCore)
            }
            rotate(moteAngle, Offset.Zero) {
                for (i in geometry.motePositions.indices) {
                    val point = geometry.motePositions[i]
                    val radius = geometry.moteRadii[i]
                    drawCircle(Color(0xFF9A3412), radius * 2.6f, point, alpha = 0.08f)
                    drawCircle(Color(0xFFD97724), radius, point, alpha = 0.38f)
                    drawCircle(Color(0xFFF59E42), radius * 0.45f, point, alpha = 0.28f)
                }
            }
            // LAST background primitive. Extra 2 px protect the required 144 px disk.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
