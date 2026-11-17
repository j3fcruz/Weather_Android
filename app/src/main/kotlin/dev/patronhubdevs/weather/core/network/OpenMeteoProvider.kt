package dev.patronhubdevs.weather.core.network

import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.domain.ProviderInfo
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.domain.WeatherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenMeteoProvider @Inject constructor(
    private val forecastApi: ForecastApi,
    private val airQualityApi: AirQualityApi,
) : WeatherProvider {

    override val info = ProviderInfo(
        name = "Open-Meteo",
        attributionText = "Weather data by Open-Meteo.com",
        attributionUrl = "https://open-meteo.com/",
        supportsAirQuality = true,
        supportsOfficialAlerts = false,
    )

    override suspend fun fetch(latitude: Double, longitude: Double): WeatherBundle = try {
        coroutineScope {
            val forecast = async {
                forecastApi.forecast(
                    latitude, longitude,
                    OpenMeteoParams.CURRENT, OpenMeteoParams.HOURLY, OpenMeteoParams.DAILY,
                    "auto", OpenMeteoParams.FORECAST_DAYS, OpenMeteoParams.FORECAST_HOURS,
                )
            }
            // Air quality is optional: a failure here must not fail the whole refresh.
            val air = async {
                try {
                    airQualityApi.airQuality(latitude, longitude, OpenMeteoParams.AIR_CURRENT, "auto")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
            OpenMeteoMapper.toBundle(forecast.await(), air.await(), System.currentTimeMillis() / 1000)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: WeatherException) {
        throw e
    } catch (e: IOException) {
        throw WeatherException(WeatherException.Kind.NETWORK, "Network unavailable", e)
    } catch (e: HttpException) {
        throw WeatherException(WeatherException.Kind.SERVER, "Weather service error (${e.code()})", e)
    } catch (e: SerializationException) {
        throw WeatherException(WeatherException.Kind.INVALID_DATA, "Unexpected response format", e)
    } catch (e: Exception) {
        throw WeatherException(WeatherException.Kind.UNKNOWN, e.message ?: "Unknown error", e)
    }
}
