package ir.dynamicisland.persian.rendering

/*
 * Apple-spec Dynamic Island surface renderer across all Android API levels:
 * - Default mode: Pure matte black opaque (#000000) with crisp smooth rounded corners,
 *   subtle accent key line, and gentle unclipped ambient drop shadow
 * - Optional Glass mode: Translucent frosted glass showing wallpaper/app content behind,
 *   using AGSL glass shader (API 33+), RenderEffect frosted blur (API 31–32), and smooth
 *   Canvas frosted gradient (API 26–30), with a thin 1dp light border and soft inner highlight
 * - Zero gooey drips, zero neon halos, zero square/clipped corners
 */

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object IslandSurfacePadding {
    val TOP: Dp = 6.dp
    val BOTTOM: Dp = 18.dp
    val HORIZONTAL: Dp = 14.dp
}

/**
 * Renders one cohesive Apple-spec rounded island surface (pill, minimal bubble,
 * detached satellite, or expanded card) with guaranteed smooth unclipped corners.
 */
@Composable
fun AppleIslandShapeSurface(
    width: Dp,
    height: Dp,
    cornerRadius: Dp,
    accentColor: Color,
    keyLineIntensity: Float,
    glassMode: Boolean,
    modifier: Modifier = Modifier,
    renderTier: GooeyRenderTier = resolveGooeyRenderTier(),
    content: @Composable BoxScope.() -> Unit,
) {
    val safeCorner = cornerRadius.coerceAtMost(minOf(width, height) / 2f)
    val shape = RoundedCornerShape(safeCorner)
    val outerWidth = width + IslandSurfacePadding.HORIZONTAL * 2
    val outerHeight = height + IslandSurfacePadding.TOP + IslandSurfacePadding.BOTTOM

    Box(
        modifier = modifier
            .width(outerWidth)
            .height(outerHeight),
        contentAlignment = Alignment.TopCenter,
    ) {
        when {
            renderTier == GooeyRenderTier.AGSL_SDF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                AgslAppleSurfaceBackground(
                    width = width,
                    height = height,
                    cornerRadius = safeCorner,
                    accentColor = accentColor,
                    keyLineIntensity = keyLineIntensity,
                    glassMode = glassMode,
                )
            }

            renderTier == GooeyRenderTier.RENDER_EFFECT_BLUR && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                RenderEffectAppleSurfaceBackground(
                    width = width,
                    height = height,
                    cornerRadius = safeCorner,
                    shape = shape,
                    accentColor = accentColor,
                    keyLineIntensity = keyLineIntensity,
                    glassMode = glassMode,
                )
            }

            else -> {
                CanvasAppleSurfaceBackground(
                    width = width,
                    height = height,
                    cornerRadius = safeCorner,
                    shape = shape,
                    accentColor = accentColor,
                    keyLineIntensity = keyLineIntensity,
                    glassMode = glassMode,
                )
            }
        }

        // Foreground content strictly clipped to the exact smooth rounded corner radius
        Box(
            modifier = Modifier
                .padding(top = IslandSurfacePadding.TOP)
                .width(width)
                .height(height)
                .clip(shape),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslAppleSurfaceBackground(
    width: Dp,
    height: Dp,
    cornerRadius: Dp,
    accentColor: Color,
    keyLineIntensity: Float,
    glassMode: Boolean,
) {
    val shader = remember { AgslSdfShader.createOrNull() }
    if (shader == null) {
        CanvasAppleSurfaceBackground(
            width = width,
            height = height,
            cornerRadius = cornerRadius,
            shape = RoundedCornerShape(cornerRadius),
            accentColor = accentColor,
            keyLineIntensity = keyLineIntensity,
            glassMode = glassMode,
        )
        return
    }

    val density = LocalDensity.current
    val shaderBrush = remember(shader) { ShaderBrush(shader) }
    val widthPx = with(density) { width.toPx() }
    val heightPx = with(density) { height.toPx() }
    val radiusPx = with(density) { cornerRadius.toPx() }.coerceAtMost(minOf(widthPx, heightPx) / 2f)
    val topPadPx = with(density) { IslandSurfacePadding.TOP.toPx() }
    val borderPx = with(density) { 1.dp.toPx() }.coerceAtLeast(1f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        AgslSdfShader.updateUniforms(
            shader = shader,
            pillCenterX = size.width / 2f,
            pillCenterY = topPadPx + heightPx / 2f,
            pillHalfWidth = widthPx / 2f,
            pillHalfHeight = heightPx / 2f,
            pillRadius = radiusPx,
            borderWidthPx = borderPx,
            keyLineIntensity = keyLineIntensity,
            glassMode = glassMode,
            fillColor = Color.Black,
            accentColor = accentColor,
        )
        drawRect(brush = shaderBrush)
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun RenderEffectAppleSurfaceBackground(
    width: Dp,
    height: Dp,
    cornerRadius: Dp,
    shape: RoundedCornerShape,
    accentColor: Color,
    keyLineIntensity: Float,
    glassMode: Boolean,
) {
    val frostBlur = remember {
        RenderEffect.createBlurEffect(22f, 22f, Shader.TileMode.CLAMP).asComposeRenderEffect()
    }
    val keyAlpha = (0.14f + 0.34f * keyLineIntensity.coerceIn(0f, 1f)).coerceIn(0.12f, 0.50f)

    Box(
        modifier = Modifier
            .padding(top = IslandSurfacePadding.TOP)
            .width(width)
            .height(height)
            .shadow(
                elevation = if (glassMode) 10.dp else 12.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(shape)
    ) {
        if (glassMode) {
            // Blurred frosted interior layer clipped strictly to the rounded shape
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        renderEffect = frostBlur
                    }
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x941C2536),
                            Color(0x9A101622),
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.16f * keyLineIntensity.coerceIn(0f, 1f)),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.18f),
                        radius = maxOf(size.width, size.height) * 0.72f,
                    )
                )
            }

            // Soft top inner specular highlight
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.18f),
                            0.35f to Color.White.copy(alpha = 0.04f),
                            1.0f to Color.Transparent,
                        )
                    )
            )

            // Crisp 1dp light frosted border
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.54f),
                                Color.White.copy(alpha = 0.16f),
                            )
                        ),
                        shape = shape,
                    )
            )
        } else {
            // Default Apple matte black opaque with refined subtle accent key line
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black, shape)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = keyAlpha),
                                accentColor.copy(alpha = keyAlpha * 0.55f),
                            )
                        ),
                        shape = shape,
                    )
            )
        }
    }
}

