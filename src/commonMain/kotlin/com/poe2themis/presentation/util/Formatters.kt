package com.poe2themis.presentation.util

import com.poe2themis.platform.localTimezoneOffsetSeconds
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

object Formatters {

    fun formatPercent(value: Double, withSign: Boolean = false): String {
        val formatted = "${formatDecimal(value, maxDecimals = 2)}%"
        return if (withSign && value > 0) "+$formatted" else formatted
    }

    fun formatRate(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return "—"
        return when {
            value >= 10.0 -> formatDecimal(value, maxDecimals = 2)
            value >= 0.01 -> formatDecimal(value, maxDecimals = 4)
            else -> formatDecimal(value, maxDecimals = 6)
        }
    }

    /**
     * Converts a directed conversion rate `1 unit of FROM -> rate units of TO`
     * into a human-friendly ratio pair `(fromAmount, toAmount)` with the smaller side normalized to 1.
     */
    fun formatRatioPair(rate: Double): Pair<String, String> {
        if (!rate.isFinite() || rate <= 0.0) return "—" to "—"
        return if (rate >= 1.0) {
            "1" to formatRate(rate)
        } else {
            formatRate(1.0 / rate) to "1"
        }
    }

    fun formatVolume(value: Long): String = formatGroupedLong(value)

    fun formatCompactCurrency(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return "—"
        return when {
            value >= 1_000_000.0 -> "${formatDecimal(value / 1_000_000.0, maxDecimals = 2)}M"
            value >= 10_000.0 -> "${formatDecimal(value / 1_000.0, maxDecimals = 2)}K"
            value >= 100.0 -> formatGroupedLong(value.toLong())
            else -> formatRate(value)
        }
    }

    fun formatUtcHour(epochSeconds: Long?): String {
        if (epochSeconds == null || epochSeconds <= 0L) return "—"
        val dt = civilDateTimeFromEpoch(epochSeconds)
        return "${twoDigits(dt.day)}.${twoDigits(dt.month)} ${twoDigits(dt.hour)}:00 UTC"
    }

    fun formatLocalTime(epochSeconds: Long): String {
        val localSeconds = epochSeconds + localTimezoneOffsetSeconds(epochSeconds)
        val dt = civilDateTimeFromEpoch(localSeconds)
        return "${twoDigits(dt.day)}.${twoDigits(dt.month)} ${twoDigits(dt.hour)}:${twoDigits(dt.minute)}"
    }

    fun formatCountdown(secondsRemaining: Long): String {
        if (secondsRemaining <= 0L) return "сейчас"
        val minutes = secondsRemaining / 60
        val seconds = secondsRemaining % 60
        return "${twoDigits(minutes.toInt())}:${twoDigits(seconds.toInt())}"
    }

    private fun formatDecimal(value: Double, maxDecimals: Int): String {
        if (!value.isFinite()) return "0"
        val negative = value < 0.0
        val absVal = abs(value)
        val factor = 10.0.pow(maxDecimals)
        val scaled = (absVal * factor).roundToLong()
        val factorLong = factor.roundToLong()
        val intPart = scaled / factorLong
        val fracPart = scaled % factorLong

        if (scaled == 0L) return "0"
        val sign = if (negative) "-" else ""
        if (fracPart == 0L || maxDecimals <= 0) {
            return "$sign$intPart"
        }

        val fracStr = fracPart
            .toString()
            .padStart(maxDecimals, '0')
            .trimEnd('0')
        return if (fracStr.isEmpty()) "$sign$intPart" else "$sign$intPart.$fracStr"
    }

    private fun formatGroupedLong(value: Long): String {
        val negative = value < 0L
        val digits = if (value == Long.MIN_VALUE) "9223372036854775808" else abs(value).toString()
        val sb = StringBuilder(digits.length + digits.length / 3 + 1)
        if (negative) sb.append('-')
        for (i in digits.indices) {
            if (i > 0 && (digits.length - i) % 3 == 0) {
                sb.append(',')
            }
            sb.append(digits[i])
        }
        return sb.toString()
    }

    private fun twoDigits(n: Int): String = n.coerceAtLeast(0).toString().padStart(2, '0')

    private data class CivilDateTime(
        val year: Int,
        val month: Int,
        val day: Int,
        val hour: Int,
        val minute: Int,
    )

    /**
     * Алгоритм Howard Hinnant `civil_from_days` для перевода Unix epoch seconds в календарную дату без `java.time`.
     */
    private fun civilDateTimeFromEpoch(epochSeconds: Long): CivilDateTime {
        val days = epochSeconds.floorDiv(86_400L)
        val secOfDay = epochSeconds.mod(86_400L)
        val hour = (secOfDay / 3600L).toInt()
        val minute = ((secOfDay % 3600L) / 60L).toInt()

        val z = days + 719_468L
        val era = (if (z >= 0) z else z - 146_096L) / 146_097L
        val doe = z - era * 146_097L
        val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
        var y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + if (mp < 10L) 3L else -9L).toInt()
        if (m <= 2) y += 1L

        return CivilDateTime(
            year = y.toInt(),
            month = m,
            day = d,
            hour = hour,
            minute = minute,
        )
    }
}
