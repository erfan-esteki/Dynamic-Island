package ir.dynamicisland.persian.rendering

/*
 * Three-layer Gooey rendering surface with stretch-drop merging and bottom liquify drips:
 * - Android 13+ (API 33+): Unified AGSL SDF shader with stretched capsule merge, bottom drips & edge glow.
 * - Android 12 (API 31–32): RenderEffect Gaussian blur + alpha threshold chain fusing capsule & drip lobes.
 * - Android 8–11 (API 26–30): Velocity-stretched cubic Bezier metaballNeck & Bezier bottom drip paths.
 * Stretch-drop and bottom liquify drip visuals adapted from the MIT-licensed expo-scroll-metaball
 * project by rit3zh (https://github.com/rit3zh/expo-scroll-metaball).
 */

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

@Composable
fun GooeyIslandSurface(
    pillWidth: Dp,
    pillHeight: Dp,
    pillCornerRadius: Dp,
    satellitePresence: Float,
    satelliteDiameter: Dp,
    satelliteGap: Dp,
    glowColor: Color,
    glowIntensity: Float,
    modifier: Modifier = Modifier,
    satelliteStretchPx: Float = 0f,
    neckHandleBoost: Float = 1f,
    dripAmount: Float = 0f,
    dripPhase: Float = 0f,
    maxDripDrop: Dp = 14.dp,
    fillColor: Color = Color(0xFF06080D),
    renderTier: GooeyRenderTier = resolveGooeyRenderTier(),
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val presence = satellitePresence.coerceIn(0f, 1f)
    val clampedDrip = dripAmount.coerceIn(0f, 1f)
    val pillW = with(density) { pillWidth.toPx() }
    val pillH = with(density) { pillHeight.toPx() }
    val pillR = with(density) { pillCornerRadius.toPx() }.coerceAtMost(minOf(pillW, pillH) / 2f)
    val satD = with(density) { satelliteDiameter.toPx() }
    val satR = (satD / 2f) * presence
    val gapPx = with(density) { satelliteGap.toPx() }
    val padPx = with(density) { 16.dp.toPx() }
    val dripMaxPx = with(density) { maxDripDrop.toPx() }

    Box(modifier = modifier) {
        when (renderTier) {
            GooeyRenderTier.AGSL_SDF -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    AgslGooeyBackground(
                        pillW = pillW,
                        pillH = pillH,
                        pillR = pillR,
                        satD = satD,
                        satR = satR,
                        satPresence = presence,
                        satStretchPx = satelliteStretchPx,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        fillColor = fillColor,
                        glowColor = glowColor,
                        glowIntensity = glowIntensity,
                    )
                } else {
                    CanvasMetaballBackground(
                        pillW = pillW,
                        pillH = pillH,
                        pillR = pillR,
                        satD = satD,
                        satR = satR,
                        satPresence = presence,
                        satStretchPx = satelliteStretchPx,
                        neckHandleBoost = neckHandleBoost,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        fillColor = fillColor,
                        glowColor = glowColor,
                        glowIntensity = glowIntensity,
                    )
                }
            }

            GooeyRenderTier.RENDER_EFFECT_BLUR -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectGooeyBackground(
                        pillW = pillW,
                        pillH = pillH,
                        pillR = pillR,
                        satD = satD,
                        satR = satR,
                        satPresence = presence,
                        satStretchPx = satelliteStretchPx,
                        gapPx = gapPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        fillColor = fillColor,
                        glowColor = glowColor,
                        glowIntensity = glowIntensity,
                    )
                } else {
                    CanvasMetaballBackground(
                        pillW = pillW,
                        pillH = pillH,
                        pillR = pillR,
                        satD = satD,
                        satR = satR,
                        satPresence = presence,
                        satStretchPx = satelliteStretchPx,
                        neckHandleBoost = neckHandleBoost,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        fillColor = fillColor,
                        glowColor = glowColor,
                        glowIntensity = glowIntensity,
                    )
                }
            }

            GooeyRenderTier.CANVAS_METABALL_NECK -> {
                CanvasMetaballBackground(
                    pillW = pillW,
                    pillH = pillH,
                    pillR = pillR,
                    satD = satD,
                    satR = satR,
                    satPresence = presence,
                    satStretchPx = satelliteStretchPx,
                    neckHandleBoost = neckHandleBoost,
                    gapPx = gapPx,
                    padPx = padPx,
                    dripAmount = clampedDrip,
                    dripPhase = dripPhase,
                    dripMaxPx = dripMaxPx,
                    fillColor = fillColor,
                    glowColor = glowColor,
                    glowIntensity = glowIntensity,
                )
            }
        }

        content()
    }
}

