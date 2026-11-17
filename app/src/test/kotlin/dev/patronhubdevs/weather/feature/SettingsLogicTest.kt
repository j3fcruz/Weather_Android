package dev.patronhubdevs.weather.feature

import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.feature.settings.stepThreshold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLogicTest {
    @Test fun thresholdStepsByOneDisplayDegree() {
        assertEquals(33.0, stepThreshold(32.0, TemperatureUnit.CELSIUS, +1), 1e-9)
        // 32 °C = 89.6 °F → shown as 90 °F → +1 = 91 °F
        assertEquals((91 - 32) * 5.0 / 9.0, stepThreshold(32.0, TemperatureUnit.FAHRENHEIT, +1), 1e-9)
    }

    @Test fun fahrenheitStepsAlwaysMove() {
        var c = 0.0
        val seen = mutableSetOf<Double>()
        repeat(5) { c = stepThreshold(c, TemperatureUnit.FAHRENHEIT, +1); seen += c }
        assertEquals(5, seen.size)
    }

    @Test fun notificationsAreOptInByDefault() {
        val s = AppSettings()
        assertFalse(s.notifyRain || s.notifySevere || s.dailySummary || s.tempAlerts)
        assertFalse(s.needsBackgroundPlace)
        assertTrue(s.copy(dailySummary = true).needsBackgroundPlace)
        assertFalse(s.copy(dailySummary = true).anyAlertEnabled)
    }
}
