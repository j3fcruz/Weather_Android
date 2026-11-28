package dev.patronhubdevs.weather.feature

import dev.patronhubdevs.weather.core.launcher.DayNight
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayNightTest {
    private val h = 3600L
    private val day0 = 1_800_000_000L - (1_800_000_000L % 86_400L) // a UTC midnight
    private val daylight = (0..2).map { d -> (day0 + d * 86_400L + 6 * h) to (day0 + d * 86_400L + 18 * h) }

    @Test fun insideSunriseSunsetIsDay() = assertTrue(DayNight.isDay(day0 + 86_400L + 12 * h, daylight, 0))
    @Test fun afterSunsetIsNight() = assertFalse(DayNight.isDay(day0 + 86_400L + 20 * h, daylight, 0))
    @Test fun beforeSunriseIsNight() = assertFalse(DayNight.isDay(day0 + 86_400L + 3 * h, daylight, 0))
    @Test fun sunriseIsDayAndSunsetIsNight() {
        assertTrue(DayNight.isDay(day0 + 6 * h, daylight, 0))
        assertFalse(DayNight.isDay(day0 + 18 * h, daylight, 0))
    }

    @Test fun cacheUsedEvenWhenClockFallbackWouldDisagree() {
        // Polar-style late sunrise: cached sunrise 09:00, so 07:00 is night although the clock fallback says day.
        val late = listOf((day0 + 9 * h) to (day0 + 15 * h))
        assertFalse(DayNight.isDay(day0 + 7 * h, late, 0))
    }

    @Test fun staleCacheFallsBackToClock() {
        val farFuture = day0 + 30 * 86_400L
        assertTrue(DayNight.isDay(farFuture + 12 * h, daylight, 0))
        assertFalse(DayNight.isDay(farFuture + 23 * h, daylight, 0))
    }

    @Test fun noCacheFallsBackToLocalClock() {
        assertTrue(DayNight.isDay(day0 + 10 * h, emptyList(), 0))
        assertFalse(DayNight.isDay(day0 + 2 * h, emptyList(), 0))
        // 22:00 UTC is 06:00 at +8 h → day
        assertTrue(DayNight.isDay(day0 + 22 * h, emptyList(), 8 * 3600))
        // negative offset must not break the modulo: 03:00 UTC at -5 h is 22:00 → night
        assertFalse(DayNight.isDay(day0 + 3 * h, emptyList(), -5 * 3600))
    }

    @Test fun invalidSpansAreIgnored() = assertTrue(DayNight.isDay(day0 + 12 * h, listOf((day0 + 20 * h) to (day0 + 5 * h)), 0))
}