private data class IslandBlobLayout(
    val pillCenterX: Float,
    val pillCenterY: Float,
    val satCenterX: Float,
    val satCenterY: Float,
)

private fun computeBlobLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    pillW: Float,
    satD: Float,
    satR: Float,
    satPresence: Float,
    gapPx: Float,
): IslandBlobLayout {
    val satShift = (satD + gapPx) * satPresence
    val pillCenterX = (canvasWidth + satShift) / 2f
    val pillCenterY = canvasHeight / 2f
    val pillLeftEdge = pillCenterX - pillW / 2f
    val satCenterX = pillLeftEdge - gapPx * satPresence - satR
    val satCenterY = pillCenterY
    return IslandBlobLayout(
        pillCenterX = pillCenterX,
        pillCenterY = pillCenterY,
        satCenterX = satCenterX,
        satCenterY = satCenterY,
    )
}

private fun computeStretchedSatTip(layout: IslandBlobLayout, stretchPx: Float): Offset {
    val dx = layout.pillCenterX - layout.satCenterX
    val dy = layout.pillCenterY - layout.satCenterY
    val dist = hypot(dx, dy).coerceAtLeast(0.001f)
    val clamped = stretchPx.coerceIn(0f, dist * 0.6f)
    return Offset(
        x = layout.satCenterX + (dx / dist) * clamped,
        y = layout.satCenterY + (dy / dist) * clamped,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslGooeyBackground(
    pillW: Float,
    pillH: Float,
    pillR: Float,
    satD: Float,
    satR: Float,
    satPresence: Float,
    satStretchPx: Float,
    gapPx: Float,
    padPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    val shader = remember { AgslSdfShader.create() }
    val shaderBrush = remember(shader) { ShaderBrush(shader) }
    val smoothK = (gapPx * 1.45f).coerceAtLeast(padPx * 0.75f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val layout = computeBlobLayout(
            canvasWidth = size.width,
            canvasHeight = size.height,
            pillW = pillW,
            satD = satD,
            satR = satR,
            satPresence = satPresence,
            gapPx = gapPx,
        )

        AgslSdfShader.updateUniforms(
            shader = shader,
            pillCenterX = layout.pillCenterX,
            pillCenterY = layout.pillCenterY,
            pillHalfWidth = pillW / 2f,
            pillHalfHeight = pillH / 2f,
            pillRadius = pillR,
            satCenterX = layout.satCenterX,
            satCenterY = layout.satCenterY,
            satRadius = satR,
            satPresence = satPresence,
            satStretchPx = satStretchPx,
            smoothK = smoothK,
            dripAmount = dripAmount,
            dripPhase = dripPhase,
            dripMaxPx = dripMaxPx,
            glowIntensity = glowIntensity,
            fillColor = fillColor,
            glowColor = glowColor,
        )

        drawRect(brush = shaderBrush)
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun RenderEffectGooeyBackground(
    pillW: Float,
    pillH: Float,
    pillR: Float,
    satD: Float,
    satR: Float,
    satPresence: Float,
    satStretchPx: Float,
    gapPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    val blurRadius = (gapPx * 0.85f).coerceIn(10f, 36f)
    val gooeyEffect = remember(blurRadius) {
        val blur = RenderEffect.createBlurEffect(
            blurRadius,
            blurRadius,
            Shader.TileMode.DECAL
        )
        val alphaThresholdMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 20f, -9f * 255f
            )
        )
        val threshold = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(alphaThresholdMatrix)
        )
        RenderEffect.createChainEffect(threshold, blur).asComposeRenderEffect()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    renderEffect = gooeyEffect
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val layout = computeBlobLayout(
                canvasWidth = size.width,
                canvasHeight = size.height,
                pillW = pillW,
                satD = satD,
                satR = satR,
                satPresence = satPresence,
                gapPx = gapPx,
            )

            drawRoundRect(
                color = fillColor,
                topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillR, pillR),
            )

            // Bottom liquify drips fused organically through the blur + alpha threshold pass
            val lobes = computeBottomDripLobes(
                pillCenterX = layout.pillCenterX,
                pillHalfWidth = pillW / 2f,
                pillBottomY = layout.pillCenterY + pillH / 2f,
                dripAmount = dripAmount,
                dripPhase = dripPhase,
                maxDropPx = dripMaxPx,
            )
            for (lobe in lobes) {
                drawLine(
                    color = fillColor,
                    start = Offset(lobe.centerX, lobe.bottomY - lobe.radiusPx * 0.45f),
                    end = Offset(lobe.centerX, lobe.bottomY + lobe.dropLengthPx),
                    strokeWidth = lobe.radiusPx * 2f,
                    cap = StrokeCap.Round,
                )
            }

            if (satPresence > 0.02f && satR > 1f) {
                if (satStretchPx > 0.5f) {
                    val tip = computeStretchedSatTip(layout, satStretchPx)
                    drawLine(
                        color = fillColor,
                        start = Offset(layout.satCenterX, layout.satCenterY),
                        end = tip,
                        strokeWidth = satR * 2f,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawCircle(
                        color = fillColor,
                        radius = satR,
                        center = Offset(layout.satCenterX, layout.satCenterY),
                    )
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val layout = computeBlobLayout(
                canvasWidth = size.width,
                canvasHeight = size.height,
                pillW = pillW,
                satD = satD,
                satR = satR,
                satPresence = satPresence,
                gapPx = gapPx,
            )
            val rimColor = glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f))
            drawRoundRect(
                color = rimColor,
                topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillR, pillR),
                style = Stroke(width = 1.5f),
            )
            if (satPresence > 0.02f && satR > 1f) {
                drawCircle(
                    color = rimColor,
                    radius = satR,
                    center = Offset(layout.satCenterX, layout.satCenterY),
                    style = Stroke(width = 1.5f),
                )
            }
        }
    }
}

