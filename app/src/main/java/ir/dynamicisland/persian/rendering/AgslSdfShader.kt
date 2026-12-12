package ir.dynamicisland.persian.rendering

/*
 * Apple-spec Android 13+ (API 33+) AGSL SDF surface shader:
 * - Zero drips, zero neon blur, zero square corner clipping
 * - Default mode: Pure matte black opaque (#000000) rounded capsule/card with crisp
 *   subtle accent key line and gentle smooth ambient drop shadow
 * - Glass mode: Translucent frosted smoked glass with optical refraction sheen,
 *   soft top inner highlight, subtle 1px/1dp light border, and gentle drop shadow
 */

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color

object AgslSdfShader {

    const val SOURCE: String = """
        uniform float2 uPillCenter;
        uniform float2 uPillHalfSize;
        uniform float uPillRadius;
        uniform float uBorderWidthPx;
        uniform float uKeyLineIntensity;
        uniform float uGlassMode;
        uniform float4 uFillColor;
        uniform float4 uAccentColor;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float safeR = min(r, min(b.x, b.y));
            float2 q = abs(p) - b + float2(safeR, safeR);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - safeR;
        }

        half4 main(float2 fragCoord) {
            float2 rel = fragCoord - uPillCenter;
            float d = sdRoundedBox(rel, uPillHalfSize, uPillRadius);

            // Soft downward-offset ambient drop shadow that vanishes well inside canvas padding
            float2 shadowRel = rel - float2(0.0, uBorderWidthPx * 2.2);
            float dShadow = sdRoundedBox(shadowRel, uPillHalfSize, uPillRadius);
            float shadowAlpha = 0.0;
            if (d > 0.0) {
                float falloff = exp(-max(dShadow, 0.0) * 0.145);
                float edgeMask = 1.0 - smoothstep(10.0, 26.0, max(dShadow, 0.0));
                shadowAlpha = falloff * edgeMask * mix(0.28, 0.22, uGlassMode);
            }

            // Crisp anti-aliased shape coverage
            float shapeMask = 1.0 - smoothstep(-0.65, 0.65, d);
            float glass = clamp(uGlassMode, 0.0, 1.0);
            float keyStrength = clamp(uKeyLineIntensity, 0.0, 1.0);
            float bw = max(uBorderWidthPx, 1.0);

            // Vertical normalized coordinate inside the island (0 = top, 1 = bottom)
            float height = max(uPillHalfSize.y * 2.0, 1.0);
            float yFrac = clamp((rel.y + uPillHalfSize.y) / height, 0.0, 1.0);
            float xFrac = clamp((rel.x + uPillHalfSize.x) / max(uPillHalfSize.x * 2.0, 1.0), 0.0, 1.0);

            // Inner hairline ring strictly inside the rounded edge (no outer neon bleed)
            float innerDist = -d;
            float borderBand = shapeMask * (1.0 - smoothstep(bw * 0.65, bw * 1.45, innerDist));

            float3 rgb;
            float bodyAlpha;

            if (glass < 0.5) {
                // Default Apple matte black opaque (#000000) with subtle accent key line
                rgb = uFillColor.rgb;
                float subtleWhite = 0.085 * (1.0 - 0.35 * yFrac);
                float accentRim = (0.14 + 0.34 * keyStrength) * uAccentColor.a;
                float3 keyColor = mix(float3(1.0), uAccentColor.rgb, clamp(accentRim / max(accentRim + subtleWhite, 0.001), 0.0, 1.0));
                float keyMix = clamp((subtleWhite + accentRim) * borderBand, 0.0, 0.62);
                rgb = mix(rgb, keyColor, keyMix);
                bodyAlpha = shapeMask;
            } else {
                // Real frosted translucent glass: clearly shows wallpaper behind while keeping white text crisp
                float3 baseGlass = mix(float3(0.11, 0.14, 0.19), float3(0.06, 0.08, 0.12), yFrac);

                // Subtle diagonal optical refraction & top specular sheen
                float sheenCoord = xFrac * 0.65 + yFrac * 0.35;
                float opticalRefract = exp(-pow((sheenCoord - 0.28) * 3.8, 2.0)) * 0.10;
                float topInnerHighlight = pow(1.0 - yFrac, 3.0) * 0.18 * (1.0 - smoothstep(0.0, height * 0.34, innerDist));
                float fresnelTint = exp(-max(innerDist, 0.0) * 0.075) * 0.12 * keyStrength;

                rgb = baseGlass;
                rgb = mix(rgb, uAccentColor.rgb, clamp(fresnelTint, 0.0, 0.18));
                rgb = mix(rgb, float3(0.95, 0.97, 1.0), clamp(opticalRefract + topInnerHighlight, 0.0, 0.32));

                // Crisp 1px/1dp light glass border brighter at top, softer at bottom
                float borderLight = mix(0.56, 0.18, yFrac) * borderBand;
                rgb = mix(rgb, float3(0.97, 0.98, 1.0), clamp(borderLight, 0.0, 0.72));

                // Translucent body alpha (~0.52-0.58) so underlying wallpaper/app content shines through
                float frostAlpha = mix(0.54, 0.60, yFrac) + borderLight * 0.32 + topInnerHighlight * 0.15;
                bodyAlpha = shapeMask * clamp(frostAlpha, 0.48, 0.86);
            }

            // Single-pass premultiplied alpha composition of body over soft drop shadow
            float invBody = 1.0 - bodyAlpha;
            float outAlpha = clamp(bodyAlpha + shadowAlpha * invBody, 0.0, 1.0);
            float3 premulRgb = rgb * bodyAlpha; // shadow color is pure black (0,0,0)

            return half4(half3(premulRgb), half(outAlpha));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createOrNull(): RuntimeShader? = runCatching { RuntimeShader(SOURCE) }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun updateUniforms(
        shader: RuntimeShader,
        pillCenterX: Float,
        pillCenterY: Float,
        pillHalfWidth: Float,
        pillHalfHeight: Float,
        pillRadius: Float,
        borderWidthPx: Float,
        keyLineIntensity: Float,
        glassMode: Boolean,
        fillColor: Color,
        accentColor: Color,
    ) {
        shader.setFloatUniform("uPillCenter", pillCenterX, pillCenterY)
        shader.setFloatUniform("uPillHalfSize", pillHalfWidth, pillHalfHeight)
        shader.setFloatUniform("uPillRadius", pillRadius)
        shader.setFloatUniform("uBorderWidthPx", borderWidthPx)
        shader.setFloatUniform("uKeyLineIntensity", keyLineIntensity.coerceIn(0f, 1f))
        shader.setFloatUniform("uGlassMode", if (glassMode) 1f else 0f)
        shader.setFloatUniform(
            "uFillColor",
            fillColor.red,
            fillColor.green,
            fillColor.blue,
            fillColor.alpha,
        )
        shader.setFloatUniform(
            "uAccentColor",
            accentColor.red,
            accentColor.green,
            accentColor.blue,
            accentColor.alpha,
        )
    }
}
