package ir.dynamicisland.persian.rendering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GenieEffectsTest {

    @Test
    fun `computeGenieFallbackTransform is identity at progress zero and fully gulped at one`() {
        val rest = computeGenieFallbackTransform(0f)
        assertEquals(1f, rest.scaleX, 0.001f)
        assertEquals(1f, rest.scaleY, 0.001f)
        assertEquals(0f, rest.translationYFraction, 0.001f)
        assertEquals(1f, rest.alpha, 0.001f)

        val swallowed = computeGenieFallbackTransform(1f)
        assertTrue(swallowed.scaleX in 0.25f..0.40f)
        assertTrue(swallowed.scaleY in 0.10f..0.25f)
        assertTrue(swallowed.translationYFraction < -0.25f)
        assertEquals(0f, swallowed.alpha, 0.001f)
    }

    @Test
    fun `computeGenieFallbackTransform narrows monotonically and clamps out-of-range inputs`() {
        val q1 = computeGenieFallbackTransform(0.25f)
        val q2 = computeGenieFallbackTransform(0.50f)
        val q3 = computeGenieFallbackTransform(0.75f)

        assertTrue(q1.scaleX > q2.scaleX && q2.scaleX > q3.scaleX)
        assertTrue(q1.scaleY > q2.scaleY && q2.scaleY > q3.scaleY)
        assertTrue(q1.alpha > q2.alpha && q2.alpha > q3.alpha)

        assertEquals(computeGenieFallbackTransform(0f), computeGenieFallbackTransform(-1.5f))
        assertEquals(computeGenieFallbackTransform(1f), computeGenieFallbackTransform(2.5f))
    }

    @Test
    fun `computeRippleRingGeometry expands outward and fades cleanly at endpoints`() {
        val start = computeRippleRingGeometry(0f, maxRadius = 120f)
        val mid = computeRippleRingGeometry(0.45f, maxRadius = 120f)
        val end = computeRippleRingGeometry(1f, maxRadius = 120f)

        assertEquals(0f, start.primaryAlpha, 0.001f)
        assertEquals(0f, end.primaryAlpha, 0.001f)
        assertTrue(mid.primaryAlpha > 0.4f)
        assertTrue(mid.primaryRadius > start.primaryRadius)
        assertTrue(end.primaryRadius >= mid.primaryRadius)
        assertEquals(120f, end.primaryRadius, 0.1f)
        assertTrue(mid.secondaryRadius < mid.primaryRadius)
    }

    @Test
    fun `AGSL genie funnel and ripple shader sources declare required uniforms`() {
        assertTrue(GenieFunnelShader.SOURCE.contains("uniform shader ${GenieFunnelShader.INPUT_SHADER_UNIFORM};"))
        assertTrue(GenieFunnelShader.SOURCE.contains("uniform float2 uResolution;"))
        assertTrue(GenieFunnelShader.SOURCE.contains("uniform float uProgress;"))
        assertTrue(GenieFunnelShader.SOURCE.contains("uniform float uApertureX;"))
        assertTrue(GenieFunnelShader.SOURCE.contains("uniform float uApertureHalfWidth;"))

        assertTrue(GenieRippleShader.SOURCE.contains("uniform float2 uCenter;"))
        assertTrue(GenieRippleShader.SOURCE.contains("uniform float uMaxRadius;"))
        assertTrue(GenieRippleShader.SOURCE.contains("uniform float uProgress;"))
        assertTrue(GenieRippleShader.SOURCE.contains("uniform float4 uColor;"))
    }
}