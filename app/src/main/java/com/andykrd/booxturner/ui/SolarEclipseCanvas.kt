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

private fun eclipsePoint(angle: Double, radius: Float): Offset = Offset(
    (cos(angle) * radius).toFloat(),
    (sin(angle) * radius).toFloat()
)

// EvenOdd produces a true annular hole for both fill and clipping.
private fun eclipseAnnulus(
    innerRadius: Float,
    outerRadius: Float,
    innerWobble: Float,
    outerWobble: Float,
    phase: Float
): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    val phaseD = phase.toDouble()
    for (edge in 0..1) {
        for (i in 0 until 288) {
            val a = i * (2.0 * PI / 288.0)
            val radialOffset = if (edge == 0) {
                outerWobble.toDouble() * sin(5.0 * a + phaseD) +
                    outerWobble.toDouble() * 0.44 * cos(2.0 * a - phaseD)
            } else {
                innerWobble.toDouble() * sin(4.0 * a - phaseD) +
                    innerWobble.toDouble() * 0.50 * cos(2.0 * a + phaseD)
            }
            val baseRadius = if (edge == 0) outerRadius else innerRadius
            val point = eclipsePoint(a, baseRadius + radialOffset.toFloat())
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
}

// Closed tapered arc; width is the radial half-width at the center of the ribbon.
private fun eclipseRibbon(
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
            val point = eclipsePoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

// Pointed radial corona filament. Angular half-width is largest near mid-radius.
private fun eclipseStreamer(
    centerDegrees: Float,
    innerRadius: Float,
    outerRadius: Float,
    halfWidthDegrees: Float,
    skewDegrees: Float
): Path = Path().apply {
    val steps = 32
    for (side in 0..1) {
        for (j in 0..steps) {
            val i = if (side == 0) j else steps - j
            val t = i / steps.toDouble()
            val taper = sin(PI * t)
            val curvedCenter = centerDegrees.toDouble() +
                skewDegrees.toDouble() * (t - 0.5)
            val offsetDegrees = (if (side == 0) 1.0 else -1.0) *
                halfWidthDegrees.toDouble() * taper
            val a = (curvedCenter + offsetDegrees) * PI / 180.0
            val r = innerRadius + (outerRadius - innerRadius) * t.toFloat()
            val point = eclipsePoint(a, r)
            if (side == 0 && j == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }
    close()
}

private fun eclipseDiamond(
    centerDegrees: Double,
    innerRadius: Float,
    middleRadius: Float,
    outerRadius: Float,
    halfWidthDegrees: Double
): Path = Path().apply {
    val center = centerDegrees * PI / 180.0
    val width = halfWidthDegrees * PI / 180.0
    val inner = eclipsePoint(center, innerRadius)
    val left = eclipsePoint(center - width, middleRadius)
    val outer = eclipsePoint(center, outerRadius)
    val right = eclipsePoint(center + width, middleRadius)
    moveTo(inner.x, inner.y)
    lineTo(left.x, left.y)
    lineTo(outer.x, outer.y)
    lineTo(right.x, right.y)
    close()
}

private class EclipseGeometry {
    val outerVeil = eclipseAnnulus(171f, 233f, 0.55f, 1.05f, -0.35f)
    val coronaBody = eclipseAnnulus(163f, 229f, 1.15f, 2.35f, 0.55f)
    val innerPearlBand = eclipseAnnulus(164f, 169f, 0.28f, 0.46f, 0.18f)

    val mainStreamers = arrayOf(
        eclipseStreamer(-164f, 166f, 222f, 0.66f, 7.5f),
        eclipseStreamer(-109f, 165f, 207f, 0.43f, -5.0f),
        eclipseStreamer(-58f, 167f, 232f, 0.58f, 6.5f),
        eclipseStreamer(-7f, 166f, 214f, 0.38f, -4.2f),
        eclipseStreamer(47f, 165f, 228f, 0.64f, 7.0f),
        eclipseStreamer(101f, 167f, 218f, 0.41f, -5.8f),
        eclipseStreamer(152f, 166f, 233f, 0.54f, 5.0f)
    )
    val mainStreamerAlphas = floatArrayOf(0.44f, 0.32f, 0.41f, 0.28f, 0.45f, 0.31f, 0.39f)

    val outerWisps = arrayOf(
        eclipseStreamer(-145f, 184f, 234f, 0.82f, 12.0f),
        eclipseStreamer(-62f, 176f, 226f, 0.68f, -9.0f),
        eclipseStreamer(16f, 188f, 234f, 0.78f, 10.0f),
        eclipseStreamer(88f, 180f, 228f, 0.61f, -8.0f),
        eclipseStreamer(154f, 186f, 232f, 0.70f, 7.0f)
    )
    val outerWispAlphas = floatArrayOf(0.16f, 0.13f, 0.15f, 0.12f, 0.14f)

    val prominences = arrayOf(
        eclipseRibbon(-151f, 31f, 159f, 0.62f, 1.0f),
        eclipseRibbon(-24f, 22f, 158.5f, 0.48f, -0.8f),
        eclipseRibbon(72f, 28f, 159.5f, 0.56f, 0.9f),
        eclipseRibbon(139f, 18f, 158.7f, 0.44f, -0.6f)
    )
    val prominenceAlphas = floatArrayOf(0.34f, 0.25f, 0.29f, 0.22f)

    val diamondCenter = eclipsePoint(-PI / 2.0, 154.2f)
    val diamondCore = eclipseDiamond(-90.0, 145.2f, 154.0f, 162.4f, 1.34)
    val diamondRay = eclipseStreamer(-90f, 157.5f, 202f, 0.30f, 5.5f)

    val coronaBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.675f to Color(0x00000000L),
        0.700f to Color(0x66FFF3D6L),
        0.735f to Color(0x3DF5F8FFL),
        0.820f to Color(0x28E7C88BL),
        0.920f to Color(0x14B99F74L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val veilBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.710f to Color(0x00000000L),
        0.770f to Color(0x0A8E96A3L),
        0.865f to Color(0x10E7C88BL),
        0.970f to Color(0x0899A7B8L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val pearlBandBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.696f to Color(0x00000000L),
        0.705f to Color(0x8AFFF8E3L),
        0.716f to Color(0x38F5F8FFL),
        0.728f to Color(0x00000000L),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val streamerBrush = Brush.radialGradient(
        0.00f to Color(0x00000000L),
        0.690f to Color(0x00000000L),
        0.720f to Color(0x9AFFF3D6L),
        0.835f to Color(0x48E7C88BL),
        1.00f to Color(0x00000000L),
        center = Offset.Zero,
        radius = 234f
    )
    val diamondHaloBrush = Brush.radialGradient(
        0.00f to Color(0xAFFFFDF2L),
        0.32f to Color(0x5AFFF0C0L),
        0.68f to Color(0x1AE7C88BL),
        1.00f to Color(0x00000000L),
        center = diamondCenter,
        radius = 13.5f
    )
}

@Composable
internal fun SolarEclipseBackground(
    coronaAngleDeg: Float,
    dragNormalized: Float,
    flashAlpha: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val geometry = remember { EclipseGeometry() }
    Canvas(modifier = modifier) {
        drawRect(Color.Black)
        val unit = size.minDimension / 480f
        if (unit <= 0f) return@Canvas

        // Reduce each layer after multiplying the unwrapped phase. Double
        // intermediates preserve smooth bezel rotation over long sessions.
        val phase = if (coronaAngleDeg.isFinite()) coronaAngleDeg.toDouble() else 0.0
        val coronaAngle = (phase % 360.0).toFloat()
        val wispAngle = ((-0.38 * phase) % 360.0).toFloat()
        val drag = if (dragNormalized.isFinite()) abs(dragNormalized).coerceIn(0f, 1f) else 0f
        val flash = if (flashAlpha.isFinite()) flashAlpha.coerceIn(0f, 1f) else 0f
        val catchLight = (drag * 0.10f + flash * 0.14f).coerceIn(0f, 0.22f)
        val origin = center

        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            rotate(wispAngle, Offset.Zero) {
                drawPath(geometry.outerVeil, geometry.veilBrush, alpha = 0.78f)
                for (i in geometry.outerWisps.indices) {
                    drawPath(
                        geometry.outerWisps[i],
                        Color(0xFFD9E2EC),
                        alpha = geometry.outerWispAlphas[i]
                    )
                }
            }

            rotate(coronaAngle, Offset.Zero) {
                drawPath(geometry.coronaBody, geometry.coronaBrush)
                clipPath(geometry.coronaBody) {
                    drawPath(geometry.innerPearlBand, geometry.pearlBandBrush, alpha = 0.92f)
                    for (i in geometry.mainStreamers.indices) {
                        drawPath(
                            geometry.mainStreamers[i],
                            geometry.streamerBrush,
                            alpha = geometry.mainStreamerAlphas[i]
                        )
                    }
                    if (catchLight > 0f) {
                        drawPath(geometry.coronaBody, accentColor, alpha = catchLight * 0.38f)
                    }
                }

                // Prominences sit in the narrow gap inside the annulus's inner
                // edge, just outside the lunar limb, so they are drawn after the clipped corona.
                for (i in geometry.prominences.indices) {
                    drawPath(
                        geometry.prominences[i],
                        Color(0xFFE2A48E),
                        alpha = geometry.prominenceAlphas[i]
                    )
                }

                // The single diamond-ring gleam bridges the black lunar limb and inner corona.
                drawPath(
                    geometry.diamondRay,
                    Color(0xFFFFE6B3),
                    alpha = 0.30f + catchLight
                )
                drawCircle(geometry.diamondHaloBrush, 13.5f, geometry.diamondCenter, alpha = 0.82f)
                drawPath(geometry.diamondCore, Color(0xFFFFFDF2), alpha = 0.90f)
                if (catchLight > 0f) {
                    drawPath(
                        geometry.diamondCore,
                        accentColor,
                        alpha = (catchLight * 1.6f).coerceAtMost(0.35f)
                    )
                }
            }

            // The opaque lunar silhouette is intentionally final: no corona layer
            // may encroach on the pure-black center or reading surface.
            drawCircle(Color.Black, 146f, Offset.Zero)
        }
    }
}
