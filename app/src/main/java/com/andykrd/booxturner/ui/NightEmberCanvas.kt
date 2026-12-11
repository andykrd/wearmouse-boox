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
