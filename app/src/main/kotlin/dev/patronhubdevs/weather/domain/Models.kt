package dev.patronhubdevs.weather.domain

import kotlinx.serialization.Serializable

/** A saved place. The row with [isCurrent] holds the last known device position. */
data class Place(
    val id: Long,
    val name: String,
    val subtitle: String?,
    val latitude: Double,
    val longitude: Double,
    val isCurrent: Boolean,
)

data class PlaceSearchResult(val name: String, val subtitle: String?, val latitude: Double, val longitude: Double)

/** Everything the app and widgets render. Metric units; times are epoch seconds + [utcOffsetSeconds]. */
@Serializable
data class WeatherBundle(
    val latitude: Double,
    val longitude: Double,
    val utcOffsetSeconds: Int,
    val timezone: String? = null,
    val fetchedAt: Long,
    val current: CurrentWeather,
    val hourly: List<HourlyForecast> = emptyList(),
    val daily: List<DailyForecast> = emptyList(),
    val airQuality: AirQuality? = null,
)

@Serializable
data class CurrentWeather(
    val time: Long,
    val temperatureC: Double,
    val feelsLikeC: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean = true,
    val humidity: Int? = null,
    val windSpeedKmh: Double? = null,
    val windDirectionDeg: Double? = null,
    val windGustKmh: Double? = null,
    val pressureHpa: Double? = null,
    val uvIndex: Double? = null,
    val visibilityM: Double? = null,
    val precipitationMm: Double? = null,
)

@Serializable
data class HourlyForecast(
    val time: Long,
    val temperatureC: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean = true,
    val precipProbability: Int? = null,
    val precipitationMm: Double? = null,
    val snowfallCm: Double? = null,
    val windSpeedKmh: Double? = null,
)

@Serializable
data class DailyForecast(
    val date: Long,
    val weatherCode: Int? = null,
    val tempMaxC: Double? = null,
    val tempMinC: Double? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val uvIndexMax: Double? = null,
    val precipProbabilityMax: Int? = null,
    val precipitationSumMm: Double? = null,
    val rainSumMm: Double? = null,
    val snowfallSumCm: Double? = null,
)

@Serializable
data class AirQuality(val usAqi: Int? = null, val pm25: Double? = null, val pm10: Double? = null)

object LocationResolver {
    /**
     * [preferredId] > 0 wins (widgets pinned to a place); otherwise the app's selected place;
     * otherwise the device-position row; otherwise the first saved place.
     */
    fun resolve(preferredId: Long, selectedId: Long, all: List<Place>): Place? =
        all.firstOrNull { preferredId > 0 && it.id == preferredId }
            ?: all.firstOrNull { selectedId > 0 && it.id == selectedId }
            ?: all.firstOrNull { it.isCurrent }
            ?: all.firstOrNull()
}
