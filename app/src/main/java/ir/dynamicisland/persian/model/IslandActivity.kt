package ir.dynamicisland.persian.model

import ir.dynamicisland.persian.util.AppLanguage
import ir.dynamicisland.persian.util.PersianFormatters
import kotlin.math.roundToInt

sealed interface IslandActivity {
    val id: String
    val priority: Int
    val updatedAtMillis: Long
    val compactTitle: String
    val compactBadge: String
    val detailSubtitle: String
    val accentHex: Long
    val packageName: String? get() = null
    val iconKey: String? get() = null
    val contentIntentKey: String? get() = null
    val isPersistent: Boolean get() = false

    data class Volume(
        val volumePercent: Int,
        val streamKind: VolumeStreamKind = VolumeStreamKind.MEDIA,
        val isMuted: Boolean = volumePercent == 0,
        val ringerMode: RingerState = RingerState.NORMAL,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val id: String = ID
        override val priority: Int = 125
        override val compactTitle: String
            get() = when {
                isMuted -> "Silent"
                streamKind == VolumeStreamKind.VOICE_CALL -> "Call Volume"
                streamKind == VolumeStreamKind.RING -> "Ringtone"
                streamKind == VolumeStreamKind.ALARM -> "Alarm"
                else -> "Volume"
            }
        override val compactBadge: String
            get() = "${volumePercent.coerceIn(0, 100)}%"
        override val detailSubtitle: String
            get() = when (ringerMode) {
                RingerState.SILENT -> "Silent"
                RingerState.VIBRATE -> "Vibrate"
                RingerState.NORMAL -> compactTitle
            }
        override val accentHex: Long
            get() = when {
                isMuted -> 0xFFFF453AL
                streamKind == VolumeStreamKind.VOICE_CALL -> 0xFF30D158L
                else -> 0xFFE5E7EBL
            }

        companion object {
            const val ID = "system_volume"
        }
    }

    data class Battery(
        val levelPercent: Int,
        val isCharging: Boolean,
        val chargeSource: ChargeSource = ChargeSource.NONE,
        val temperatureTenthsC: Int = 300,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val id: String = ID
        override val priority: Int = if (isCharging) 85 else 60
        override val compactTitle: String
            get() = if (isCharging) "Charging" else if (levelPercent <= 20) "Low Battery" else "Battery"
        override val compactBadge: String
            get() = "$levelPercent%"
        override val detailSubtitle: String
            get() {
                val sourceLabel = when (chargeSource) {
                    ChargeSource.AC -> "Wall Charger"
                    ChargeSource.USB -> "USB Power"
                    ChargeSource.WIRELESS -> "Wireless"
                    ChargeSource.NONE -> "On Battery"
                }
                val temp = PersianFormatters.formatTemperatureCelsius(temperatureTenthsC, AppLanguage.ENGLISH)
                return "$sourceLabel • $temp"
            }
        override val accentHex: Long
            get() = when {
                isCharging -> 0xFF30D158L
                levelPercent <= 20 -> 0xFFFF453AL
                else -> 0xFF38BDF8L
            }

        companion object {
            const val ID = "system_battery"
        }
    }

    data class Audio(
        val isPlaying: Boolean,
        val volumePercent: Int = 70,
        val ringerMode: RingerState = RingerState.NORMAL,
        val trackTitle: String = "Now Playing",
        val artist: String = "",
        val progressFraction: Float = 0.35f,
        val elapsedSeconds: Long = 0L,
        val durationSeconds: Long = 0L,
        override val packageName: String? = null,
        override val iconKey: String? = null,
        val albumArtKey: String? = null,
        val hasMediaControls: Boolean = false,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val id: String = ID
        override val priority: Int = if (isPlaying) 95 else 55
        override val isPersistent: Boolean get() = isPlaying
        override val compactTitle: String
            get() = trackTitle.ifBlank { "Now Playing" }
        override val compactBadge: String
            get() = "$volumePercent%"
        override val detailSubtitle: String
            get() = artist.ifBlank { if (isPlaying) "Now Playing" else "Paused" }
        override val accentHex: Long
            get() = if (isPlaying) 0xFFBF5AF2L else 0xFF94A3B8L

        companion object {
            const val ID = "system_audio"
        }
    }

    data class Call(
        override val id: String = ID,
        val callerName: String,
        val subtitle: String = "",
        val state: CallState = CallState.INCOMING,
        val startedAtMillis: Long = 0L,
        val elapsedSeconds: Long = 0L,
        val isSpeakerOn: Boolean = false,
        val isMuted: Boolean = false,
        override val packageName: String? = null,
        override val iconKey: String? = null,
        val acceptActionKey: String? = null,
        val declineActionKey: String? = null,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 120
        override val isPersistent: Boolean = true
        override val compactTitle: String
            get() = callerName.ifBlank { "Incoming Call" }
        override val compactBadge: String
            get() = if (state == CallState.ONGOING) {
                PersianFormatters.formatDurationSeconds(elapsedSeconds, AppLanguage.ENGLISH)
            } else {
                "Call"
            }
        override val detailSubtitle: String
            get() = subtitle.ifBlank {
                if (state == CallState.INCOMING) "Incoming Call" else "On Call"
            }
        override val accentHex: Long
            get() = 0xFF30D158L

        companion object {
            const val ID = "live_call"
        }
    }

