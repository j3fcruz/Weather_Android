package harness

import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** Same fixture as Fixtures.FORECAST_JSON, built as DTOs because JSON parsing needs kotlinx.serialization (unavailable offline). */
class HarnessMapperTest {
    private fun forecast() = ForecastResponse(
        latitude = 52.52, longitude = 13.41, utcOffsetSeconds = 3600, timezone = "Europe/Berlin",
        current = CurrentDto(time = "2026-11-15T14:15", temperature = 8.4, apparentTemperature = 6.1, humidity = 71.0, isDay = 1.0,
            weatherCode = 2.0, pressure = 1014.2, windSpeed = 14.0, windDirection = 250.0, windGusts = 30.2, precipitation = 0.0, uvIndex = 1.0, visibility = 24140.0),
        hourly = HourlyDto(
            time = listOf("2026-11-15T13:00","2026-11-15T14:00","2026-11-15T15:00","2026-11-15T16:00","2026-11-15T17:00","2026-11-15T18:00"),
            temperature = listOf(8.0,8.4,8.1,7.5,6.9,6.2), weatherCode = listOf(2.0,2.0,3.0,61.0,61.0,3.0), isDay = listOf(1.0,1.0,1.0,1.0,0.0,0.0),
            precipProbability = listOf(5.0,10.0,40.0,70.0,80.0,20.0), precipitation = listOf(0.0,0.0,0.1,0.8,1.4,0.0),
            snowfall = listOf(0.0,0.0,0.0,0.0,0.0,0.0), windSpeed = listOf(12.0,14.0,15.0,16.0,15.0,12.0)),
        daily = DailyDto(time = listOf("2026-11-15","2026-11-16","2026-11-17"), weatherCode = listOf(3.0,61.0,2.0),
            tempMax = listOf(9.0,8.0,10.0), tempMin = listOf(4.0,5.0,3.5),
            sunrise = listOf("2026-11-15T07:12","2026-11-16T07:14","2026-11-17T07:15"), sunset = listOf("2026-11-15T16:04","2026-11-16T16:03","2026-11-17T16:01"),
            uvIndexMax = listOf(1.2,1.0,1.4), precipProbabilityMax = listOf(80.0,90.0,20.0), precipitationSum = listOf(2.3,5.1,0.0),
            rainSum = listOf(2.3,5.1,0.0), snowfallSum = listOf(0.0,0.0,0.0)))
    private val air = AirQualityResponse(AirCurrentDto(usAqi = 42.0, pm25 = 8.1, pm10 = 12.3))

    private fun assertInvalid(block: () -> Unit) {
        try { block(); fail("expected INVALID_DATA") } catch (e: WeatherException) { assertEquals(WeatherException.Kind.INVALID_DATA, e.kind) }
    }

    @Test fun mapsCurrentConditions() {
        val b = OpenMeteoMapper.toBundle(forecast(), air, 1_000)
        assertEquals(8.4, b.current.temperatureC, 1e-9); assertEquals(71, b.current.humidity); assertEquals(2, b.current.weatherCode)
        assertTrue(b.current.isDay); assertEquals(24140.0, b.current.visibilityM!!, 1e-9); assertEquals(3600, b.utcOffsetSeconds)
        assertEquals(Fixtures.now - 300, b.current.time)
    }
    @Test fun dropsHoursBeforeTheCurrentHour() {
        val b = OpenMeteoMapper.toBundle(forecast(), null, 0)
        assertEquals(5, b.hourly.size); assertEquals(Fixtures.hourStart, b.hourly.first().time)
        assertFalse(b.hourly.last().isDay); assertEquals(80, b.hourly[3].precipProbability)
    }
    @Test fun mapsDaily() {
        val b = OpenMeteoMapper.toBundle(forecast(), null, 0)
        assertEquals(3, b.daily.size); assertEquals(Fixtures.midnight, b.daily[0].date)
        assertEquals(Fixtures.midnight + 7 * 3600 + 12 * 60, b.daily[0].sunrise); assertEquals(90, b.daily[1].precipProbabilityMax)
    }
    @Test fun airQuality() {
        assertEquals(42, OpenMeteoMapper.toBundle(forecast(), air, 0).airQuality?.usAqi)
        assertNull(OpenMeteoMapper.toBundle(forecast(), null, 0).airQuality)
        assertNull(OpenMeteoMapper.toBundle(forecast(), AirQualityResponse(null), 0).airQuality)
    }
    @Test fun missingOptionalFieldsStayNull() {
        val f = forecast().let { it.copy(current = it.current!!.copy(uvIndex = null, visibility = null, windGusts = null)) }
        val b = OpenMeteoMapper.toBundle(f, null, 0)
        assertNull(b.current.uvIndex); assertNull(b.current.visibilityM); assertNull(b.current.windGustKmh)
    }
    @Test fun rejectsInvalid() {
        assertInvalid { OpenMeteoMapper.toBundle(forecast().copy(current = null), null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().let { it.copy(current = it.current!!.copy(temperature = null)) }, null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().copy(utcOffsetSeconds = null), null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().let { it.copy(current = it.current!!.copy(temperature = 999.0)) }, null, 0) }
        assertInvalid { OpenMeteoMapper.toBundle(forecast().let { it.copy(hourly = it.hourly!!.copy(temperature = listOf(1.0, 2.0))) }, null, 0) }
    }
    @Test fun toleratesMissingBlocks() {
        val b = OpenMeteoMapper.toBundle(forecast().copy(hourly = null, daily = null), null, 0)
        assertTrue(b.hourly.isEmpty()); assertTrue(b.daily.isEmpty())
    }
    @Test fun nonHourOffsetTimezone() {  // India +05:30: hour boundaries must follow *local* time, not UTC
        val f = forecast().copy(utcOffsetSeconds = 19800)
        val b = OpenMeteoMapper.toBundle(f, null, 0)
        val local = java.time.LocalDateTime.of(2026, 11, 15, 14, 0).toEpochSecond(java.time.ZoneOffset.ofTotalSeconds(19800))
        assertEquals(local, b.hourly.first().time)
    }
}
