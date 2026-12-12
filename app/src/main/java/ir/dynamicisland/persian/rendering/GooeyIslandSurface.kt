package ir.dynamicisland.persian.rendering

/*
 * Three-layer Gooey rendering surface with direction-aware satellite placement
 * (never overlaps pill text in LTR or RTL), smooth rounded corners, transient
 * pull-down drips, and selectable translucent Glass mode.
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
import androidx.compose.ui.graphics.Brush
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
    satelliteOnLeft: Boolean = false,
    satelliteStretchPx: Float = 0f,
    neckHandleBoost: Float = 1f,
    dripAmount: Float = 0f,
    dripPhase: Float = 0f,
    maxDripDrop: Dp = 10.dp,
    glassMode: Boolean = false,
    fillColor: Color = if (glassMode) Color(0x9E121B2E) else Color(0xFF06080D),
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
                        satOnLeft = satelliteOnLeft,
                        satStretchPx = satelliteStretchPx,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        glassMode = glassMode,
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
                        satOnLeft = satelliteOnLeft,
                        satStretchPx = satelliteStretchPx,
                        neckHandleBoost = neckHandleBoost,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        glassMode = glassMode,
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
                        satOnLeft = satelliteOnLeft,
                        satStretchPx = satelliteStretchPx,
                        gapPx = gapPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        glassMode = glassMode,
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
                        satOnLeft = satelliteOnLeft,
                        satStretchPx = satelliteStretchPx,
                        neckHandleBoost = neckHandleBoost,
                        gapPx = gapPx,
                        padPx = padPx,
                        dripAmount = clampedDrip,
                        dripPhase = dripPhase,
                        dripMaxPx = dripMaxPx,
                        glassMode = glassMode,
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
                    satOnLeft = satelliteOnLeft,
                    satStretchPx = satelliteStretchPx,
                    neckHandleBoost = neckHandleBoost,
                    gapPx = gapPx,
                    padPx = padPx,
                    dripAmount = clampedDrip,
                    dripPhase = dripPhase,
                    dripMaxPx = dripMaxPx,
                    glassMode = glassMode,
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
    satOnLeft: Boolean,
    gapPx: Float,
): IslandBlobLayout {
    val satShift = (satD + gapPx) * satPresence
    val pillCenterY = canvasHeight / 2f
    return if (satOnLeft) {
        // RTL: Row puts pill on the right (Start) and satellite on the left (End)
        val pillCenterX = (canvasWidth + satShift) / 2f
        val pillLeftEdge = pillCenterX - pillW / 2f
        val satCenterX = pillLeftEdge - gapPx * satPresence - satR
        IslandBlobLayout(
            pillCenterX = pillCenterX,
            pillCenterY = pillCenterY,
            satCenterX = satCenterX,
            satCenterY = pillCenterY,
        )
    } else {
        // LTR: Row puts pill on the left (Start) and satellite on the right (End)
        val pillCenterX = (canvasWidth - satShift) / 2f
        val pillRightEdge = pillCenterX + pillW / 2f
        val satCenterX = pillRightEdge + gapPx * satPresence + satR
        IslandBlobLayout(
            pillCenterX = pillCenterX,
            pillCenterY = pillCenterY,
            satCenterX = satCenterX,
            satCenterY = pillCenterY,
        )
    }
}

private fun computeStretchedSatTip(layout: IslandBlobLayout, stretchPx: Float): Offset {
    val dx = layout.pillCenterX - layout.satCenterX
    val dy = layout.pillCenterY - layout.satCenterY
    val dist = hypot(dx, dy).coerceAtLeast(0.001f)
    val clamped = stretchPx.coerceIn(0f, dist * 0.55f)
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
    satOnLeft: Boolean,
    satStretchPx: Float,
    gapPx: Float,
    padPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    glassMode: Boolean,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    val shader = remember { AgslSdfShader.create() }
    val shaderBrush = remember(shader) { ShaderBrush(shader) }
    val smoothK = (gapPx * 1.15f).coerceAtLeast(padPx * 0.55f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val layout = computeBlobLayout(
            canvasWidth = size.width,
            canvasHeight = size.height,
            pillW = pillW,
            satD = satD,
            satR = satR,
            satPresence = satPresence,
            satOnLeft = satOnLeft,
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
            glassMode = glassMode,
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
    satOnLeft: Boolean,
    satStretchPx: Float,
    gapPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    glassMode: Boolean,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    val useGooeyChain = satPresence > 0.02f || dripAmount > 0.02f
    val blurRadius = (gapPx * 0.72f).coerceIn(8f, 24f)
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

    val solidBodyColor = fillColor.copy(alpha = 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (glassMode) 0.64f else 1f
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (useGooeyChain) {
                            renderEffect = gooeyEffect
                            compositingStrategy = CompositingStrategy.Offscreen
                        } else {
                            renderEffect = null
                        }
                    }
            ) {
                val layout = computeBlobLayout(
                    canvasWidth = size.width,
                    canvasHeight = size.height,
                    pillW = pillW,
                    satD = satD,
                    satR = satR,
                    satPresence = satPresence,
                    satOnLeft = satOnLeft,
                    gapPx = gapPx,
                )

                drawRoundRect(
                    color = solidBodyColor,
                    topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                )

                if (dripAmount > 0.02f) {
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
                            color = solidBodyColor,
                            start = Offset(lobe.centerX, lobe.bottomY - lobe.radiusPx * 0.45f),
                            end = Offset(lobe.centerX, lobe.bottomY + lobe.dropLengthPx),
                            strokeWidth = lobe.radiusPx * 2f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                if (satPresence > 0.02f && satR > 1f) {
                    if (satStretchPx > 0.5f) {
                        val tip = computeStretchedSatTip(layout, satStretchPx)
                        drawLine(
                            color = solidBodyColor,
                            start = Offset(layout.satCenterX, layout.satCenterY),
                            end = tip,
                            strokeWidth = satR * 2f,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        drawCircle(
                            color = solidBodyColor,
                            radius = satR,
                            center = Offset(layout.satCenterX, layout.satCenterY),
                        )
                    }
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
                satOnLeft = satOnLeft,
                gapPx = gapPx,
            )
            val topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f)
            if (glassMode) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                        startY = topLeft.y,
                        endY = topLeft.y + pillH * 0.55f,
                    ),
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.46f),
                            glowColor.copy(alpha = (0.35f * glowIntensity).coerceIn(0.12f, 0.55f)),
                        ),
                        startY = topLeft.y,
                        endY = topLeft.y + pillH,
                    ),
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                    style = Stroke(width = 1.75f),
                )
            } else {
                val rimColor = glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f))
                drawRoundRect(
                    color = rimColor,
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                    style = Stroke(width = 1.5f),
                )
            }
            if (satPresence > 0.02f && satR > 1f) {
                val satRim = if (glassMode) {
                    Color.White.copy(alpha = 0.42f)
                } else {
                    glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f))
                }
                drawCircle(
                    color = satRim,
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
    satOnLeft: Boolean,
    satStretchPx: Float,
    neckHandleBoost: Float,
    gapPx: Float,
    padPx: Float,
    dripAmount: Float,
    dripPhase: Float,
    dripMaxPx: Float,
    glassMode: Boolean,
    fillColor: Color,
    glowColor: Color,
    glowIntensity: Float,
) {
    val solidBodyColor = fillColor.copy(alpha = 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Unified offscreen silhouette pass so Glass translucency has zero internal seams
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = if (glassMode) 0.64f else 1f
                }
        ) {
            val layout = computeBlobLayout(
                canvasWidth = size.width,
                canvasHeight = size.height,
                pillW = pillW,
                satD = satD,
                satR = satR,
                satPresence = satPresence,
                satOnLeft = satOnLeft,
                gapPx = gapPx,
            )

            val capRadius = minOf(pillH / 2f, pillR)
            val pillCapCenter = PointF2D(
                x = if (satOnLeft) {
                    layout.pillCenterX - pillW / 2f + capRadius
                } else {
                    layout.pillCenterX + pillW / 2f - capRadius
                },
                y = layout.pillCenterY,
            )
            val satCenter = PointF2D(
                x = layout.satCenterX,
                y = layout.satCenterY,
            )

            val neck = if (satPresence > 0.05f && satR > 1f) {
                stretchedMetaballNeck(
                    pillCapCenter = pillCapCenter,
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

            if (dripAmount > 0.02f) {
                val lobes = computeBottomDripLobes(
                    pillCenterX = layout.pillCenterX,
                    pillHalfWidth = pillW / 2f,
                    pillBottomY = layout.pillCenterY + pillH / 2f,
                    dripAmount = dripAmount,
                    dripPhase = dripPhase,
                    maxDropPx = dripMaxPx,
                )
                for (lobe in lobes) {
                    drawPath(path = buildLiquifyDripPath(lobe), color = solidBodyColor)
                }
            }

            if (neck != null) {
                drawPath(path = neck.toComposePath(), color = solidBodyColor)
            }

            drawRoundRect(
                color = solidBodyColor,
                topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillR, pillR),
            )

            if (satPresence > 0.02f && satR > 1f) {
                if (satStretchPx > 0.5f) {
                    val tip = computeStretchedSatTip(layout, satStretchPx)
                    drawLine(
                        color = solidBodyColor,
                        start = Offset(layout.satCenterX, layout.satCenterY),
                        end = tip,
                        strokeWidth = satR * 2f,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawCircle(
                        color = solidBodyColor,
                        radius = satR,
                        center = Offset(layout.satCenterX, layout.satCenterY),
                    )
                }
            }
        }

        // Clean rim, outer halo & glass specular sheen pass (no broken double-stroked drips)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val layout = computeBlobLayout(
                canvasWidth = size.width,
                canvasHeight = size.height,
                pillW = pillW,
                satD = satD,
                satR = satR,
                satPresence = satPresence,
                satOnLeft = satOnLeft,
                gapPx = gapPx,
            )
            val topLeft = Offset(layout.pillCenterX - pillW / 2f, layout.pillCenterY - pillH / 2f)

            val haloAlpha = (0.28f * glowIntensity).coerceIn(0f, 0.45f)
            drawRoundRect(
                color = glowColor.copy(alpha = haloAlpha),
                topLeft = Offset(topLeft.x - 2f, topLeft.y - 2f),
                size = Size(pillW + 4f, pillH + 4f),
                cornerRadius = CornerRadius(pillR + 2f, pillR + 2f),
                style = Stroke(width = 4f),
            )

            if (glassMode) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        startY = topLeft.y,
                        endY = topLeft.y + pillH * 0.55f,
                    ),
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            glowColor.copy(alpha = (0.35f * glowIntensity).coerceIn(0.14f, 0.55f)),
                        ),
                        startY = topLeft.y,
                        endY = topLeft.y + pillH,
                    ),
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                    style = Stroke(width = 1.75f),
                )
            } else {
                drawRoundRect(
                    color = glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f)),
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillR, pillR),
                    style = Stroke(width = 1.5f),
                )
            }

            if (satPresence > 0.02f && satR > 1f) {
                drawCircle(
                    color = if (glassMode) {
                        Color.White.copy(alpha = 0.44f)
                    } else {
                        glowColor.copy(alpha = (0.45f * glowIntensity).coerceIn(0f, 0.7f))
                    },
                    radius = satR,
                    center = Offset(layout.satCenterX, layout.satCenterY),
                    style = Stroke(width = 1.5f),
                )
            }
        }
    }
}
