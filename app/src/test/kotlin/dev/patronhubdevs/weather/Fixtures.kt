package dev.patronhubdevs.weather

import dev.patronhubdevs.weather.domain.CurrentWeather
import dev.patronhubdevs.weather.domain.DailyForecast
import dev.patronhubdevs.weather.domain.HourlyForecast
import dev.patronhubdevs.weather.domain.WeatherBundle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Test-only builders. Production code never uses fixture data. */
object Fixtures {
    const val OFFSET = 3600
    private val zone = ZoneOffset.ofTotalSeconds(OFFSET)

    /** 2026-11-15 14:20 local (UTC+1). */
    val now: Long = LocalDateTime.of(2026, 11, 15, 14, 20).toEpochSecond(zone)
    val hourStart: Long = LocalDateTime.of(2026, 11, 15, 14, 0).toEpochSecond(zone)
    val midnight: Long = LocalDate.of(2026, 11, 15).atStartOfDay().toEpochSecond(zone)

    fun hour(offsetHours: Int, code: Int = 2, prob: Int = 0, mm: Double = 0.0, temp: Double = 10.0) = HourlyForecast(
        time = hourStart + offsetHours * 3600L, temperatureC = temp, weatherCode = code, isDay = true,
        precipProbability = prob, precipitationMm = mm, snowfallCm = 0.0, windSpeedKmh = 10.0,
    )

    fun day(offsetDays: Int, code: Int = 2, max: Double = 12.0, min: Double = 5.0) = DailyForecast(
        date = midnight + offsetDays * 86_400L, weatherCode = code, tempMaxC = max, tempMinC = min,
        sunrise = midnight + offsetDays * 86_400L + 7 * 3600, sunset = midnight + offsetDays * 86_400L + 16 * 3600,
        precipProbabilityMax = 30, precipitationSumMm = 1.2, rainSumMm = 1.2, snowfallSumCm = 0.0,
    )

    fun bundle(
        fetchedAt: Long = now - 600,
        code: Int = 2,
        currentPrecipMm: Double = 0.0,
        hourly: List<HourlyForecast> = (0..23).map { hour(it) },
        daily: List<DailyForecast> = (0..6).map { day(it) },
    ) = WeatherBundle(
        latitude = 52.52, longitude = 13.41, utcOffsetSeconds = OFFSET, timezone = "Europe/Berlin", fetchedAt = fetchedAt,
        current = CurrentWeather(
            time = now, temperatureC = 8.4, feelsLikeC = 6.1, weatherCode = code, isDay = true, humidity = 71,
            windSpeedKmh = 14.0, windDirectionDeg = 250.0, pressureHpa = 1014.0, uvIndex = 1.0, visibilityM = 24_000.0,
            precipitationMm = currentPrecipMm,
        ),
        hourly = hourly, daily = daily,
    )

    const val FORECAST_JSON = """
    {"latitude":52.52,"longitude":13.41,"utc_offset_seconds":3600,"timezone":"Europe/Berlin","unknown_field":1,
     "current":{"time":"2026-11-15T14:15","temperature_2m":8.4,"apparent_temperature":6.1,"relative_humidity_2m":71,
       "is_day":1,"weather_code":2,"pressure_msl":1014.2,"wind_speed_10m":14.0,"wind_direction_10m":250,"wind_gusts_10m":30.2,
       "precipitation":0.0,"uv_index":1.0,"visibility":24140.0},
     "hourly":{"time":["2026-11-15T13:00","2026-11-15T14:00","2026-11-15T15:00","2026-11-15T16:00","2026-11-15T17:00","2026-11-15T18:00"],
       "temperature_2m":[8.0,8.4,8.1,7.5,6.9,6.2],"weather_code":[2,2,3,61,61,3],"is_day":[1,1,1,1,0,0],
       "precipitation_probability":[5,10,40,70,80,20],"precipitation":[0,0,0.1,0.8,1.4,0],"snowfall":[0,0,0,0,0,0],
       "wind_speed_10m":[12,14,15,16,15,12]},
     "daily":{"time":["2026-11-15","2026-11-16","2026-11-17"],"weather_code":[3,61,2],
       "temperature_2m_max":[9.0,8.0,10.0],"temperature_2m_min":[4.0,5.0,3.5],
       "sunrise":["2026-11-15T07:12","2026-11-16T07:14","2026-11-17T07:15"],"sunset":["2026-11-15T16:04","2026-11-16T16:03","2026-11-17T16:01"],
       "uv_index_max":[1.2,1.0,1.4],"precipitation_probability_max":[80,90,20],"precipitation_sum":[2.3,5.1,0.0],
       "rain_sum":[2.3,5.1,0.0],"snowfall_sum":[0,0,0]}}
    """

    const val AIR_JSON = """{"current":{"us_aqi":42,"pm2_5":8.1,"pm10":12.3}}"""
}
