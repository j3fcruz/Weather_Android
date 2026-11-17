package dev.patronhubdevs.weather.core

import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.network.AirQualityApi
import dev.patronhubdevs.weather.core.network.ForecastApi
import dev.patronhubdevs.weather.core.network.OpenMeteoProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.CopyOnWriteArrayList

/** Exercises the real Retrofit + serialization + mapper stack against a local mock HTTP server (no internet needed). */
class OpenMeteoProviderIntegrationTest {
    private lateinit var server: MockWebServer
    private val requests = CopyOnWriteArrayList<String>()
    private var forecastResponse: () -> MockResponse = { MockResponse().setBody(Fixtures.FORECAST_JSON) }
    private var airResponse: () -> MockResponse = { MockResponse().setBody(Fixtures.AIR_JSON) }

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request.path.orEmpty()
                return when {
                    request.path.orEmpty().startsWith("/v1/forecast") -> forecastResponse()
                    request.path.orEmpty().startsWith("/v1/air-quality") -> airResponse()
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }

    @After fun tearDown() { runCatching { server.shutdown() } }

    private fun provider(): OpenMeteoProvider {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
        val retrofit = Retrofit.Builder().baseUrl(server.url("/")).client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build()
        return OpenMeteoProvider(retrofit.create(ForecastApi::class.java), retrofit.create(AirQualityApi::class.java))
    }

    private fun expectKind(kind: WeatherException.Kind) {
        try { runBlocking { provider().fetch(52.52, 13.41) }; fail("expected $kind") }
        catch (e: WeatherException) { assertEquals(kind, e.kind) }
    }

    @Test fun fetchesAndMapsForecastAndAirQuality() {
        val b = runBlocking { provider().fetch(52.52, 13.41) }
        assertEquals(8.4, b.current.temperatureC, 1e-9)
        assertEquals(42, b.airQuality?.usAqi)
        assertEquals(3, b.daily.size)
        assertTrue(b.hourly.isNotEmpty())
    }

    @Test fun sendsExpectedQueryParameters() {
        runBlocking { provider().fetch(52.52, 13.41) }
        val forecast = requests.first { it.startsWith("/v1/forecast") }
        listOf("latitude=52.52", "longitude=13.41", "timezone=auto", "forecast_days=14", "forecast_hours=48", "current=", "hourly=", "daily=")
            .forEach { assertTrue("missing $it in $forecast", forecast.contains(it)) }
        assertTrue(requests.any { it.startsWith("/v1/air-quality") && it.contains("us_aqi") })
    }

    @Test fun airQualityFailureDoesNotFailTheRefresh() {
        airResponse = { MockResponse().setResponseCode(500) }
        val b = runBlocking { provider().fetch(52.52, 13.41) }
        assertNull(b.airQuality)
        assertNotNull(b.current)
    }

    @Test fun serverErrorIsReportedAsServer() {
        forecastResponse = { MockResponse().setResponseCode(503) }
        expectKind(WeatherException.Kind.SERVER)
    }

    @Test fun malformedJsonIsReportedAsInvalidData() {
        forecastResponse = { MockResponse().setBody("this is not json") }
        expectKind(WeatherException.Kind.INVALID_DATA)
    }

    @Test fun validJsonWithoutCurrentBlockIsInvalidData() {
        forecastResponse = { MockResponse().setBody("""{"latitude":1.0,"longitude":2.0,"utc_offset_seconds":0}""") }
        expectKind(WeatherException.Kind.INVALID_DATA)
    }

    @Test fun unreachableServerIsReportedAsNetwork() {
        val p = provider()
        server.shutdown()
        try { runBlocking { p.fetch(1.0, 2.0) }; fail("expected NETWORK") }
        catch (e: WeatherException) { assertEquals(WeatherException.Kind.NETWORK, e.kind) }
    }
}
