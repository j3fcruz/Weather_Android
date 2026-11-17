package dev.patronhubdevs.weather.feature

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.designsystem.PatronWeatherTheme
import dev.patronhubdevs.weather.core.common.ThemeMode
import dev.patronhubdevs.weather.domain.CurrentWeather
import dev.patronhubdevs.weather.domain.DailyForecast
import dev.patronhubdevs.weather.domain.HourlyForecast
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.feature.forecast.ForecastContent
import dev.patronhubdevs.weather.feature.weather.WeatherContent
import dev.patronhubdevs.weather.feature.weather.WeatherUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests render the stateless screens with fixed inputs (test data only; production never uses it). */
@RunWith(AndroidJUnit4::class)
class DashboardUiTest {
    @get:Rule val rule = createComposeRule()

    private val now = 1_800_000_000L
    private val place = Place(1, "Berlin", "Germany", 52.5, 13.4, false)
    private val bundle = WeatherBundle(
        latitude = 52.5, longitude = 13.4, utcOffsetSeconds = 3600, fetchedAt = now - 300,
        current = CurrentWeather(time = now, temperatureC = 8.4, feelsLikeC = 6.0, weatherCode = 3, humidity = 71, windSpeedKmh = 14.0, windDirectionDeg = 250.0),
        hourly = (0..5).map { HourlyForecast(time = now - now % 3600 + it * 3600L, temperatureC = 8.0 + it, weatherCode = 3, precipProbability = 10 * it) },
        daily = (0..2).map { DailyForecast(date = now - now % 86_400 + it * 86_400L, weatherCode = 61, tempMaxC = 10.0 + it, tempMinC = 3.0, precipProbabilityMax = 60) },
    )

    private fun show(state: WeatherUiState, onRefresh: () -> Unit = {}, onOpenLocations: () -> Unit = {}) = rule.setContent {
        PatronWeatherTheme(ThemeMode.DARK) { WeatherContent(state, onRefresh, onOpenLocations, onOpenForecast = {}, nowSeconds = now) }
    }

    @Test fun showsCurrentTemperatureAndLocation() {
        show(WeatherUiState(place = place, bundle = bundle, placesLoaded = true))
        rule.onNodeWithText("Berlin").assertIsDisplayed()
        rule.onNodeWithTag("current_temp").assertTextEquals("8°")
    }

    @Test fun usesFahrenheitWhenConfigured() {
        show(WeatherUiState(place = place, bundle = bundle, settings = AppSettings(temperatureUnit = TemperatureUnit.FAHRENHEIT), placesLoaded = true))
        rule.onNodeWithTag("current_temp").assertTextEquals("47°")
    }

    @Test fun offlineBannerAppearsWithCachedData() {
        show(WeatherUiState(place = place, bundle = bundle, error = WeatherException.Kind.NETWORK, placesLoaded = true))
        rule.onNodeWithTag("status_banner").assertIsDisplayed()
        rule.onNodeWithTag("current_temp").assertTextEquals("8°")   // cached data still visible
    }

    @Test fun noBannerWhenRefreshSucceeded() {
        show(WeatherUiState(place = place, bundle = bundle, placesLoaded = true))
        rule.onNodeWithTag("status_banner").assertDoesNotExist()
    }

    @Test fun emptyStateOffersLocationChoice() {
        var opened = false
        show(WeatherUiState(placesLoaded = true), onOpenLocations = { opened = true })
        rule.onNodeWithText("Welcome").assertIsDisplayed()
        rule.onNodeWithText("Choose location").performClick()
        assert(opened)
    }

    @Test fun errorStateWithoutCacheOffersRetry() {
        var retried = false
        show(WeatherUiState(place = place, bundle = null, error = WeatherException.Kind.NETWORK, placesLoaded = true), onRefresh = { retried = true })
        rule.onNodeWithText("No weather data yet").assertIsDisplayed()
        rule.onNodeWithText("Try again").performClick()
        assert(retried)
    }

    @Test fun forecastTabsSwitchBetweenHourlyAndDaily() {
        rule.setContent { PatronWeatherTheme(ThemeMode.DARK) { ForecastContent(bundle, AppSettings(), now) } }
        rule.onNodeWithTag("hourly_list").assertIsDisplayed()
        rule.onNodeWithTag("tab_daily").performClick()
        rule.onNodeWithTag("daily_list").assertIsDisplayed()
        rule.onNodeWithText("Today").assertIsDisplayed()
    }
}
