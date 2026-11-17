package dev.patronhubdevs.weather.core

import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.network.AirQualityResponse
import dev.patronhubdevs.weather.core.network.ForecastResponse
import dev.patronhubdevs.weather.core.network.HourlyDto
import dev.patronhubdevs.weather.core.network.OpenMeteoMapper
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class OpenMeteoMapperTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
    private fun forecast() = json.decodeFromString<ForecastResponse>(Fixtures.FORECAST_JSON)
    private fun air() = json.decodeFromString<AirQualityResponse>(Fixtures.AIR_JSON)

    private fun assertInvalid(block: () -> Unit) {
        try { block(); fail("expected INVALID_DATA") } catch (e: WeatherException) { assertEquals(WeatherException.Kind.INVALID_DATA, e.kind) }
    }

    @Test fun mapsCurrentConditions() {
        val b = OpenMeteoMapper.toBundle(forecast(), air(), nowSeconds = 1_000)
        assertEquals(8.4, b.current.temperatureC, 1e-9)
        assertEquals(71, b.current.humidity)
        assertEquals(2, b.current.weatherCode)
        assertTrue(b.current.isDay)
        assertEquals(250.0, b.current.windDirectionDeg!!, 1e-9)
        assertEquals(24140.0, b.current.visibilityM!!, 1e-9)
        assertEquals(3600, b.utcOffsetSeconds)
        assertEquals(1_000, b.fetchedAt)
        assertEquals(Fixtures.now - 300, b.current.time) // 14:15 local
    }

    @Test fun dropsHoursBeforeTheCurrentHour() {
        val b = OpenMeteoMapper.toBundle(forecast(), null, 0)
        assertEquals(5, b.hourly.size)
        assertEquals(Fixtures.hourStart, b.hourly.first().time)
        assertFalse(b.hourly.last().isDay)
        assertEquals(80, b.hourly[3].precipProbability)
    }

    @Test fun mapsDaily() {
        val b = OpenMeteoMapper.toBundle(forecast(), null, 0)
        assertEquals(3, b.daily.size)
        assertEquals(Fixtures.midnight, b.daily[0].date)
        assertEquals(9.0, b.daily[0].tempMaxC!!, 1e-9)
        assertEquals(Fixtures.midnight + 7 * 3600 + 12 * 60, b.daily[0].sunrise)
        assertEquals(90, b.daily[1].precipProbabilityMax)
    }

    @Test fun mapsAirQualityWhenPresentAndOmitsWhenNot() {
        assertEquals(42, OpenMeteoMapper.toBundle(forecast(), air(), 0).airQuality?.usAqi)
        assertNull(OpenMeteoMapper.toBundle(forecast(), null, 0).airQuality)
        assertNull(OpenMeteoMapper.toBundle(forecast(), AirQualityResponse(null), 0).airQuality)
    }

    @Test fun missingOptionalFieldsStayNullInsteadOfBeingInvented() {
        val f = forecast().let { it.copy(current = it.current!!.copy(uvIndex = null, visibility = null, windGusts = null)) }
        val b = OpenMeteoMapper.toBundle(f, null, 0)
        assertNull(b.current.uvIndex)
        assertNull(b.current.visibilityM)
        assertNull(b.current.windGustKmh)
    }

    @Test fun rejectsMissingCurrentBlockOrTemperature() {
        assertInvalid { OpenMeteoMapper.toBundle(forecast().copy(current = null), null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().let { it.copy(current = it.current!!.copy(temperature = null)) }, null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().copy(utcOffsetSeconds = null), null, 0) }
    }

    @Test fun rejectsImplausibleTemperature() {
        assertInvalid { OpenMeteoMapper.toBundle(forecast().let { it.copy(current = it.current!!.copy(temperature = 999.0)) }, null, 0) }
    }

    @Test fun rejectsMismatchedArrayLengths() {
        val f = forecast().let { it.copy(hourly = it.hourly!!.copy(temperature = listOf(1.0, 2.0))) }
        assertInvalid { OpenMeteoMapper.toBundle(f, null, 0) }
    }

    @Test fun toleratesMissingHourlyAndDailyBlocks() {
        val b = OpenMeteoMapper.toBundle(forecast().copy(hourly = null, daily = null), null, 0)
        assertTrue(b.hourly.isEmpty())
        assertTrue(b.daily.isEmpty())
        assertNotNull(b.current)
    }

    @Test fun cachedBundleSurvivesJsonRoundTrip() {
        val b = OpenMeteoMapper.toBundle(forecast(), air(), 5)
        val again = json.decodeFromString<dev.patronhubdevs.weather.domain.WeatherBundle>(json.encodeToString(dev.patronhubdevs.weather.domain.WeatherBundle.serializer(), b))
        assertEquals(b, again)
    }

    @Test fun hourlyDtoDefaultsAreEmpty() {
        assertTrue(HourlyDto().time.isEmpty())
    }
}
