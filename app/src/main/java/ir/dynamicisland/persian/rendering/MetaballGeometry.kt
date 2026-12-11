package ir.dynamicisland.persian.rendering

/*
 * Exact cubic Bezier metaball bridge, velocity-based stretch-drop merge dynamics,
 * rubber-band pull-down tension, and liquify bottom-edge drip geometry.
 * Stretch-drop merge (blur/darken/elongation) and bottom liquify drip concepts
 * adapted from the MIT-licensed expo-scroll-metaball project by rit3zh
 * (https://github.com/rit3zh/expo-scroll-metaball).
 */

import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

data class PointF2D(val x: Float, val y: Float)

data class MetaballNeck(
    val p1: PointF2D,
    val p2: PointF2D,
    val p3: PointF2D,
    val p4: PointF2D,
    val h1: PointF2D,
    val h2: PointF2D,
    val h3: PointF2D,
    val h4: PointF2D,
)

data class StretchDropParams(
    val stretchPx: Float,
    val stretchRatio: Float,
    val neckHandleBoost: Float,
    val mergeBlurDp: Float,
    val mergeDarkenAlpha: Float,
)

data class PullDownTension(
    val progress: Float,
    val stretchYDp: Float,
    val dripAmount: Float,
)

data class DripLobe(
    val centerX: Float,
    val bottomY: Float,
    val dropLengthPx: Float,
    val radiusPx: Float,
)

/**
 * Computes an exact cubic Bezier metaball bridge connecting two circles of radii
 * [radius1] and [radius2] centered at [center1] and [center2].
 * Used by the Android 8–11 Canvas rendering layer.
 */
fun metaballNeck(
    center1: PointF2D,
    radius1: Float,
    center2: PointF2D,
    radius2: Float,
    v: Float = 0.5f,
    handleLenRate: Float = 2.4f,
    maxDistance: Float = (radius1 + radius2) * 2.2f,
): MetaballNeck? {
    if (radius1 <= 0f || radius2 <= 0f) return null

    val dx = center2.x - center1.x
    val dy = center2.y - center1.y
    val distance = hypot(dx, dy)

    if (distance == 0f || distance > maxDistance || distance <= abs(radius1 - radius2)) {
        return null
    }

    val u1: Float
    val u2: Float
    if (distance < radius1 + radius2) {
        val cosU1 = ((radius1 * radius1 + distance * distance - radius2 * radius2) /
            (2f * radius1 * distance)).coerceIn(-1f, 1f)
        val cosU2 = ((radius2 * radius2 + distance * distance - radius1 * radius1) /
            (2f * radius2 * distance)).coerceIn(-1f, 1f)
        u1 = acos(cosU1)
        u2 = acos(cosU2)
    } else {
        u1 = 0f
        u2 = 0f
    }

    val pi = PI.toFloat()
    val halfPi = (PI / 2.0).toFloat()

    val angleBetweenCenters = atan2(dy, dx)
    val maxSpread = acos(((radius1 - radius2) / distance).coerceIn(-1f, 1f))

    val angle1a = angleBetweenCenters + u1 + (maxSpread - u1) * v
    val angle1b = angleBetweenCenters - u1 - (maxSpread - u1) * v
    val angle2a = angleBetweenCenters + pi - u2 - (pi - u2 - maxSpread) * v
    val angle2b = angleBetweenCenters - pi + u2 + (pi - u2 - maxSpread) * v

    val p1 = pointOnCircle(center1, radius1, angle1a)
    val p2 = pointOnCircle(center1, radius1, angle1b)
    val p3 = pointOnCircle(center2, radius2, angle2a)
    val p4 = pointOnCircle(center2, radius2, angle2b)

    val totalRadius = radius1 + radius2
    val p1ToP3 = hypot(p1.x - p3.x, p1.y - p3.y)
    val d2Base = min(v * handleLenRate, p1ToP3 / totalRadius)
    val d2 = d2Base * min(1f, distance * 2f / totalRadius)

    val r1Handle = radius1 * d2
    val r2Handle = radius2 * d2

    val h1 = pointOnCircle(p1, r1Handle, angle1a - halfPi)
    val h2 = pointOnCircle(p2, r1Handle, angle1b + halfPi)
    val h3 = pointOnCircle(p3, r2Handle, angle2a + halfPi)
    val h4 = pointOnCircle(p4, r2Handle, angle2b - halfPi)

    return MetaballNeck(
        p1 = p1,
        p2 = p2,
        p3 = p3,
        p4 = p4,
        h1 = h1,
        h2 = h2,
        h3 = h3,
        h4 = h4,
    )
}

/**
 * Velocity-enhanced metaball neck: shifts the effective satellite anchor toward
 * the pill by [stretchPx] and thickens the Bezier handle spread by [neckHandleBoost].
 */
fun stretchedMetaballNeck(
    pillCapCenter: PointF2D,
    pillCapRadius: Float,
    satCenter: PointF2D,
    satRadius: Float,
    stretchPx: Float,
    neckHandleBoost: Float,
    maxDistance: Float,
): MetaballNeck? {
    val dx = pillCapCenter.x - satCenter.x
    val dy = pillCapCenter.y - satCenter.y
    val dist = hypot(dx, dy)
    if (dist <= 0.001f) return null

    val clampedStretch = stretchPx.coerceIn(0f, dist * 0.45f)
    val shiftedSat = PointF2D(
        x = satCenter.x + (dx / dist) * clampedStretch,
        y = satCenter.y + (dy / dist) * clampedStretch,
    )
    val boost = neckHandleBoost.coerceIn(1f, 1.85f)
    val spreadV = (0.5f + (boost - 1f) * 0.22f).coerceIn(0.5f, 0.72f)
    return metaballNeck(
        center1 = pillCapCenter,
        radius1 = pillCapRadius,
        center2 = shiftedSat,
        radius2 = satRadius,
        v = spreadV,
        handleLenRate = 2.4f * boost,
        maxDistance = maxDistance * boost,
    )
}

