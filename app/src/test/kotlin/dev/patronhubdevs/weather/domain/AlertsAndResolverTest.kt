package dev.patronhubdevs.weather.domain

import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.datastore.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsAndResolverTest {
    private val now = Fixtures.now
    private val allOn = AppSettings(notifyRain = true, notifySevere = true, tempAlerts = true, highThresholdC = 32.0, lowThresholdC = 0.0)

    private fun hours(vararg over: Pair<Int, dev.patronhubdevs.weather.domain.HourlyForecast>) =
        (0..23).map { h -> over.firstOrNull { it.first == h }?.second ?: Fixtures.hour(h) }

    // ---- rain ----
    @Test fun rainAlertWhenRainLikelySoon() {
        val b = Fixtures.bundle(hourly = hours(1 to Fixtures.hour(1, code = 61, prob = 80, mm = 1.0)))
        val a = WeatherAlertEvaluator.rain(b, now)
        assertNotNull(a)
        assertEquals(AlertType.RAIN, a!!.type)
        assertTrue(a.text.contains("80%"))
        assertEquals("rain-${Fixtures.hourStart + 3600}", a.signature)
    }

    @Test fun noRainAlertWhenAlreadyRaining() {
        val b = Fixtures.bundle(code = 61, hourly = hours(1 to Fixtures.hour(1, code = 61, prob = 90, mm = 2.0)))
        assertNull(WeatherAlertEvaluator.rain(b, now))
    }

    @Test fun noRainAlertForLowProbabilityOrDrizzleAmounts() {
        assertNull(WeatherAlertEvaluator.rain(Fixtures.bundle(hourly = hours(1 to Fixtures.hour(1, prob = 50, mm = 1.0))), now))
        assertNull(WeatherAlertEvaluator.rain(Fixtures.bundle(hourly = hours(1 to Fixtures.hour(1, prob = 90, mm = 0.05))), now))
    }

    @Test fun noRainAlertBeyondThreeHours() {
        assertNull(WeatherAlertEvaluator.rain(Fixtures.bundle(hourly = hours(6 to Fixtures.hour(6, prob = 90, mm = 2.0))), now))
    }

    // ---- severe ----
    @Test fun severeAdvisoryIsLabelledAsModelBased() {
        val b = Fixtures.bundle(hourly = hours(5 to Fixtures.hour(5, code = 95)))
        val a = WeatherAlertEvaluator.severe(b, now)
        assertNotNull(a)
        assertTrue(a!!.text.contains("not an official warning"))
        assertTrue(a.text.contains("Thunderstorm"))
    }

    @Test fun noSevereAdvisoryWhenNothingSevereWithin24h() {
        assertNull(WeatherAlertEvaluator.severe(Fixtures.bundle(), now))
        val late = Fixtures.bundle(hourly = (0..47).map { Fixtures.hour(it, code = if (it == 30) 95 else 2) })
        assertNull(WeatherAlertEvaluator.severe(late, now))
    }

    // ---- temperature ----
    @Test fun temperatureThresholds() {
        val hot = Fixtures.bundle(daily = listOf(Fixtures.day(0, max = 35.0, min = 20.0), Fixtures.day(1)))
        val cold = Fixtures.bundle(daily = listOf(Fixtures.day(0), Fixtures.day(1, max = 2.0, min = -3.0)))
        assertEquals(listOf(AlertType.TEMPERATURE_HIGH), WeatherAlertEvaluator.temperature(hot, allOn).map { it.type })
        assertEquals(listOf(AlertType.TEMPERATURE_LOW), WeatherAlertEvaluator.temperature(cold, allOn).map { it.type })
        assertTrue(WeatherAlertEvaluator.temperature(Fixtures.bundle(), allOn).isEmpty())
    }

    @Test fun temperatureTextUsesUserUnit() {
        val hot = Fixtures.bundle(daily = listOf(Fixtures.day(0, max = 35.0), Fixtures.day(1)))
        val text = WeatherAlertEvaluator.temperature(hot, allOn.copy(temperatureUnit = TemperatureUnit.FAHRENHEIT)).single().text
        assertTrue(text, text.contains("95°F"))
    }

    // ---- freshness gate ----
    @Test fun staleDataProducesNoAlerts() {
        val stale = Fixtures.bundle(fetchedAt = now - 4 * 3600, hourly = hours(1 to Fixtures.hour(1, code = 95, prob = 90, mm = 3.0)))
        assertTrue(WeatherAlertEvaluator.evaluate(stale, allOn, now).isEmpty())
        val fresh = Fixtures.bundle(hourly = hours(1 to Fixtures.hour(1, code = 95, prob = 90, mm = 3.0)))
        assertTrue(WeatherAlertEvaluator.evaluate(fresh, allOn, now).isNotEmpty())
    }

    @Test fun disabledTogglesProduceNothing() {
        val b = Fixtures.bundle(hourly = hours(1 to Fixtures.hour(1, code = 95, prob = 90, mm = 3.0)))
        assertTrue(WeatherAlertEvaluator.evaluate(b, AppSettings(), now).isEmpty())
    }

    // ---- daily summary ----
    @Test fun dailySummary() {
        val a = WeatherAlertEvaluator.dailySummary(Fixtures.bundle(), AppSettings(), "Berlin", now)
        assertNotNull(a)
        assertEquals("Today in Berlin", a!!.title)
        assertTrue(a.text.contains("High 12° / Low 5°"))
        assertEquals("daily-2026-11-15", a.signature)
        assertNull(WeatherAlertEvaluator.dailySummary(Fixtures.bundle(fetchedAt = now - 7 * 3600), AppSettings(), "Berlin", now))
    }

    // ---- LocationResolver ----
    private val a = Place(1, "A", null, 0.0, 0.0, false)
    private val b = Place(2, "B", null, 0.0, 0.0, true)
    private val c = Place(3, "C", null, 0.0, 0.0, false)

    @Test fun resolverPrecedence() {
        val all = listOf(b, a, c)
        assertEquals(c, LocationResolver.resolve(3, 1, all))      // pinned wins
        assertEquals(a, LocationResolver.resolve(0, 1, all))      // then app selection
        assertEquals(b, LocationResolver.resolve(0, 0, all))      // then device position
        assertEquals(a, LocationResolver.resolve(0, 0, listOf(a, c)))
        assertEquals(b, LocationResolver.resolve(99, 99, all))    // dangling ids fall through
        assertNull(LocationResolver.resolve(0, 0, emptyList()))
    }
}
