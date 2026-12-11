package ir.dynamicisland.persian.rendering

/*
 * Genie funnel gulp distortion and emerge ripple ring shaders & fallback math.
 * Adapted for Android AGSL (API 33+) and Jetpack Compose from the MIT-licensed
 * Genie Island project by rit3zh (https://github.com/rit3zh/genie-island),
 * originally inspired by marmobs's Dynamic Island switcher concept.
 */

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

data class GenieFallbackTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationYFraction: Float,
    val alpha: Float,
)

data class RippleRingGeometry(
    val primaryRadius: Float,
    val secondaryRadius: Float,
    val primaryAlpha: Float,
    val secondaryAlpha: Float,
    val strokeWidthPx: Float,
)

/**
 * Computes graceful scale/translation/alpha fallback parameters when AGSL
 * RuntimeShader is unavailable (Android 8–12 / API 26–32).
 */
fun computeGenieFallbackTransform(progress: Float): GenieFallbackTransform {
    val p = progress.coerceIn(0f, 1f)
    val easeIn = p.pow(1.45f)
    val scaleX = 1f - 0.68f * easeIn
    val scaleY = 1f - 0.84f * p
    val translationYFraction = -0.34f * easeIn
    val alpha = (1f - p.pow(1.8f)).coerceIn(0f, 1f)
    return GenieFallbackTransform(
        scaleX = scaleX,
        scaleY = scaleY,
        translationYFraction = translationYFraction,
        alpha = alpha,
    )
}

/**
 * Computes concentric ripple ring radii and alpha envelope for both Canvas
 * rendering (API 26–32) and deterministic unit verification.
 */
fun computeRippleRingGeometry(
    progress: Float,
    maxRadius: Float,
    baseStrokePx: Float = 8f,
): RippleRingGeometry {
    val p = progress.coerceIn(0f, 1f)
    val safeRadius = maxRadius.coerceAtLeast(1f)
    val easeOut = 1f - (1f - p).pow(2.4f)
    val primaryRadius = safeRadius * (0.16f + 0.84f * easeOut)
    val secondaryRadius = (primaryRadius * 0.78f).coerceAtLeast(1f)
    val envelope = sin(p * PI).toFloat().coerceIn(0f, 1f) * (1f - 0.35f * p)
    val strokeWidthPx = (baseStrokePx * (1f - 0.55f * p)).coerceAtLeast(1.5f)
    return RippleRingGeometry(
        primaryRadius = primaryRadius,
        secondaryRadius = secondaryRadius,
        primaryAlpha = (envelope * 0.72f).coerceIn(0f, 1f),
        secondaryAlpha = (envelope * 0.36f).coerceIn(0f, 1f),
        strokeWidthPx = strokeWidthPx,
    )
}

object GenieFunnelShader {
    const val INPUT_SHADER_UNIFORM: String = "composable"