@Composable
private fun CanvasAppleSurfaceBackground(
    width: Dp,
    height: Dp,
    cornerRadius: Dp,
    shape: RoundedCornerShape,
    accentColor: Color,
    keyLineIntensity: Float,
    glassMode: Boolean,
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val strokePx = with(density) { 1.dp.toPx() }.coerceAtLeast(1f)
    val keyAlpha = (0.14f + 0.34f * keyLineIntensity.coerceIn(0f, 1f)).coerceIn(0.12f, 0.50f)

    Box(
        modifier = Modifier
            .padding(top = IslandSurfacePadding.TOP)
            .width(width)
            .height(height)
            .shadow(
                elevation = if (glassMode) 10.dp else 12.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cr = CornerRadius(radiusPx, radiusPx)
            if (glassMode) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x901C2536),
                            Color(0x98101622),
                        )
                    ),
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.19f),
                        0.38f to Color.Transparent,
                    ),
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.52f),
                            Color.White.copy(alpha = 0.16f),
                        )
                    ),
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                    ),
                    style = Stroke(width = strokePx),
                )
            } else {
                drawRoundRect(
                    color = Color.Black,
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = keyAlpha),
                            accentColor.copy(alpha = keyAlpha * 0.55f),
                        )
                    ),
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                    ),
                    style = Stroke(width = strokePx),
                )
            }
        }
    }
}

/** Compatibility wrapper: v1.3 call sites use the old name/signature. */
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
    satelliteOnLeft: Boolean,
    glassMode: Boolean,
    renderTier: GooeyRenderTier = resolveGooeyRenderTier(),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    AppleIslandShapeSurface(
        width = pillWidth,
        height = pillHeight,
        cornerRadius = pillCornerRadius,
        accentColor = glowColor,
        keyLineIntensity = glowIntensity,
        glassMode = glassMode,
        modifier = modifier,
        renderTier = renderTier,
        content = content,
    )
}
