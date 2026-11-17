package dev.patronhubdevs.weather.core.network

import retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.patronhubdevs.weather.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    // HTTPS only (cleartext is also disabled in the manifest). No request/response logging: coordinates are personal data.
    @Provides @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "PatronHubDevsWeather/${BuildConfig.VERSION_NAME} (Android)")
                    .build(),
            )
        }
        .build()

    private fun retrofit(client: OkHttpClient, json: Json, baseUrl: String) = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides @Singleton
    fun forecastApi(client: OkHttpClient, json: Json): ForecastApi =
        retrofit(client, json, BuildConfig.FORECAST_BASE_URL).create(ForecastApi::class.java)

    @Provides @Singleton
    fun airQualityApi(client: OkHttpClient, json: Json): AirQualityApi =
        retrofit(client, json, BuildConfig.AIR_QUALITY_BASE_URL).create(AirQualityApi::class.java)

    @Provides @Singleton
    fun geocodingApi(client: OkHttpClient, json: Json): GeocodingApi =
        retrofit(client, json, BuildConfig.GEOCODING_BASE_URL).create(GeocodingApi::class.java)
}
