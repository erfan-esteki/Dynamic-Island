package ir.dynamicisland.persian.rendering

import android.os.Build
import androidx.annotation.StringRes
import ir.dynamicisland.persian.R

enum class GooeyRenderTier(
    @StringRes val labelResId: Int,
    val persianName: String,
    val technicalSummary: String,
) {
    AGSL_SDF(
        labelResId = R.string.tier_agsl_name,
        persianName = "شیدر شیشه مات و سطح نرم AGSL",
        technicalSummary = "Android 13+ (API 33+)"
    ),
    RENDER_EFFECT_BLUR(
        labelResId = R.string.tier_render_effect_name,
        persianName = "شیشه مات با افکت RenderEffect",
        technicalSummary = "Android 12 (API 31–32)"
    ),
    CANVAS_METABALL_NECK(
        labelResId = R.string.tier_canvas_metaball_name,
        persianName = "سطح برداری نرم مات و شیشه‌ای",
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
