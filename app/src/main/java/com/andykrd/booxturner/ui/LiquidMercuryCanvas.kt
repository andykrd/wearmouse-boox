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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun mercuryPoint(angle: Double, radius: Float): Offset = Offset(
    (cos(angle) * radius).toFloat(),
    (sin(angle) * radius).toFloat()
)

// EvenOdd gives a real hole, including for the clipping contour.
private fun mercuryAnnulus(): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (edge in 0..1) {
        for (i in 0 until 256) {
            val a = i * (2.0 * PI / 256.0)
            val r = if (edge == 0) {
                228f + (2.8 * sin(3.0 * a + 0.4) + 1.2 * cos(2.0 * a)).toFloat()
            } else {
                177f + (2.1 * sin(3.0 * a - 0.7) + 1.0 * cos(2.0 * a)).toFloat()
            }
            val point = mercuryPoint(a, r)
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
}

// Closed tapered reflection; width is HALF-width at the center of the ribbon.
private fun mercuryRibbon(
    startDegrees: Float,
    sweepDegrees: Float,
    radius: Float,
    width: Float,
    bend: Float
): Path = Path().apply {
    for (side in 0..1) {
        for (j in 0..96) {
            val i = if (side == 0) j else 96 - j
            val t = i / 96.0
            val a = (startDegrees + sweepDegrees * t) * PI / 180.0
            val taper = sin(PI * t).toFloat()
            val mid = radius + bend * sin(2.0 * PI * t).toFloat()
            val r = mid + (if (side == 0) 1f else -1f) * width * taper
            val point = mercuryPoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

private class MercuryGeometry {
    val body = mercuryAnnulus()
    val broad = mercuryRibbon(-155f, 151f, 207f, 13f, 4f)
    val darkCut = mercuryRibbon(-148f, 139f, 210f, 5f, 4f)
    val silver = mercuryRibbon(-148f, 128f, 201f, 3.2f, 4f)
    val whiteEdge = mercuryRibbon(-141f, 111f, 198f, 0.72f, 4f)
    val backReflection = mercuryRibbon(35f, 99f, 215f, 5.2f, -3f)
    val backEdge = mercuryRibbon(39f, 85f, 219f, 0.85f, -3f)
    val outerLip = mercuryRibbon(187f, 124f, 226f, 0.85f, 0.7f)
    val innerLip = mercuryRibbon(-53f, 100f, 181f, 0.75f, 0.8f)
    val meniscusA = mercuryRibbon(12f, 55f, 169f, 1.4f, 1.8f)
    val meniscusB = mercuryRibbon(195f, 35f, 165f, 0.8f, -1.2f)
    val beadPositions = arrayOf(
        mercuryPoint(83.0 * PI / 180.0, 170f),
        mercuryPoint(181.0 * PI / 180.0, 166f),
        mercuryPoint(309.0 * PI / 180.0, 171f)
    )
    val beadRadii = floatArrayOf(2.8f, 1.8f, 2.2f)
    val gunmetal = Brush.radialGradient(
        0.00f to Color(0xFF080C11),
        0.73f to Color(0xFF080C11),
        0.77f to Color(0xFF53616D),
        0.81f to Color(0xFF10171E),
        0.86f to Color(0xFF293640),
        0.94f to Color(0xFF10171E),
        0.975f to Color(0xFF6D7C88),
        1.00f to Color(0xFF111820),
        center = Offset.Zero,
        radius = 233f
    )
    val reflection = Brush.linearGradient(
        0.00f to Color(0xFF34424D),
        0.25f to Color(0xFFA9B8C6),
        0.43f to Color(0xFFE7F0F6),
        0.55f to Color(0xFF7C8D9B),
        0.73f to Color(0xFF29343F),
        1.00f to Color(0xFFBAC8D4),
        start = Offset(-220f, -180f),
        end = Offset(220f, 130f)
    )
}

@Composable
internal fun LiquidMercuryBackground(
    flowAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { MercuryGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f) return@Canvas
        // Reduce each layer AFTER multiplying the unwrapped phase.
        // Double intermediates avoid unnecessarily losing rotation precision.
        val phase = if (flowAngleDeg.isFinite()) flowAngleDeg.toDouble() else 0.0
        val bodyAngle = (phase % 360.0).toFloat()
        val ribbonRelative = ((-0.3 * phase) % 360.0).toFloat()
        val rearRelative = ((-1.4 * phase) % 360.0).toFloat()
        val satelliteAngle = ((-0.6 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchLight = (drag * 0.12f + flash * 0.08f).coerceIn(0f, 0.2f)
        val origin = center
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(bodyAngle, Offset.Zero) {
                drawPath(geometry.body, geometry.gunmetal)
                clipPath(geometry.body) {
                    rotate(ribbonRelative, Offset.Zero) {
                        drawPath(geometry.broad, geometry.reflection)
                        drawPath(geometry.darkCut, Color(0xFF0B1118), alpha = 0.93f)
                        drawPath(geometry.silver, geometry.reflection)
                        drawPath(geometry.whiteEdge, Color(0xFFF0F6FA), alpha = 0.92f)
                        if (catchLight > 0f) {
                            drawPath(geometry.broad, accentColor, alpha = catchLight)
                        }
                    }
                    rotate(rearRelative, Offset.Zero) {
                        drawPath(geometry.backReflection, geometry.reflection, alpha = 0.70f)
                        drawPath(geometry.backEdge, Color(0xFFDCE8F0), alpha = 0.78f)
                    }
                    drawPath(geometry.outerLip, Color(0xFFC9D8E3), alpha = 0.76f)
                    drawPath(geometry.innerLip, Color(0xFFB5C5D3), alpha = 0.70f)
                }
            }
            rotate(satelliteAngle, Offset.Zero) {
                drawPath(geometry.meniscusA, geometry.reflection, alpha = 0.70f)
                drawPath(geometry.meniscusB, Color(0xFF8A9CA9), alpha = 0.62f)
                for (i in geometry.beadPositions.indices) {
                    val point = geometry.beadPositions[i]
                    val r = geometry.beadRadii[i]
                    drawCircle(Color(0xFF536572), r, point)
                    drawCircle(Color(0xFFD9E5EE), r * 0.47f, point + Offset(-0.5f, -0.65f))
                    drawCircle(Color(0xFF10161D), r * 0.40f, point + Offset(0.55f, 0.6f))
                }
            }
            // Guard against accidental future geometry encroachment; foreground is separate.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
