package dev.patronhubdevs.weather.core

import dev.patronhubdevs.weather.core.common.Condition
import dev.patronhubdevs.weather.core.common.SpeedUnit
import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.common.WeatherCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitsAndCodesTest {
    @Test fun celsiusToFahrenheit() {
        assertEquals(32.0, Units.toTemperature(0.0, TemperatureUnit.FAHRENHEIT), 1e-9)
        assertEquals(212.0, Units.toTemperature(100.0, TemperatureUnit.FAHRENHEIT), 1e-9)
        assertEquals(-40.0, Units.toTemperature(-40.0, TemperatureUnit.FAHRENHEIT), 1e-9)
    }

    @Test fun temperatureRoundTrips() {
        assertEquals(21.5, Units.fromTemperature(Units.toTemperature(21.5, TemperatureUnit.FAHRENHEIT), TemperatureUnit.FAHRENHEIT), 1e-9)
    }

    @Test fun formatsTemperatureAndMissing() {
        assertEquals("22°", Units.temperature(21.6, TemperatureUnit.CELSIUS))
        assertEquals("71°", Units.temperature(21.6, TemperatureUnit.FAHRENHEIT))
        assertEquals("–", Units.temperature(null, TemperatureUnit.CELSIUS))
        assertEquals("22°C", Units.temperatureWithUnit(21.6, TemperatureUnit.CELSIUS))
    }

    @Test fun windSpeedUnits() {
        assertEquals("100 km/h", Units.speed(100.0, SpeedUnit.KMH))
        assertEquals("62 mph", Units.speed(100.0, SpeedUnit.MPH))
        assertEquals("–", Units.speed(null, SpeedUnit.KMH))
    }

    @Test fun visibilityUnits() {
        assertEquals("24 km", Units.visibility(24_000.0, SpeedUnit.KMH))
        assertEquals("15 mi", Units.visibility(24_140.0, SpeedUnit.MPH))
    }

    @Test fun compassPoints() {
        assertEquals("N", Units.compass(0.0))
        assertEquals("N", Units.compass(359.0))
        assertEquals("E", Units.compass(90.0))
        assertEquals("S", Units.compass(180.0))
        assertEquals("WSW", Units.compass(250.0))
        assertEquals("–", Units.compass(null))
    }

    @Test fun uvAndAqiLabels() {
        assertEquals("Low", Units.uvLabel(2.0))
        assertEquals("Extreme", Units.uvLabel(12.0))
        assertEquals("Good", Units.aqiLabel(42))
        assertEquals("Hazardous", Units.aqiLabel(400))
    }

    @Test fun weatherCodeMapping() {
        assertEquals(Condition.CLEAR, WeatherCodes.condition(0))
        assertEquals(Condition.RAIN, WeatherCodes.condition(63))
        assertEquals(Condition.SNOW, WeatherCodes.condition(75))
        assertEquals(Condition.THUNDERSTORM, WeatherCodes.condition(96))
        assertEquals(Condition.CLOUDY, WeatherCodes.condition(null))
        assertEquals("Unknown", WeatherCodes.describe(null))
    }

    @Test fun severeCodes() {
        assertTrue(WeatherCodes.isSevere(95))
        assertTrue(WeatherCodes.isSevere(65))
        assertFalse(WeatherCodes.isSevere(61))
        assertFalse(WeatherCodes.isSevere(null))
    }
}
