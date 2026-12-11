package ir.dynamicisland.persian.rendering

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class MetaballGeometryTest {

    @Test
    fun `metaballNeck returns symmetric bridge for equal horizontally aligned circles`() {
        val c1 = PointF2D(0f, 0f)
        val c2 = PointF2D(52f, 0f)
        val r = 20f

        val neck = metaballNeck(
            center1 = c1,
            radius1 = r,
            center2 = c2,
            radius2 = r,
            v = 0.5f,
        )

        assertNotNull(neck)
        neck!!

        assertEquals(r, hypot(neck.p1.x - c1.x, neck.p1.y - c1.y), 0.01f)
        assertEquals(r, hypot(neck.p2.x - c1.x, neck.p2.y - c1.y), 0.01f)
        assertEquals(r, hypot(neck.p3.x - c2.x, neck.p3.y - c2.y), 0.01f)
        assertEquals(r, hypot(neck.p4.x - c2.x, neck.p4.y - c2.y), 0.01f)

        assertEquals(neck.p1.x, neck.p2.x, 0.01f)
        assertEquals(-neck.p1.y, neck.p2.y, 0.01f)
        assertEquals(neck.p3.x, neck.p4.x, 0.01f)
        assertEquals(-neck.p3.y, neck.p4.y, 0.01f)

        assertTrue(neck.h1.x > neck.p1.x)
        assertTrue(neck.h3.x < neck.p3.x)
        assertTrue(abs(neck.h1.y) < abs(neck.p1.y))
    }

    @Test
    fun `metaballNeck returns null when circles exceed maxDistance`() {
        val neck = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 20f,
            center2 = PointF2D(200f, 0f),
            radius2 = 20f,
            maxDistance = 80f,
        )
        assertNull(neck)
    }

    @Test
    fun `metaballNeck returns null when one circle is contained inside the other`() {
        val neck = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 40f,
            center2 = PointF2D(5f, 0f),
            radius2 = 15f,
        )
        assertNull(neck)
    }

    @Test
    fun `metaballNeck handles partially overlapping circles cleanly`() {
        val neck = metaballNeck(
            center1 = PointF2D(0f, 0f),
            radius1 = 20f,
            center2 = PointF2D(30f, 0f),
            radius2 = 20f,
        )
        assertNotNull(neck)
        neck!!
        assertTrue(neck.p1.x.isFinite() && neck.h1.x.isFinite())
        assertTrue(neck.p3.x.isFinite() && neck.h3.x.isFinite())
    }

    @Test
    fun `computeStretchDropParams peaks mid-merge and intensifies with velocity`() {
        val atZero = computeStretchDropParams(presence = 0f, transitionSpeed = 0f, baseRadiusPx = 20f)
        val atOne = computeStretchDropParams(presence = 1f, transitionSpeed = 0f, baseRadiusPx = 20f)
        val slowMid = computeStretchDropParams(presence = 0.5f, transitionSpeed = 0.5f, baseRadiusPx = 20f)
        val fastMid = computeStretchDropParams(presence = 0.5f, transitionSpeed = 5.5f, baseRadiusPx = 20f)

        assertEquals(0f, atZero.stretchPx, 0.001f)
        assertEquals(0f, atOne.stretchPx, 0.001f)
        assertEquals(0f, atOne.mergeBlurDp, 0.001f)
        assertEquals(0f, atOne.mergeDarkenAlpha, 0.001f)
        assertEquals(1f, atOne.neckHandleBoost, 0.001f)

        assertTrue(slowMid.stretchPx > 0f)
        assertTrue(fastMid.stretchPx > slowMid.stretchPx)
        assertTrue(fastMid.mergeBlurDp > slowMid.mergeBlurDp)
        assertTrue(fastMid.mergeDarkenAlpha > slowMid.mergeDarkenAlpha)
        assertTrue(fastMid.neckHandleBoost > slowMid.neckHandleBoost)
    }

    @Test
    fun `stretchedMetaballNeck bridges wider gap when velocity stretch is active`() {
        val pillCap = PointF2D(100f, 50f)
        val sat = PointF2D(20f, 50f)
        val stretched = stretchedMetaballNeck(
            pillCapCenter = pillCap,
            pillCapRadius = 20f,
            satCenter = sat,
            satRadius = 18f,
            stretchPx = 14f,
            neckHandleBoost = 1.45f,
            maxDistance = 85f,
        )
        assertNotNull(stretched)
        stretched!!
        assertTrue(stretched.p1.x.isFinite() && stretched.p3.x.isFinite())
    }

    @Test
    fun `computePullDownTension applies damped stretch and builds liquid drip`() {
        val rest = computePullDownTension(dragYPx = 0f, thresholdPx = 60f)
        val half = computePullDownTension(dragYPx = 30f, thresholdPx = 60f)
        val full = computePullDownTension(dragYPx = 60f, thresholdPx = 60f)
        val over = computePullDownTension(dragYPx = 240f, thresholdPx = 60f)

        assertEquals(0f, rest.progress, 0.001f)
        assertEquals(0f, rest.stretchYDp, 0.001f)
        assertEquals(0f, rest.dripAmount, 0.001f)

        assertEquals(0.5f, half.progress, 0.001f)
        assertEquals(1f, full.progress, 0.001f)
        assertTrue(full.stretchYDp > half.stretchYDp)
        assertTrue(over.stretchYDp > full.stretchYDp && over.stretchYDp <= 28f)
        assertTrue(full.dripAmount > half.dripAmount)
    }

    @Test
    fun `computeBottomDripLobes returns three symmetric spaced lobes when dripAmount is positive`() {
        assertTrue(
            computeBottomDripLobes(150f, 100f, 80f, dripAmount = 0f, dripPhase = 0f, maxDropPx = 24f).isEmpty()
        )
        val lobes = computeBottomDripLobes(150f, 100f, 80f, dripAmount = 0.8f, dripPhase = 0.5f, maxDropPx = 24f)
        assertEquals(3, lobes.size)
        assertTrue(lobes[0].centerX < lobes[1].centerX && lobes[1].centerX < lobes[2].centerX)
        assertTrue(lobes.all { it.dropLengthPx > 0f && it.radiusPx >= 2f })
    }

    @Test
    fun `AgslSdfShader source declares stretch-drop and bottom liquify drip uniforms`() {
        assertTrue(AgslSdfShader.SOURCE.contains("uniform float uSatStretchPx;"))
        assertTrue(AgslSdfShader.SOURCE.contains("uniform float uDripAmount;"))
        assertTrue(AgslSdfShader.SOURCE.contains("uniform float uDripPhase;"))
        assertTrue(AgslSdfShader.SOURCE.contains("uniform float uDripMaxPx;"))
        assertTrue(AgslSdfShader.SOURCE.contains("sdCapsule("))
    }

    @Test
    fun `resolveGooeyRenderTier selects all three rendering layers by API level`() {
        assertEquals(GooeyRenderTier.CANVAS_METABALL_NECK, resolveGooeyRenderTier(Build.VERSION_CODES.O))
        assertEquals(GooeyRenderTier.CANVAS_METABALL_NECK, resolveGooeyRenderTier(Build.VERSION_CODES.R))
        assertEquals(GooeyRenderTier.RENDER_EFFECT_BLUR, resolveGooeyRenderTier(Build.VERSION_CODES.S))
        assertEquals(GooeyRenderTier.RENDER_EFFECT_BLUR, resolveGooeyRenderTier(Build.VERSION_CODES.S_V2))
        assertEquals(GooeyRenderTier.AGSL_SDF, resolveGooeyRenderTier(Build.VERSION_CODES.TIRAMISU))
        assertEquals(GooeyRenderTier.AGSL_SDF, resolveGooeyRenderTier(35))
    }
}