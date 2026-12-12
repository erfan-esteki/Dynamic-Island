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
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.LocaleHelper

val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalHostContext = staticCompositionLocalOf<Context?> { null }

private val IslandColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF031926),
    secondary = Color(0xFFA855F7),
    onSecondary = Color(0xFF1E0B33),
    tertiary = Color(0xFF22C55E),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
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
            lineHeight = 30.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 22.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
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