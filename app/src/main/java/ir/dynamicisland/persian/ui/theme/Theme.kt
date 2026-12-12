package ir.dynamicisland.persian.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.LocaleHelper

val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalHostContext = staticCompositionLocalOf<Context?> { null }

/**
 * Apple Dynamic Island visual tokens and HIG dimensional proportions.
 * Default surfaces are matte black opaque with high-contrast foregrounds;
 * Glass mode switches to translucent frosted smoke with a 1dp light rim.
 */
object IslandDesignTokens {
    // Official Apple Dynamic Island reference dimensions (pt -> dp proportions)
    val ReferenceScreenWidthDp = 393f
    val CompactDefaultWidth = 230.dp
    val CompactDefaultHeight = 36.67.dp
    val MinimalDefaultWidth = 42.dp
    val MinimalDefaultHeight = 36.67.dp
    val SatelliteDiameter = 36.67.dp
    val SatelliteGap = 8.dp
    val ExpandedReferenceWidth = 371.dp
    val ExpandedMinHeight = 84.dp
    val ExpandedMaxHeight = 160.dp
    val ExpandedCornerRadius = 44.dp
    val ExpandedInnerMargin = 14.dp
    val CameraCutoutSafeGap = 36.dp

    // Surface & border colors
    val MatteBlack = Color(0xFF000000)
    val GlassSurface = Color(0x8C121622)
    val GlassRimHighlight = Color(0x4DFFFFFF)
    val GlassRimLowlight = Color(0x1AFFFFFF)
    val GlassControlFill = Color(0x2EFFFFFF)
    val MatteControlFill = Color(0xFF1C1C1E)
    val TrackBackground = Color(0x38FFFFFF)

    // High-contrast Apple-calibrated foregrounds & accents
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA1A1AA)
    val CallAcceptGreen = Color(0xFF30D158)
    val CallDeclineRed = Color(0xFFFF453A)
    val TimerAmber = Color(0xFFFF9F0A)
    val VolumeBlue = Color(0xFF0A84FF)
    val BatteryGreen = Color(0xFF30D158)
    val BatteryRed = Color(0xFFFF453A)
    val MusicPink = Color(0xFFFF375F)
}

private val IslandColorScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFFBF5AF2),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF30D158),
    background = Color(0xFF090B10),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF141720),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1C202B),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2C313F),
)

/**
 * Loads Vazirmatn TTF resources downloaded at build time by `downloadVazirmatn`,
 * validating each typeface before building the FontFamily and falling back safely
 * to [FontFamily.Default] if built offline or if a font file is unreadable.
 */
@SuppressLint("DiscouragedApi")
fun resolveVazirmatnFontFamily(context: Context): FontFamily {
    return runCatching {
        val pkg = context.packageName
        val candidates = listOf(
            "vazirmatn_regular" to FontWeight.Normal,
            "vazirmatn_medium" to FontWeight.Medium,
            "vazirmatn_bold" to FontWeight.Bold,
        )

        val fonts = buildList {
            for ((name, weight) in candidates) {
                val resId = context.resources.getIdentifier(name, "font", pkg)
                if (resId != 0 && ResourcesCompat.getFont(context, resId) != null) {
                    add(Font(resId, weight))
                }
            }
        }

        if (fonts.isNotEmpty()) FontFamily(fonts) else FontFamily.Default
    }.getOrDefault(FontFamily.Default)
}

private fun buildTypography(fontFamily: FontFamily): Typography {
    return Typography(
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.3).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            letterSpacing = (-0.25).sp,
            fontFeatureSettings = "tnum",
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 21.sp,
            letterSpacing = (-0.2).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            letterSpacing = (-0.1).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontFeatureSettings = "tnum",
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontFeatureSettings = "tnum",
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontFeatureSettings = "tnum",
        ),
    )
}

@Composable
fun DynamicIslandTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit,
) {
    val hostContext = LocalHostContext.current ?: LocalContext.current
    val localizedContext = remember(hostContext, language) {
        LocaleHelper.createLocalizedContext(hostContext, language)
    }
    val fontFamily = remember(hostContext, language) {
        if (language == AppLanguage.PERSIAN) {
            resolveVazirmatnFontFamily(hostContext)
        } else {
            FontFamily.Default
        }
    }
    val typography = remember(fontFamily) { buildTypography(fontFamily) }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalHostContext provides hostContext,
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides layoutDirection,
        LocalAppLanguage provides language,
    ) {
        MaterialTheme(
            colorScheme = IslandColorScheme,
            typography = typography,
            content = content,
        )
    }
}