    data class Timer(
        override val id: String,
        val label: String,
        val remainingSeconds: Long,
        val totalSeconds: Long,
        val isPaused: Boolean = false,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 90
        override val isPersistent: Boolean get() = remainingSeconds > 0L
        override val compactTitle: String = label
        override val compactBadge: String
            get() = PersianFormatters.formatDurationSeconds(remainingSeconds, AppLanguage.ENGLISH)
        override val detailSubtitle: String
            get() = "${PersianFormatters.formatDurationSeconds(remainingSeconds, AppLanguage.ENGLISH)} / ${
                PersianFormatters.formatDurationSeconds(totalSeconds, AppLanguage.ENGLISH)
            }"
        override val accentHex: Long = 0xFFFF9F0AL
    }

    data class Bluetooth(
        override val id: String = ID,
        val deviceName: String,
        val isConnected: Boolean = true,
        val batteryPercent: Int? = null,
        val deviceKind: BluetoothDeviceKind = BluetoothDeviceKind.HEADPHONES,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 96
        override val compactTitle: String = deviceName.ifBlank { "Bluetooth" }
        override val compactBadge: String
            get() = when {
                !isConnected -> "Off"
                batteryPercent != null -> "$batteryPercent%"
                else -> "BT"
            }
        override val detailSubtitle: String
            get() = if (isConnected) {
                if (batteryPercent != null) "Connected • $batteryPercent%" else "Connected"
            } else {
                "Disconnected"
            }
        override val accentHex: Long
            get() = if (isConnected) 0xFF0A84FFL else 0xFF64748BL

        companion object {
            const val ID = "system_bluetooth"
        }
    }

    data class FaceId(
        override val id: String = ID,
        val state: FaceIdState = FaceIdState.SCANNING,
        val label: String = "Face ID",
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 115
        override val compactTitle: String = label.ifBlank { "Face ID" }
        override val compactBadge: String
            get() = if (state == FaceIdState.UNLOCKED) "OK" else "•••"
        override val detailSubtitle: String
            get() = if (state == FaceIdState.UNLOCKED) "Unlocked" else "Verifying…"
        override val accentHex: Long
            get() = if (state == FaceIdState.UNLOCKED) 0xFF30D158L else 0xFF0A84FFL

        companion object {
            const val ID = "system_face_id"
        }
    }

    data class Navigation(
        override val id: String = ID,
        val maneuver: String,
        val distanceText: String,
        val etaText: String = "",
        val direction: NavDirection = NavDirection.STRAIGHT,
        override val packageName: String? = null,
        override val iconKey: String? = null,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 92
        override val isPersistent: Boolean = true
        override val compactTitle: String = maneuver.ifBlank { "Navigation" }
        override val compactBadge: String = distanceText.ifBlank { "Nav" }
        override val detailSubtitle: String
            get() = if (etaText.isNotBlank()) "$distanceText • ETA $etaText" else distanceText
        override val accentHex: Long = 0xFF0A84FFL

        companion object {
            const val ID = "live_navigation"
        }
    }

    data class LiveScore(
        override val id: String = ID,
        val homeTeam: String,
        val awayTeam: String,
        val homeScore: String,
        val awayScore: String,
        val statusText: String = "LIVE",
        val league: String = "",
        override val packageName: String? = null,
        override val iconKey: String? = null,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 88
        override val isPersistent: Boolean = true
        override val compactTitle: String
            get() = "$homeTeam vs $awayTeam"
        override val compactBadge: String
            get() = "$homeScore - $awayScore"
        override val detailSubtitle: String
            get() = listOf(league, statusText).filter { it.isNotBlank() }.joinToString(" • ")
        override val accentHex: Long = 0xFF30D158L

        companion object {
            const val ID = "live_score"
        }
    }

    data class Payment(
        override val id: String,
        val merchant: String,
        val amountText: String,
        val cardLabel: String = "",
        val approved: Boolean = true,
        override val packageName: String? = null,
        override val iconKey: String? = null,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 110
        override val compactTitle: String = merchant.ifBlank { "Payment" }
        override val compactBadge: String = amountText.ifBlank { if (approved) "Paid" else "Failed" }
        override val detailSubtitle: String
            get() = listOf(
                if (approved) "Payment Approved" else "Payment Declined",
                cardLabel
            ).filter { it.isNotBlank() }.joinToString(" • ")
        override val accentHex: Long
            get() = if (approved) 0xFF30D158L else 0xFFFF453AL
    }

    data class Notification(
        override val id: String,
        val appName: String,
        val title: String,
        val body: String,
        override val packageName: String? = null,
        override val iconKey: String? = null,
        override val contentIntentKey: String? = null,
        override val updatedAtMillis: Long = 0L,
    ) : IslandActivity {
        override val priority: Int = 100
        override val compactTitle: String
            get() = title.ifBlank { appName }
        override val compactBadge: String = appName.take(10)
        override val detailSubtitle: String
            get() = if (body.isNotBlank()) "$appName • $body" else appName
        override val accentHex: Long = 0xFF64D2FFL
    }
}