    const val SOURCE: String = """
        uniform shader composable;
        uniform float2 uResolution;
        uniform float uProgress;
        uniform float uApertureX;
        uniform float uApertureHalfWidth;

        half4 main(float2 fragCoord) {
            float p = clamp(uProgress, 0.0, 1.0);
            if (p <= 0.001) {
                return composable.eval(fragCoord);
            }

            float2 res = max(uResolution, float2(1.0));
            float2 uv = fragCoord / res;

            // Card rises and swallows into the top island aperture (y = 0)
            float slide = pow(max(p, 0.0001), 1.35);
            float bottomEdge = mix(1.0, 0.015, slide);
            if (uv.y < 0.0 || uv.y > bottomEdge) {
                return half4(0.0);
            }

            // S-curve genie funnel profile: neck pinches near top first, bottom follows
            float yNorm = clamp(uv.y / max(bottomEdge, 0.001), 0.0, 1.0);
            float sCurve = yNorm * yNorm * (3.0 - 2.0 * yNorm);
            float pinch = clamp(p * 1.45, 0.0, 1.0);
            float topHalfW = mix(0.5, uApertureHalfWidth * mix(1.0, 0.52, p), pinch);
            float botHalfW = mix(0.5, uApertureHalfWidth * 1.12, pow(max(p, 0.0001), 1.75));
            float halfW = mix(topHalfW, botHalfW, sCurve);

            // Subtle liquid neck wobble mid-gulp
            float wobble = sin(uv.y * 14.0 - p * 12.0) * 0.012 * p * (1.0 - p);
            float centerX = uApertureX + wobble;
            float dx = (uv.x - centerX) / max(halfW, 0.001);
            if (abs(dx) > 1.0) {
                return half4(0.0);
            }

            // Inverse sample coordinates inside the original card
            float srcX = dx * 0.5 + 0.5;
            float srcY = clamp(mix(uv.y, yNorm, 0.65) + slide * 0.35, 0.0, 1.0);
            float2 sampleCoord = clamp(float2(srcX, srcY) * res, float2(0.0), res - float2(1.0));

            // 3-tap vertical motion blur along the gulp trajectory
            float blurOffset = 5.5 * p;
            float4 c0 = float4(composable.eval(sampleCoord));
            float4 c1 = float4(composable.eval(clamp(sampleCoord + float2(0.0, blurOffset), float2(0.0), res - float2(1.0))));
            float4 c2 = float4(composable.eval(clamp(sampleCoord - float2(0.0, blurOffset), float2(0.0), res - float2(1.0))));
            float4 color = c0 * 0.5 + c1 * 0.25 + c2 * 0.25;

            // Smooth anti-aliasing on funnel walls and trailing bottom edge
            float edgeAA = 1.0 - smoothstep(0.93, 1.0, abs(dx));
            float botAA = 1.0 - smoothstep(max(bottomEdge - 0.03, 0.0), bottomEdge, uv.y);
            float fade = clamp((1.0 - pow(max(p, 0.0001), 2.1)) * edgeAA * botAA, 0.0, 1.0);

            return half4(color * fade);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createOrNull(): RuntimeShader? = runCatching { RuntimeShader(SOURCE) }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun updateUniforms(
        shader: RuntimeShader,
        width: Float,
        height: Float,
        progress: Float,
        apertureX: Float,
        apertureHalfWidth: Float,
    ) {
        shader.setFloatUniform("uResolution", width, height)
        shader.setFloatUniform("uProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("uApertureX", apertureX.coerceIn(0.1f, 0.9f))
        shader.setFloatUniform("uApertureHalfWidth", apertureHalfWidth.coerceIn(0.05f, 0.45f))
    }
}

object GenieRippleShader {
    const val SOURCE: String = """
        uniform float2 uCenter;
        uniform float uMaxRadius;
        uniform float uProgress;
        uniform float uThickness;
        uniform float4 uColor;

