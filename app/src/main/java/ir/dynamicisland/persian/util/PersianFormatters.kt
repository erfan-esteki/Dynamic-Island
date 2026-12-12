package ir.dynamicisland.persian.util

import java.util.Locale

object PersianFormatters {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                out.append(persianDigits[ch - '0'])
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }

    fun formatDigits(input: String, language: AppLanguage): String {
        return if (language == AppLanguage.PERSIAN) toPersianDigits(input) else input
    }

    fun formatPercent(value: Int): String {
        val clamped = value.coerceIn(0, 100)
        return "${toPersianDigits(clamped.toString())}٪"
    }

    fun formatPercent(value: Int, language: AppLanguage): String {
        val clamped = value.coerceIn(0, 100)
        return if (language == AppLanguage.PERSIAN) {
            "${toPersianDigits(clamped.toString())}٪"
        } else {
            "$clamped%"
        }
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        return formatDurationSeconds(totalSeconds, AppLanguage.PERSIAN)
    }

    fun formatDurationSeconds(totalSeconds: Long, language: AppLanguage): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        val raw = if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        return formatDigits(raw, language)
    }

    fun formatTemperatureCelsius(tempTenthsCelsius: Int): String {
        return formatTemperatureCelsius(tempTenthsCelsius, AppLanguage.PERSIAN)
    }

    fun formatTemperatureCelsius(tempTenthsCelsius: Int, language: AppLanguage): String {
        val whole = tempTenthsCelsius / 10
        return "${formatDigits(whole.toString(), language)}°C"
    }
}