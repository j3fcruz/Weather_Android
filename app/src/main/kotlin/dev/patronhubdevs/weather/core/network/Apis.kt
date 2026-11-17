package dev.patronhubdevs.weather.core.network

import retrofit2.http.GET
import retrofit2.http.Query

interface ForecastApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String,
        @Query("hourly") hourly: String,
        @Query("daily") daily: String,
        @Query("timezone") timezone: String,
        @Query("forecast_days") forecastDays: Int,
        @Query("forecast_hours") forecastHours: Int,
    ): ForecastResponse
}

interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun airQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String,
        @Query("timezone") timezone: String,
    ): AirQualityResponse
}

interface GeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int,
        @Query("language") language: String,
        @Query("format") format: String,
        @Query("countryCode") countryCode: String? = null,
    ): GeocodingResponse
}

object OpenMeteoParams {
    const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
        "weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,visibility"
    const val HOURLY = "temperature_2m,weather_code,is_day,precipitation_probability,precipitation,snowfall,wind_speed_10m"
    const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max," +
        "precipitation_probability_max,precipitation_sum,rain_sum,snowfall_sum"
    const val AIR_CURRENT = "us_aqi,pm2_5,pm10"
    const val FORECAST_DAYS = 14
    const val FORECAST_HOURS = 48
}
