package dev.patronhubdevs.weather.core.common

import java.util.Locale
import kotlin.math.roundToInt

enum class TemperatureUnit(val symbol: String) { CELSIUS("°C"), FAHRENHEIT("°F") }
enum class SpeedUnit(val label: String) { KMH("km/h"), MPH("mph") }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Pure unit conversion + formatting. All stored data is metric (°C, km/h, mm, cm, m, hPa). */
object Units {
    fun toTemperature(celsius: Double, unit: TemperatureUnit): Double =
        if (unit == TemperatureUnit.FAHRENHEIT) celsius * 9.0 / 5.0 + 32.0 else celsius

    fun fromTemperature(value: Double, unit: TemperatureUnit): Double =
        if (unit == TemperatureUnit.FAHRENHEIT) (value - 32.0) * 5.0 / 9.0 else value

    fun toSpeed(kmh: Double, unit: SpeedUnit): Double =
        if (unit == SpeedUnit.MPH) kmh * 0.621371 else kmh

    fun temperature(celsius: Double?, unit: TemperatureUnit): String =
        if (celsius == null) "–" else "${toTemperature(celsius, unit).roundToInt()}°"

    fun temperatureWithUnit(celsius: Double?, unit: TemperatureUnit): String =
        if (celsius == null) "–" else "${toTemperature(celsius, unit).roundToInt()}${unit.symbol}"

    fun speed(kmh: Double?, unit: SpeedUnit): String =
        if (kmh == null) "–" else "${toSpeed(kmh, unit).roundToInt()} ${unit.label}"

    /** Imperial wind setting also switches precipitation/visibility to inches/miles. */
    fun precipitation(mm: Double?, unit: SpeedUnit): String {
        if (mm == null) return "–"
        return if (unit == SpeedUnit.MPH) String.format(Locale.getDefault(), "%.2f in", mm / 25.4)
        else if (mm < 10) String.format(Locale.getDefault(), "%.1f mm", mm)
        else String.format(Locale.getDefault(), "%.0f mm", mm)
    }

    fun snowfall(cm: Double?, unit: SpeedUnit): String {
        if (cm == null) return "–"
        return if (unit == SpeedUnit.MPH) String.format(Locale.getDefault(), "%.1f in", cm / 2.54)
        else String.format(Locale.getDefault(), "%.1f cm", cm)
    }

    fun visibility(meters: Double?, unit: SpeedUnit): String {
        if (meters == null) return "–"
        return if (unit == SpeedUnit.MPH) "${(meters / 1609.344).roundToInt()} mi"
        else "${(meters / 1000.0).roundToInt()} km"
    }

    fun pressure(hpa: Double?): String = if (hpa == null) "–" else "${hpa.roundToInt()} hPa"

    private val compassPoints = arrayOf(
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW",
    )

    fun compass(degrees: Double?): String {
        if (degrees == null) return "–"
        val norm = ((degrees % 360.0) + 360.0) % 360.0
        return compassPoints[((norm / 22.5) + 0.5).toInt() % 16]
    }

    fun uvLabel(uv: Double): String = when {
        uv < 3 -> "Low"
        uv < 6 -> "Moderate"
        uv < 8 -> "High"
        uv < 11 -> "Very high"
        else -> "Extreme"
    }

    fun aqiLabel(aqi: Int): String = when {
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Unhealthy for sensitive groups"
        aqi <= 200 -> "Unhealthy"
        aqi <= 300 -> "Very unhealthy"
        else -> "Hazardous"
    }
}
