package ir.dynamicisland.persian.rendering

/*
 * Unified Android 13+ (API 33+) AGSL SDF shader combining:
 * - Rounded island pill/banner SDF
 * - Velocity-stretched satellite drop capsule merged via smooth-min (smin)
 * - Liquified bottom-edge drips along the expanded banner / pull-down stretch
 * - Selectable translucent Glassmorphic surface with specular top sheen & rim
 * - Single-pass premultiplied analytic rim & outer glow
 * Single-shader metaball stretch-drop and liquify bottom-drip math adapted from the
 * MIT-licensed expo-scroll-metaball project by rit3zh (https://github.com/rit3zh/expo-scroll-metaball).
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
        uniform float2 uSatCenter;
        uniform float uSatRadius;
        uniform float uSatPresence;
        uniform float uSatStretchPx;
        uniform float uSmoothK;
        uniform float uDripAmount;
        uniform float uDripPhase;
        uniform float uDripMaxPx;
        uniform float uGlowIntensity;
        uniform float uGlassMode;
        uniform float4 uFillColor;
        uniform float4 uGlowColor;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r, r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        float sdCapsule(float2 p, float2 a, float2 b, float r) {
            float2 pa = p - a;
            float2 ba = b - a;
            float denom = max(dot(ba, ba), 0.0001);
            float h = clamp(dot(pa, ba) / denom, 0.0, 1.0);
            return length(pa - ba * h) - r;
        }

        float smin(float a, float b, float k) {
            float safeK = max(k, 0.001);
            float h = clamp(0.5 + 0.5 * (b - a) / safeK, 0.0, 1.0);
            return mix(b, a, h) - safeK * h * (1.0 - h);
        }

        half4 main(float2 fragCoord) {
            float dPill = sdRoundedBox(fragCoord - uPillCenter, uPillHalfSize, uPillRadius);
            float d = dPill;

            // Stretch-drop satellite capsule melting into the island pill
            float presence = clamp(uSatPresence, 0.0, 1.0);
            if (presence > 0.01 && uSatRadius > 0.5) {
                float2 toPill = uPillCenter - uSatCenter;
                float distToPill = max(length(toPill), 0.001);
                float2 dirToPill = toPill / distToPill;
                float stretch = clamp(uSatStretchPx, 0.0, distToPill * 0.65);
                float2 satTip = uSatCenter + dirToPill * stretch;
                float dSat = sdCapsule(fragCoord, uSatCenter, satTip, uSatRadius);
                float mergeK = max((uSmoothK + stretch * 0.55) * presence, 0.001);
                d = smin(d, dSat, mergeK);
            }

            // Liquify / drip bottom edge on expanded card and pull-down stretch
            float da = clamp(uDripAmount, 0.0, 1.0);
            if (da > 0.01 && uDripMaxPx > 0.5) {
                float bottomY = uPillCenter.y + uPillHalfSize.y;
                float dripK = max(uDripMaxPx * 0.90 * da, 1.0);

                float x0 = uPillCenter.x - uPillHalfSize.x * 0.44;
                float l0 = uDripMaxPx * da * (0.58 + 0.34 * sin(uDripPhase));
                float r0 = max(uDripMaxPx * (0.42 + 0.16 * da) * (0.65 + 0.35 * da), 2.0);
                float d0 = sdCapsule(fragCoord, float2(x0, bottomY - r0 * 0.45), float2(x0, bottomY + l0), r0);

                float x1 = uPillCenter.x;
                float l1 = uDripMaxPx * da * (0.78 + 0.22 * sin(uDripPhase + 1.9));
                float r1 = max(uDripMaxPx * (0.48 + 0.18 * da) * (0.70 + 0.30 * da), 2.0);
                float d1 = sdCapsule(fragCoord, float2(x1, bottomY - r1 * 0.45), float2(x1, bottomY + l1), r1);

                float x2 = uPillCenter.x + uPillHalfSize.x * 0.44;
                float l2 = uDripMaxPx * da * (0.54 + 0.32 * sin(uDripPhase + 3.7));
                float r2 = max(uDripMaxPx * (0.40 + 0.16 * da) * (0.65 + 0.35 * da), 2.0);
                float d2 = sdCapsule(fragCoord, float2(x2, bottomY - r2 * 0.45), float2(x2, bottomY + l2), r2);

                d = smin(d, d0, dripK);
                d = smin(d, d1, dripK);
                d = smin(d, d2, dripK);
            }

            // Anti-aliased island shape coverage
            float shapeMask = 1.0 - smoothstep(-0.75, 0.75, d);

            // Analytic rim + outer edge glow with single-pass premultiplied alpha
            float glow = clamp(uGlowIntensity, 0.0, 1.0) * uGlowColor.a;
            float glass = clamp(uGlassMode, 0.0, 1.0);
            float rimFactor = exp(-abs(d) * 0.45) * 0.55 * glow;
            float outerHalo = exp(-max(d, 0.0) * 0.16) * 0.50 * glow;

            float3 interiorRgb = mix(uFillColor.rgb, uGlowColor.rgb, clamp(rimFactor, 0.0, 1.0));
            float bodyAlpha = shapeMask * mix(1.0, clamp(uFillColor.a, 0.36, 0.78), glass);

            if (glass > 0.01) {
                // Vertical frosted glass sheen & crisp specular highlight along top edge
                float yFrac = clamp((fragCoord.y - (uPillCenter.y - uPillHalfSize.y)) / max(uPillHalfSize.y * 2.0, 1.0), 0.0, 1.0);
                float topSheen = pow(1.0 - yFrac, 2.2) * 0.24 * glass;
                float specularEdge = exp(-abs(d) * 0.85) * (0.52 - 0.28 * yFrac) * glass;
                float innerTint = exp(-max(-d, 0.0) * 0.09) * 0.16 * glass;
                interiorRgb = mix(interiorRgb, float3(0.92, 0.97, 1.0), clamp(topSheen + specularEdge, 0.0, 0.75));
                interiorRgb = mix(interiorRgb, uGlowColor.rgb, clamp(innerTint * glow, 0.0, 0.35));
                bodyAlpha = clamp(bodyAlpha + specularEdge * shapeMask * 0.35, 0.0, 0.96);
            }

            float haloAlpha = clamp(outerHalo, 0.0, 1.0);
            float invBody = 1.0 - bodyAlpha;

            float3 premulRgb = interiorRgb * bodyAlpha + uGlowColor.rgb * (haloAlpha * invBody);
            float outAlpha = clamp(bodyAlpha + haloAlpha * invBody, 0.0, 1.0);

            return half4(half3(premulRgb), half(outAlpha));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun create(): RuntimeShader = RuntimeShader(SOURCE)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun updateUniforms(
        shader: RuntimeShader,
        pillCenterX: Float,
        pillCenterY: Float,
        pillHalfWidth: Float,
        pillHalfHeight: Float,
        pillRadius: Float,
        satCenterX: Float,
        satCenterY: Float,
        satRadius: Float,
        satPresence: Float,
        satStretchPx: Float,
        smoothK: Float,
        dripAmount: Float,
        dripPhase: Float,
        dripMaxPx: Float,
        glowIntensity: Float,
        glassMode: Boolean,
        fillColor: Color,
        glowColor: Color,
    ) {
        shader.setFloatUniform("uPillCenter", pillCenterX, pillCenterY)
        shader.setFloatUniform("uPillHalfSize", pillHalfWidth, pillHalfHeight)
        shader.setFloatUniform("uPillRadius", pillRadius)
        shader.setFloatUniform("uSatCenter", satCenterX, satCenterY)
        shader.setFloatUniform("uSatRadius", satRadius)
        shader.setFloatUniform("uSatPresence", satPresence)
        shader.setFloatUniform("uSatStretchPx", satStretchPx)
        shader.setFloatUniform("uSmoothK", smoothK)
        shader.setFloatUniform("uDripAmount", dripAmount)
        shader.setFloatUniform("uDripPhase", dripPhase)
        shader.setFloatUniform("uDripMaxPx", dripMaxPx)
        shader.setFloatUniform("uGlowIntensity", glowIntensity)
        shader.setFloatUniform("uGlassMode", if (glassMode) 1f else 0f)
        shader.setFloatUniform(
            "uFillColor",
            fillColor.red,
            fillColor.green,
            fillColor.blue,
            fillColor.alpha
        )
        shader.setFloatUniform(
            "uGlowColor",
            glowColor.red,
            glowColor.green,
            glowColor.blue,
            glowColor.alpha
        )
    }
}