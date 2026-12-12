package ir.dynamicisland.persian.state

import android.content.Context
import android.content.SharedPreferences
import ir.dynamicisland.persian.model.ExpandedCardMode
import ir.dynamicisland.persian.model.IslandSettings
import ir.dynamicisland.persian.util.AppLanguage

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): IslandSettings {
        val defaults = IslandSettings.defaultsForDensity(appContext.resources.displayMetrics.density)
        val language = AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, defaults.language.tag))
        val cardModeName = prefs.getString(KEY_CARD_MODE, defaults.expandedCardMode.name)
        val cardMode = runCatching {
            ExpandedCardMode.valueOf(cardModeName ?: defaults.expandedCardMode.name)
        }.getOrDefault(defaults.expandedCardMode)

        return IslandSettings(
            language = language,
            hideWhenIdle = prefs.getBoolean(KEY_HIDE_WHEN_IDLE, defaults.hideWhenIdle),
            autoHideSeconds = prefs.getInt(KEY_AUTO_HIDE_SECONDS, defaults.autoHideSeconds),
            glassMode = prefs.getBoolean(KEY_GLASS_MODE, defaults.glassMode),
            blockNotificationPopups = prefs.getBoolean(KEY_BLOCK_POPUPS, defaults.blockNotificationPopups),
            offsetXPx = prefs.getInt(KEY_OFFSET_X_PX, defaults.offsetXPx),
            offsetYPx = prefs.getInt(KEY_OFFSET_Y_PX, defaults.offsetYPx),
            compactWidthPx = prefs.getInt(KEY_COMPACT_WIDTH_PX, defaults.compactWidthPx),
            compactHeightPx = prefs.getInt(KEY_COMPACT_HEIGHT_PX, defaults.compactHeightPx),
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, defaults.hapticEnabled),
            glowIntensity = prefs.getFloat(KEY_GLOW_INTENSITY, defaults.glowIntensity),
            expandedCardMode = cardMode,
            liquifyDripsEnabled = prefs.getBoolean(KEY_LIQUIFY_DRIPS, defaults.liquifyDripsEnabled),
        ).sanitized()
    }

    fun save(settings: IslandSettings) {
        val clean = settings.sanitized()
        prefs.edit()
            .putString(KEY_LANGUAGE, clean.language.tag)
            .putBoolean(KEY_HIDE_WHEN_IDLE, clean.hideWhenIdle)
            .putInt(KEY_AUTO_HIDE_SECONDS, clean.autoHideSeconds)
            .putBoolean(KEY_GLASS_MODE, clean.glassMode)
            .putBoolean(KEY_BLOCK_POPUPS, clean.blockNotificationPopups)
            .putInt(KEY_OFFSET_X_PX, clean.offsetXPx)
            .putInt(KEY_OFFSET_Y_PX, clean.offsetYPx)
            .putInt(KEY_COMPACT_WIDTH_PX, clean.compactWidthPx)
            .putInt(KEY_COMPACT_HEIGHT_PX, clean.compactHeightPx)
            .putBoolean(KEY_HAPTIC_ENABLED, clean.hapticEnabled)
            .putFloat(KEY_GLOW_INTENSITY, clean.glowIntensity)
            .putString(KEY_CARD_MODE, clean.expandedCardMode.name)
            .putBoolean(KEY_LIQUIFY_DRIPS, clean.liquifyDripsEnabled)
            .apply()
    }

    fun resetLayoutToDefaults(current: IslandSettings): IslandSettings {
        val defaults = IslandSettings.defaultsForDensity(appContext.resources.displayMetrics.density)
        val updated = current.copy(
            offsetXPx = defaults.offsetXPx,
            offsetYPx = defaults.offsetYPx,
            compactWidthPx = defaults.compactWidthPx,
            compactHeightPx = defaults.compactHeightPx,
        ).sanitized()
        save(updated)
        return updated
    }

    private companion object {
        const val PREFS_NAME = "dynamic_island_settings_v110"
        const val KEY_LANGUAGE = "language"
        const val KEY_HIDE_WHEN_IDLE = "hide_when_idle"
        const val KEY_AUTO_HIDE_SECONDS = "auto_hide_seconds"
        const val KEY_GLASS_MODE = "glass_mode"
        const val KEY_BLOCK_POPUPS = "block_notification_popups"
        const val KEY_OFFSET_X_PX = "offset_x_px"
        const val KEY_OFFSET_Y_PX = "offset_y_px"
        const val KEY_COMPACT_WIDTH_PX = "compact_width_px"
        const val KEY_COMPACT_HEIGHT_PX = "compact_height_px"
        const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        const val KEY_GLOW_INTENSITY = "glow_intensity"
        const val KEY_CARD_MODE = "expanded_card_mode"
        const val KEY_LIQUIFY_DRIPS = "liquify_drips_enabled"
    }
}
