package ir.dynamicisland.persian.model

import ir.dynamicisland.persian.util.PersianFormatters

sealed interface IslandActivity {
    val id: String
    val priority: Int
    val updatedAtMillis: Long
    val compactTitle: String
    val compactBadge: String
    val detailSubtitle: String
    val accentHex: Long

    data class Battery(
        val levelPercent: Int,
        val isCharging: Boolean,
        val chargeSource: ChargeSource = ChargeSource.NONE,
        val temperatureTenthsC: Int = 300,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val id: String = ID
        override val priority: Int = if (isCharging) 85 else 40
        override val compactTitle: String
            get() = if (isCharging) "در حال شارژ" else "باتری"
        override val compactBadge: String
            get() = PersianFormatters.formatPercent(levelPercent)
        override val detailSubtitle: String
            get() {
                val sourceLabel = when (chargeSource) {
                    ChargeSource.AC -> "شارژر دیواری"
                    ChargeSource.USB -> "پورت USB"
                    ChargeSource.WIRELESS -> "شارژ بی‌سیم"
                    ChargeSource.NONE -> "تخلیه عادی"
                }
                val temp = PersianFormatters.formatTemperatureCelsius(temperatureTenthsC)
                return "$sourceLabel • دما $temp"
            }
        override val accentHex: Long
            get() = when {
                isCharging -> 0xFF22C55EL
                levelPercent <= 20 -> 0xFFEF4444L
                else -> 0xFF38BDF8L
            }

        companion object {
            const val ID = "system_battery"
        }
    }

    data class Audio(
        val isPlaying: Boolean,
        val volumePercent: Int,
        val ringerMode: RingerState,
        val trackTitle: String = "پخش رسانه",
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val id: String = ID
        override val priority: Int = if (isPlaying) 95 else 55
        override val compactTitle: String
            get() = when {
                isPlaying -> trackTitle
                ringerMode == RingerState.SILENT -> "حالت سکوت"
                ringerMode == RingerState.VIBRATE -> "حالت لرزش"
                else -> "صدا"
            }
        override val compactBadge: String
            get() = PersianFormatters.formatPercent(volumePercent)
        override val detailSubtitle: String
            get() {
                val modeText = when (ringerMode) {
                    RingerState.NORMAL -> "زنگ فعال"
                    RingerState.VIBRATE -> "لرزش"
                    RingerState.SILENT -> "بی‌صدا"
                }
                val playback = if (isPlaying) "در حال پخش" else "متوقف"
                return "$playback • $modeText"
            }
        override val accentHex: Long
            get() = if (isPlaying) 0xFFA855F7L else 0xFF38BDF8L

        companion object {
            const val ID = "system_audio"
        }
    }

    data class Timer(
        override val id: String,
        val label: String,
        val remainingSeconds: Long,
        val totalSeconds: Long,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 90
        override val compactTitle: String = label
        override val compactBadge: String
            get() = PersianFormatters.formatDurationSeconds(remainingSeconds)
        override val detailSubtitle: String
            get() = "زمان باقیمانده از ${PersianFormatters.formatDurationSeconds(totalSeconds)}"
        override val accentHex: Long = 0xFFF59E0BL
    }

    data class Notification(
        override val id: String,
        val appName: String,
        val title: String,
        val body: String,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 100
        override val compactTitle: String
            get() = title.ifBlank { appName }
        override val compactBadge: String = "اعلان"
        override val detailSubtitle: String
            get() = if (body.isNotBlank()) "$appName • $body" else appName
        override val accentHex: Long = 0xFF06B6D4L
    }
}

enum class ChargeSource {
    NONE,
    AC,
    USB,
    WIRELESS
}

enum class RingerState {
    NORMAL,
    VIBRATE,
    SILENT
}

enum class ExpandedCardMode(val persianLabel: String) {
    STACK("پشته"),
    CAROUSEL("چرخ‌وفلک")
}

data class IslandSettings(
    val topOffsetDp: Int = 8,
    val hapticEnabled: Boolean = true,
    val glowIntensity: Float = 0.85f,
    val expandedCardMode: ExpandedCardMode = ExpandedCardMode.STACK,
    val liquifyDripsEnabled: Boolean = true,
)

data class IslandUiState(
    val activities: List<IslandActivity> = emptyList(),
    val primaryActivityId: String? = null,
    val isExpanded: Boolean = false,
    val isServiceRunning: Boolean = false,
    val settings: IslandSettings = IslandSettings(),
    val arrivalEventId: Long = 0L,
) {
    val primaryActivity: IslandActivity?
        get() = activities.firstOrNull { it.id == primaryActivityId } ?: activities.firstOrNull()

    val secondaryActivity: IslandActivity?
        get() {
            val primary = primaryActivity ?: return null
            return activities.firstOrNull { it.id != primary.id }
        }

    val hasMultipleActivities: Boolean
        get() = activities.size >= 2
}