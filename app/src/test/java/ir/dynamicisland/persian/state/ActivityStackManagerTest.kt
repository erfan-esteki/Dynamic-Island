package ir.dynamicisland.persian.rendering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaballGeometryTest {

    @Test
    fun resolveRenderTierSelectsCorrectApiLayer() {
        assertEquals(GooeyRenderTier.CANVAS_METABALL_NECK, resolveGooeyRenderTier(26))
        assertEquals(GooeyRenderTier.CANVAS_METABALL_NECK, resolveGooeyRenderTier(30))
        assertEquals(GooeyRenderTier.RENDER_EFFECT_BLUR, resolveGooeyRenderTier(31))
        assertEquals(GooeyRenderTier.RENDER_EFFECT_BLUR, resolveGooeyRenderTier(32))
        assertEquals(GooeyRenderTier.AGSL_SDF, resolveGooeyRenderTier(33))
        assertEquals(GooeyRenderTier.AGSL_SDF, resolveGooeyRenderTier(35))
    }

    @Test
    fun metaballNeckComputesBridgeWithinMaxDistanceAndNullBeyond() {
        val neck = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 20f,
            center2 = PointF2D(52f, 0f),
            radius2 = 18f,
        )
        assertNotNull(neck)

        val tooFar = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 20f,
            center2 = PointF2D(300f, 0f),
            radius2 = 18f,
        )
        assertNull(tooFar)

        val zeroRadius = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 0f,
            center2 = PointF2D(30f, 0f),
            radius2 = 18f,
        )
        assertNull(zeroRadius)
    }

    @Test
    fun stretchDropAndPullDownParametersStayBounded() {
        val midStretch = computeStretchDropParams(
            presence = 0.5f,
            transitionSpeed = 6f,
            baseRadiusPx = 20f,
        )
        assertTrue(midStretch.stretchPx > 0f)
        assertTrue(midStretch.stretchRatio in 0f..1f)
        assertTrue(midStretch.neckHandleBoost >= 1f)

        val tension = computePullDownTension(dragYPx = 120f, thresholdPx = 40f)
        assertEquals(1f, tension.progress, 0.0001f)
        assertTrue(tension.stretchYDp in 0f..28f)
        assertTrue(tension.dripAmount in 0f..1f)

        val noDrips = computeBottomDripLobes(
            pillCenterX = 100f,
            pillHalfWidth = 80f,
            pillBottomY = 40f,
            dripAmount = 0f,
            dripPhase = 0f,
            maxDropPx = 10f,
        )
        assertTrue(noDrips.isEmpty())
    }
}