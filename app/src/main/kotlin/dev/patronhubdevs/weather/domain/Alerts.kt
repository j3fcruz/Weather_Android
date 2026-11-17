package dev.patronhubdevs.weather.domain

import dev.patronhubdevs.weather.core.common.Condition
import dev.patronhubdevs.weather.core.common.TimeFormat
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.common.WeatherCodes
import dev.patronhubdevs.weather.core.datastore.AppSettings

enum class AlertType(val key: String) {
    RAIN("rain"), SEVERE("severe"), TEMPERATURE_HIGH("temp_high"), TEMPERATURE_LOW("temp_low"), DAILY("daily")
}

data class AlertCandidate(val type: AlertType, val title: String, val text: String, val signature: String)

data class SevereHint(val time: Long, val weatherCode: Int)

/**
 * Pure alert logic. Alerts are derived from the forecast model and only when the data is fresh.
 * Open-Meteo provides no official warnings, so "severe" is a model-based advisory and says so.
 */
object WeatherAlertEvaluator {
    const val MAX_DATA_AGE_SEC = 3 * 3600L
    const val DAILY_MAX_DATA_AGE_SEC = 6 * 3600L

    fun evaluate(bundle: WeatherBundle, s: AppSettings, nowSec: Long): List<AlertCandidate> {
        if (nowSec - bundle.fetchedAt > MAX_DATA_AGE_SEC) return emptyList()
        val out = mutableListOf<AlertCandidate>()
        if (s.notifyRain) rain(bundle, nowSec)?.let(out::add)
        if (s.notifySevere) severe(bundle, nowSec)?.let(out::add)
        if (s.tempAlerts) out += temperature(bundle, s)
        return out
    }

    fun rain(b: WeatherBundle, nowSec: Long): AlertCandidate? {
        val cond = WeatherCodes.condition(b.current.weatherCode)
        val raining = (b.current.precipitationMm ?: 0.0) > 0.1 ||
            cond == Condition.RAIN || cond == Condition.DRIZZLE || cond == Condition.THUNDERSTORM
        if (raining) return null
        val first = b.hourly.firstOrNull {
            it.time + 3600 > nowSec && it.time <= nowSec + 3 * 3600 &&
                (it.precipProbability ?: 0) >= 60 && (it.precipitationMm ?: 0.0) >= 0.2
        } ?: return null
        val at = TimeFormat.time(first.time, b.utcOffsetSeconds)
        return AlertCandidate(
            AlertType.RAIN, "Rain approaching",
            "Rain expected around $at (${first.precipProbability}% chance).",
            "rain-${first.time}",
        )
    }

    /** First severe-coded hour in the next 24 h, or null. */
    fun severeHint(b: WeatherBundle, nowSec: Long): SevereHint? =
        b.hourly.firstOrNull { it.time + 3600 > nowSec && it.time <= nowSec + 24 * 3600 && WeatherCodes.isSevere(it.weatherCode) }
            ?.let { SevereHint(it.time, it.weatherCode!!) }

    fun severe(b: WeatherBundle, nowSec: Long): AlertCandidate? {
        val hint = severeHint(b, nowSec) ?: return null
        val day = TimeFormat.localDate(hint.time, b.utcOffsetSeconds)
        return AlertCandidate(
            AlertType.SEVERE, "Severe weather in the forecast",
            "${WeatherCodes.describe(hint.weatherCode)} forecast around ${TimeFormat.time(hint.time, b.utcOffsetSeconds)}. " +
                "Model-based advisory, not an official warning.",
            "severe-${hint.weatherCode}-$day",
        )
    }

    fun temperature(b: WeatherBundle, s: AppSettings): List<AlertCandidate> {
        val out = mutableListOf<AlertCandidate>()
        val days = b.daily.take(2)
        days.firstOrNull { (it.tempMaxC ?: Double.NEGATIVE_INFINITY) >= s.highThresholdC }?.let {
            val day = TimeFormat.localDate(it.date, b.utcOffsetSeconds)
            out += AlertCandidate(
                AlertType.TEMPERATURE_HIGH, "High temperature expected",
                "High of ${Units.temperatureWithUnit(it.tempMaxC, s.temperatureUnit)} on ${TimeFormat.weekday(it.date, b.utcOffsetSeconds)}.",
                "temp-high-$day",
            )
        }
        days.firstOrNull { (it.tempMinC ?: Double.POSITIVE_INFINITY) <= s.lowThresholdC }?.let {
            val day = TimeFormat.localDate(it.date, b.utcOffsetSeconds)
            out += AlertCandidate(
                AlertType.TEMPERATURE_LOW, "Low temperature expected",
                "Low of ${Units.temperatureWithUnit(it.tempMinC, s.temperatureUnit)} on ${TimeFormat.weekday(it.date, b.utcOffsetSeconds)}.",
                "temp-low-$day",
            )
        }
        return out
    }

    fun dailySummary(b: WeatherBundle, s: AppSettings, placeName: String, nowSec: Long): AlertCandidate? {
        if (nowSec - b.fetchedAt > DAILY_MAX_DATA_AGE_SEC) return null
        val today = b.daily.firstOrNull() ?: return null
        val parts = mutableListOf(WeatherCodes.describe(today.weatherCode ?: b.current.weatherCode))
        parts += "High ${Units.temperature(today.tempMaxC, s.temperatureUnit)} / Low ${Units.temperature(today.tempMinC, s.temperatureUnit)}"
        today.precipProbabilityMax?.takeIf { it >= 20 }?.let { parts += "$it% chance of precipitation" }
        return AlertCandidate(
            AlertType.DAILY, "Today in $placeName", parts.joinToString(" · "),
            "daily-${TimeFormat.localDate(today.date, b.utcOffsetSeconds)}",
        )
    }
}