/**
 * Computes stretch-drop elongation, blur, darkening, and metaball neck boost
 * as the satellite merges into or emerges from the pill.
 */
fun computeStretchDropParams(
    presence: Float,
    transitionSpeed: Float,
    baseRadiusPx: Float,
): StretchDropParams {
    val p = presence.coerceIn(0f, 1f)
    val midMerge = sin(p * PI).toFloat().coerceIn(0f, 1f)
    val speedNorm = (abs(transitionSpeed) / 6f).coerceIn(0f, 1f)
    val intensity = (midMerge * (0.65f + 0.55f * speedNorm)).coerceIn(0f, 1f)
    val safeRadius = baseRadiusPx.coerceAtLeast(0f)

    return StretchDropParams(
        stretchPx = safeRadius * 0.95f * intensity,
        stretchRatio = intensity,
        neckHandleBoost = 1f + 0.52f * intensity,
        mergeBlurDp = 5.5f * intensity,
        mergeDarkenAlpha = 0.58f * intensity,
    )
}

/**
 * Computes rubber-band pull-down resistance and liquid drip buildup while the
 * user pulls down on the compact pill to spring-expand the island.
 */
fun computePullDownTension(
    dragYPx: Float,
    thresholdPx: Float,
): PullDownTension {
    val safeThreshold = thresholdPx.coerceAtLeast(1f)
    val safeDrag = dragYPx.coerceAtLeast(0f)
    val ratio = safeDrag / safeThreshold
    val damped = 1f - 1f / (1f + ratio * 1.15f)
    val progress = (safeDrag / safeThreshold).coerceIn(0f, 1f)
    return PullDownTension(
        progress = progress,
        stretchYDp = (damped * 28f).coerceIn(0f, 28f),
        dripAmount = (damped * 1.15f).coerceIn(0f, 1f),
    )
}

/**
 * Computes three organic bottom-edge drip lobes used identically by the API 31–32
 * RenderEffect blur pass and the API 26–30 Canvas Bezier drip fallback.
 */
fun computeBottomDripLobes(
    pillCenterX: Float,
    pillHalfWidth: Float,
    pillBottomY: Float,
    dripAmount: Float,
    dripPhase: Float,
    maxDropPx: Float,
): List<DripLobe> {
    val da = dripAmount.coerceIn(0f, 1f)
    if (da <= 0.01f || maxDropPx <= 0.5f || pillHalfWidth <= 1f) return emptyList()

    return listOf(
        DripLobe(
            centerX = pillCenterX - pillHalfWidth * 0.44f,
            bottomY = pillBottomY,
            dropLengthPx = maxDropPx * da * (0.58f + 0.34f * sin(dripPhase)),
            radiusPx = (maxDropPx * (0.42f + 0.16f * da) * (0.65f + 0.35f * da)).coerceAtLeast(2f),
        ),
        DripLobe(
            centerX = pillCenterX,
            bottomY = pillBottomY,
            dropLengthPx = maxDropPx * da * (0.78f + 0.22f * sin(dripPhase + 1.9f)),
            radiusPx = (maxDropPx * (0.48f + 0.18f * da) * (0.70f + 0.30f * da)).coerceAtLeast(2f),
        ),
        DripLobe(
            centerX = pillCenterX + pillHalfWidth * 0.44f,
            bottomY = pillBottomY,
            dropLengthPx = maxDropPx * da * (0.54f + 0.32f * sin(dripPhase + 3.7f)),
            radiusPx = (maxDropPx * (0.40f + 0.16f * da) * (0.65f + 0.35f * da)).coerceAtLeast(2f),
        ),
    )
}

fun buildLiquifyDripPath(lobe: DripLobe): Path {
    val halfBase = lobe.radiusPx * 2.15f
    val y0 = lobe.bottomY - 2f
    val tipY = lobe.bottomY + lobe.dropLengthPx + lobe.radiusPx * 0.45f
    return Path().apply {
        moveTo(lobe.centerX - halfBase, y0)
        cubicTo(
            lobe.centerX - halfBase * 0.42f,
            y0,
            lobe.centerX - lobe.radiusPx * 1.05f,
            tipY,
            lobe.centerX,
            tipY,
        )
        cubicTo(
            lobe.centerX + lobe.radiusPx * 1.05f,
            tipY,
            lobe.centerX + halfBase * 0.42f,
            y0,
            lobe.centerX + halfBase,
            y0,
        )
        close()
    }
}

fun MetaballNeck.toComposePath(): Path {
    return Path().apply {
        moveTo(p1.x, p1.y)
        cubicTo(h1.x, h1.y, h3.x, h3.y, p3.x, p3.y)
        lineTo(p4.x, p4.y)
        cubicTo(h4.x, h4.y, h2.x, h2.y, p2.x, p2.y)
        close()
    }
}

private fun pointOnCircle(center: PointF2D, radius: Float, angleRad: Float): PointF2D {
    return PointF2D(
        x = center.x + cos(angleRad) * radius,
        y = center.y + sin(angleRad) * radius,
    )
}