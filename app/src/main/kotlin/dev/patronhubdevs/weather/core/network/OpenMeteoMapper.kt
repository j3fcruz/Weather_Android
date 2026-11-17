package dev.patronhubdevs.weather.core.network

import dev.patronhubdevs.weather.core.common.TimeFormat
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.domain.AirQuality
import dev.patronhubdevs.weather.domain.CurrentWeather
import dev.patronhubdevs.weather.domain.DailyForecast
import dev.patronhubdevs.weather.domain.HourlyForecast
import dev.patronhubdevs.weather.domain.WeatherBundle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Validates an Open-Meteo response and converts it to the domain model. Never invents values. */
object OpenMeteoMapper {

    fun toBundle(forecast: ForecastResponse, air: AirQualityResponse?, nowSeconds: Long): WeatherBundle {
        val offset = forecast.utcOffsetSeconds ?: invalid("missing utc_offset_seconds")
        val lat = forecast.latitude ?: invalid("missing latitude")
        val lon = forecast.longitude ?: invalid("missing longitude")
        val cur = forecast.current ?: invalid("missing current block")
        val temp = cur.temperature ?: invalid("missing current temperature")
        if (temp !in -100.0..70.0) invalid("implausible temperature $temp")
        val curLocal = parseDateTime(cur.time) ?: invalid("bad current time '${cur.time}'")

        val hourStart = TimeFormat.toEpoch(curLocal.truncatedTo(ChronoUnit.HOURS), offset)
        val hourly = mapHourly(forecast.hourly, offset)
            .filter { it.time >= hourStart }
            .take(OpenMeteoParams.FORECAST_HOURS)
        val daily = mapDaily(forecast.daily, offset)

        return WeatherBundle(
            latitude = lat,
            longitude = lon,
            utcOffsetSeconds = offset,
            timezone = forecast.timezone,
            fetchedAt = nowSeconds,
            current = CurrentWeather(
                time = TimeFormat.toEpoch(curLocal, offset),
                temperatureC = temp,
                feelsLikeC = cur.apparentTemperature,
                weatherCode = cur.weatherCode?.toInt(),
                isDay = cur.isDay?.let { it >= 1.0 } ?: true,
                humidity = cur.humidity?.roundToInt()?.takeIf { it in 0..100 },
                windSpeedKmh = cur.windSpeed?.takeIf { it >= 0 },
                windDirectionDeg = cur.windDirection,
                windGustKmh = cur.windGusts?.takeIf { it >= 0 },
                pressureHpa = cur.pressure?.takeIf { it in 800.0..1100.0 },
                uvIndex = cur.uvIndex?.takeIf { it >= 0 },
                visibilityM = cur.visibility?.takeIf { it >= 0 },
                precipitationMm = cur.precipitation?.takeIf { it >= 0 },
            ),
            hourly = hourly,
            daily = daily,
            airQuality = air?.current?.let {
                val aqi = it.usAqi?.roundToInt()?.takeIf { v -> v in 0..500 }
                if (aqi == null && it.pm25 == null && it.pm10 == null) null
                else AirQuality(usAqi = aqi, pm25 = it.pm25, pm10 = it.pm10)
            },
        )
    }

    private fun mapHourly(h: HourlyDto?, offset: Int): List<HourlyForecast> {
        if (h == null || h.time.isEmpty()) return emptyList()
        val n = h.time.size
        fun <T> List<T>.at(i: Int): T? = when {
            isEmpty() -> null
            size != n -> invalid("hourly array length mismatch ($size vs $n)")
            else -> getOrNull(i)
        }
        return (0 until n).mapNotNull { i ->
            val local = parseDateTime(h.time[i]) ?: return@mapNotNull null
            HourlyForecast(
                time = TimeFormat.toEpoch(local, offset),
                temperatureC = h.temperature.at(i),
                weatherCode = h.weatherCode.at(i)?.toInt(),
                isDay = h.isDay.at(i)?.let { it >= 1.0 } ?: true,
                precipProbability = h.precipProbability.at(i)?.roundToInt()?.coerceIn(0, 100),
                precipitationMm = h.precipitation.at(i)?.coerceAtLeast(0.0),
                snowfallCm = h.snowfall.at(i)?.coerceAtLeast(0.0),
                windSpeedKmh = h.windSpeed.at(i)?.coerceAtLeast(0.0),
            )
        }
    }

    private fun mapDaily(d: DailyDto?, offset: Int): List<DailyForecast> {
        if (d == null || d.time.isEmpty()) return emptyList()
        val n = d.time.size
        fun <T> List<T>.at(i: Int): T? = when {
            isEmpty() -> null
            size != n -> invalid("daily array length mismatch ($size vs $n)")
            else -> getOrNull(i)
        }
        return (0 until n).mapNotNull { i ->
            val date = try { LocalDate.parse(d.time[i]) } catch (e: DateTimeParseException) { return@mapNotNull null }
            DailyForecast(
                date = TimeFormat.toEpoch(date.atStartOfDay(), offset),
                weatherCode = d.weatherCode.at(i)?.toInt(),
                tempMaxC = d.tempMax.at(i),
                tempMinC = d.tempMin.at(i),
                sunrise = parseDateTime(d.sunrise.at(i))?.let { TimeFormat.toEpoch(it, offset) },
                sunset = parseDateTime(d.sunset.at(i))?.let { TimeFormat.toEpoch(it, offset) },
                uvIndexMax = d.uvIndexMax.at(i),
                precipProbabilityMax = d.precipProbabilityMax.at(i)?.roundToInt()?.coerceIn(0, 100),
                precipitationSumMm = d.precipitationSum.at(i)?.coerceAtLeast(0.0),
                rainSumMm = d.rainSum.at(i)?.coerceAtLeast(0.0),
                snowfallSumCm = d.snowfallSum.at(i)?.coerceAtLeast(0.0),
            )
        }
    }

    private fun parseDateTime(s: String?): LocalDateTime? =
        if (s == null) null else try { LocalDateTime.parse(s) } catch (e: DateTimeParseException) { null }

    private fun invalid(msg: String): Nothing = throw WeatherException(WeatherException.Kind.INVALID_DATA, msg)
}