enum class VolumeStreamKind {
    MEDIA,
    VOICE_CALL,
    RING,
    ALARM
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

enum class CallState {
    INCOMING,
    ONGOING
}

enum class BluetoothDeviceKind {
    HEADPHONES,
    SPEAKER,
    WATCH,
    GENERIC
}

enum class FaceIdState {
    SCANNING,
    UNLOCKED
}

enum class NavDirection {
    STRAIGHT,
    LEFT,
    RIGHT,
    UTURN,
    ARRIVE
}

enum class IslandDisplayMode {
    HIDDEN,
    MINIMAL,
    COMPACT,
    EXPANDED
}

data class IslandSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val hideWhenIdle: Boolean = true,
    val autoHideSeconds: Int = 8,
    val glassMode: Boolean = false,
    val blockNotificationPopups: Boolean = false,
    val offsetXPx: Int = 0,
    val offsetYPx: Int = 28,
    val compactWidthPx: Int = 632,
    val compactHeightPx: Int = 102,
    val hapticEnabled: Boolean = true,
    val glowIntensity: Float = 0.55f,
) {
    fun sanitized(): IslandSettings = copy(
        autoHideSeconds = autoHideSeconds.coerceIn(MIN_AUTO_HIDE_SEC, MAX_AUTO_HIDE_SEC),
        offsetXPx = offsetXPx.coerceIn(MIN_OFFSET_X_PX, MAX_OFFSET_X_PX),
        offsetYPx = offsetYPx.coerceIn(MIN_OFFSET_Y_PX, MAX_OFFSET_Y_PX),
        compactWidthPx = compactWidthPx.coerceIn(MIN_WIDTH_PX, MAX_WIDTH_PX),
        compactHeightPx = compactHeightPx.coerceIn(MIN_HEIGHT_PX, MAX_HEIGHT_PX),
        glowIntensity = glowIntensity.coerceIn(0f, 1f),
    )

    companion object {
        // Apple Dynamic Island compact specification: 230 x 36.67 pt
        const val APPLE_COMPACT_WIDTH_DP = 230f
        const val APPLE_COMPACT_HEIGHT_DP = 36.67f
        const val APPLE_MINIMAL_WIDTH_DP = 40f
        const val APPLE_MINIMAL_HEIGHT_DP = 36.67f
        const val APPLE_EXPANDED_WIDTH_DP = 371f
        const val APPLE_EXPANDED_CORNER_RADIUS_DP = 44f
        const val APPLE_INNER_MARGIN_DP = 14f

        const val MIN_AUTO_HIDE_SEC = 3
        const val MAX_AUTO_HIDE_SEC = 30
        const val MIN_OFFSET_X_PX = -400
        const val MAX_OFFSET_X_PX = 400
        const val MIN_OFFSET_Y_PX = 0
        const val MAX_OFFSET_Y_PX = 400
        const val MIN_WIDTH_PX = 240
        const val MAX_WIDTH_PX = 1080
        const val MIN_HEIGHT_PX = 64
        const val MAX_HEIGHT_PX = 260

        fun defaultsForDensity(density: Float): IslandSettings {
            val safeDensity = density.coerceIn(1f, 4.5f)
            return IslandSettings(
                offsetXPx = 0,
                offsetYPx = (10f * safeDensity).roundToInt(),
                compactWidthPx = (APPLE_COMPACT_WIDTH_DP * safeDensity).roundToInt(),
                compactHeightPx = (APPLE_COMPACT_HEIGHT_DP * safeDensity).roundToInt(),
            ).sanitized()
        }
    }
}

data class IslandUiState(
    val activities: List<IslandActivity> = emptyList(),
    val primaryActivityId: String? = null,
    val isExpanded: Boolean = false,
    val isMinimal: Boolean = false,
    val isAutoHidden: Boolean = false,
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

    val displayMode: IslandDisplayMode
        get() = when {
            activities.isEmpty() && settings.hideWhenIdle -> IslandDisplayMode.HIDDEN
            isAutoHidden && !isExpanded -> IslandDisplayMode.HIDDEN
            isExpanded && primaryActivity != null -> IslandDisplayMode.EXPANDED
            isMinimal && primaryActivity != null -> IslandDisplayMode.MINIMAL
            else -> IslandDisplayMode.COMPACT
        }

    val isVisible: Boolean
        get() = displayMode != IslandDisplayMode.HIDDEN
}