        half4 main(float2 fragCoord) {
            float p = clamp(uProgress, 0.0, 1.0);
            if (p <= 0.001 || p >= 0.999) {
                return half4(0.0);
            }

            float dist = length(fragCoord - uCenter);
            float easeOut = 1.0 - pow(max(1.0 - p, 0.0001), 2.4);
            float waveRadius = max(uMaxRadius, 1.0) * (0.16 + 0.84 * easeOut);
            float echoRadius = waveRadius * 0.78;

            float thick = max(uThickness * (1.0 - 0.45 * p), 2.0);
            float dMain = (dist - waveRadius) / thick;
            float dEcho = (dist - echoRadius) / (thick * 0.75);

            float mainBand = exp(-(dMain * dMain));
            float echoBand = exp(-(dEcho * dEcho)) * 0.45;
            float envelope = sin(p * 3.14159265) * (1.0 - 0.35 * p);

            float alpha = clamp((mainBand * 0.78 + echoBand) * envelope * uColor.a, 0.0, 1.0);
            float3 premulRgb = uColor.rgb * alpha;
            return half4(half3(premulRgb), half(alpha));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createOrNull(): RuntimeShader? = runCatching { RuntimeShader(SOURCE) }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun updateUniforms(
        shader: RuntimeShader,
        centerX: Float,
        centerY: Float,
        maxRadius: Float,
        progress: Float,
        thicknessPx: Float,
        color: Color,
    ) {
        shader.setFloatUniform("uCenter", centerX, centerY)
        shader.setFloatUniform("uMaxRadius", maxRadius)
        shader.setFloatUniform("uProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("uThickness", thicknessPx)
        shader.setFloatUniform("uColor", color.red, color.green, color.blue, color.alpha)
    }
}

/**
 * Applies the genie funnel gulp warp to a composable:
 * - Android 13+ (API 33+): AGSL RuntimeShader via RenderEffect.createRuntimeShaderEffect.
 * - Android 8–12 (API 26–32): Smooth top-anchored scale/lift/alpha funnel fallback.
 */
@Composable
fun Modifier.genieFunnelEffect(
    progress: Float,
    apertureX: Float = 0.5f,
    apertureHalfWidth: Float = 0.22f,
): Modifier {
    val clamped = progress.coerceIn(0f, 1f)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { GenieFunnelShader.createOrNull() }
        if (shader != null) {
            return this.graphicsLayer {
                if (clamped > 0.001f && size.width > 1f && size.height > 1f) {
                    compositingStrategy = CompositingStrategy.Offscreen
                    GenieFunnelShader.updateUniforms(
                        shader = shader,
                        width = size.width,
                        height = size.height,
                        progress = clamped,
                        apertureX = apertureX,
                        apertureHalfWidth = apertureHalfWidth,
                    )
                    renderEffect = RenderEffect
                        .createRuntimeShaderEffect(shader, GenieFunnelShader.INPUT_SHADER_UNIFORM)
                        .asComposeRenderEffect()
                } else {
                    renderEffect = null
                }
            }
        }
    }

    val fallback = computeGenieFallbackTransform(clamped)
    return this.graphicsLayer {
        transformOrigin = TransformOrigin(apertureX, 0f)
        scaleX = fallback.scaleX
        scaleY = fallback.scaleY
        translationY = size.height * fallback.translationYFraction
        alpha = fallback.alpha
    }
}

/**
 * Draws an expanding shockwave ripple ring when the island emerges or a new
 * live activity arrives, using AGSL on Android 13+ and Canvas strokes below.
 */
@Composable
fun GenieRippleOverlay(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.001f || clamped >= 0.999f) return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { GenieRippleShader.createOrNull() }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            Canvas(modifier = modifier) {
                val maxRadius = (minOf(size.width, size.height) * 0.52f).coerceAtLeast(24f)
                GenieRippleShader.updateUniforms(
                    shader = shader,
                    centerX = size.width / 2f,
                    centerY = size.height / 2f,
                    maxRadius = maxRadius,
                    progress = clamped,
                    thicknessPx = (maxRadius * 0.13f).coerceIn(5f, 18f),
                    color = color,
                )
                drawRect(brush = brush)
            }
            return
        }
    }

    Canvas(modifier = modifier) {
        val maxRadius = (minOf(size.width, size.height) * 0.50f).coerceAtLeast(24f)
        val geom = computeRippleRingGeometry(
            progress = clamped,
            maxRadius = maxRadius,
            baseStrokePx = (maxRadius * 0.09f).coerceIn(4f, 12f),
        )
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = color.copy(alpha = geom.primaryAlpha),
            radius = geom.primaryRadius,
            center = center,
            style = Stroke(width = geom.strokeWidthPx),
        )
        drawCircle(
            color = color.copy(alpha = geom.secondaryAlpha),
            radius = geom.secondaryRadius,
            center = center,
            style = Stroke(width = geom.strokeWidthPx * 0.6f),
        )
    }
}