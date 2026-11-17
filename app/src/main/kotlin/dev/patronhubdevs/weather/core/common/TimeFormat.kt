package dev.patronhubdevs.weather.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * All forecast timestamps are stored as epoch seconds plus the location's UTC offset,
 * so times always display in the *forecast location's* local time.
 */
object TimeFormat {
    fun toEpoch(local: LocalDateTime, offsetSeconds: Int): Long =
        local.toEpochSecond(ZoneOffset.ofTotalSeconds(offsetSeconds))

    fun at(epochSeconds: Long, offsetSeconds: Int): OffsetDateTime =
        Instant.ofEpochSecond(epochSeconds).atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds))

    fun localDate(epochSeconds: Long, offsetSeconds: Int): LocalDate = at(epochSeconds, offsetSeconds).toLocalDate()

    fun time(epochSeconds: Long, offsetSeconds: Int, locale: Locale = Locale.getDefault()): String =
        at(epochSeconds, offsetSeconds).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))

    fun hour(epochSeconds: Long, offsetSeconds: Int, locale: Locale = Locale.getDefault()): String {
        val pattern = if (uses12Hour(locale)) "h a" else "HH"
        return at(epochSeconds, offsetSeconds).format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    fun weekday(epochSeconds: Long, offsetSeconds: Int, locale: Locale = Locale.getDefault()): String =
        at(epochSeconds, offsetSeconds).format(DateTimeFormatter.ofPattern("EEE", locale))

    fun shortDate(epochSeconds: Long, offsetSeconds: Int, locale: Locale = Locale.getDefault()): String =
        at(epochSeconds, offsetSeconds).format(DateTimeFormatter.ofPattern("d MMM", locale))

    fun isSameDay(a: Long, b: Long, offsetSeconds: Int): Boolean = localDate(a, offsetSeconds) == localDate(b, offsetSeconds)

    private fun uses12Hour(locale: Locale): Boolean {
        val p = DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale)
        return p.contains('a')
    }

    /** "just now", "12 min ago", "3 h ago", "2 d ago". */
    fun relative(nowSeconds: Long, thenSeconds: Long): String {
        val d = (nowSeconds - thenSeconds).coerceAtLeast(0)
        return when {
            d < 90 -> "just now"
            d < 3600 -> "${d / 60} min ago"
            d < 86_400 -> "${d / 3600} h ago"
            else -> "${d / 86_400} d ago"
        }
    }
}
