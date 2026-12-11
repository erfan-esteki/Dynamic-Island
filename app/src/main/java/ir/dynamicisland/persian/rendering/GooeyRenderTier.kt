package ir.dynamicisland.persian.rendering

import android.os.Build

enum class GooeyRenderTier(val persianName: String, val technicalSummary: String) {
    AGSL_SDF(
        persianName = "شیدر AGSL SDF با درخشش لبه",
        technicalSummary = "Android 13+ (API 33+)"
    ),
    RENDER_EFFECT_BLUR(
        persianName = "افکت محوشدگی RenderEffect",
        technicalSummary = "Android 12 (API 31–32)"
    ),
    CANVAS_METABALL_NECK(
        persianName = "منحنی بزیه دقیق Metaball",
        technicalSummary = "Android 8–11 (API 26–30)"
    )
}

fun resolveGooeyRenderTier(sdkInt: Int = Build.VERSION.SDK_INT): GooeyRenderTier {
    return when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> GooeyRenderTier.AGSL_SDF
        sdkInt >= Build.VERSION_CODES.S -> GooeyRenderTier.RENDER_EFFECT_BLUR
        else -> GooeyRenderTier.CANVAS_METABALL_NECK
    }
}