@Composable
private fun CanvasMetaballBackground(
    pillW: Float,
    pillH: Float,
    pillR: Float,
    satD: Float,
    satR: Float,
    satPresence: Float,
    satStretchPx: Float,
    neckHandleBoost: Float,
    gapPx: Float,
    padPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val layout = computeBlobLayout(
            canvasWidth = size.width,
            canvasHeight = size.height,
            pillW = pillW,
            satD = satD,
            satR = satR,
            satPresence = satPresence,
            gapPx = gapPx,
        )

        val capRadius = minOf(pillH / 2f, pillR)
        val leftCapCenter = PointF2D(
            x = layout.pillCenterX - pillW / 2f + capRadius,
            y = layout.pillCenterY,
        )
        val satCenter = PointF2D(
            x = layout.satCenterX,
            y = layout.satCenterY,
        )

        val neck = if (satPresence > 0.05f && satR > 1f) {
            stretchedMetaballNeck(
                pillCapCenter = leftCapCenter,
                pillCapRadius = capRadius,
                satCenter = satCenter,
                satRadius = satR,
                stretchPx = satStretchPx,
                neckHandleBoost = neckHandleBoost,
                maxDistance = (capRadius + satR) * 2.4f + padPx,
            )
        } else {
            null
        }

        val haloAlpha = (0.28f * glowIntensity).coerceIn(0f, 0.45f)
        val haloColor = glowColor.copy(alpha = haloAlpha)
        drawRoundRect(
            color = haloColor,
            topLeft = Offset(layout.pillCenterX - pillW / 2f - 2f, layout.pillCenterY - pillH / 2f - 2f),
            size = Size(pillW + 4f, pillH + 4f),
            cornerRadius = CornerRadius(pillR + 2f, pillR + 2f),
            style = Stroke(width = 4f),
        )

        // Bottom liquify drip waves via cubic Bezier curves on API 26–30
        val lobes = computeBottomDripLobes(
            pillCenterX = layout.pillCenterX,
            pillHalfWidth = pillW / 2f,
            pillBottomY = layout.pillCenterY + pillH / 2f,
            dripAmount = dripAmount,
            dripPhase = dripPhase,
            maxDropPx = dripMaxPx,
        )
        for (lobe in lobes) {
            val dripPath = buildLiquifyDripPath(lobe)
            drawPath(path = dripPath, color = fillColor)
            drawPath(
                path = dripPath,
                color = glowColor.copy(alpha = (0.35f * glowIntensity * dripAmount).coerceIn(0f, 0.5f)),
                style = Stroke(width = 1.25f),
            )
        }

        if (neck != null) {
            drawPath(
                path = neck.toComposePath(),
                color = fillColor,
            )
        }

        drawRoundRect(
            color = fillColor,
            topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillR, pillR),
        )

        if (satPresence > 0.02f && satR > 1f) {
            if (satStretchPx > 0.5f) {
                val tip = computeStretchedSatTip(layout, satStretchPx)
                drawLine(
                    color = fillColor,
                    start = Offset(layout.satCenterX, layout.satCenterY),
                    end = tip,
                    strokeWidth = satR * 2f,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(
                    color = fillColor,
                    radius = satR,
                    center = Offset(layout.satCenterX, layout.satCenterY),
                )
            }
            drawCircle(
                color = glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f)),
                radius = satR,
                center = Offset(layout.satCenterX, layout.satCenterY),
                style = Stroke(width = 1.5f),
            )
        }

        drawRoundRect(
            color = glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f)),
            topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillR, pillR),
            style = Stroke(width = 1.5f),
        )
    }
}