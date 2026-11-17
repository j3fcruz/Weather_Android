package dev.patronhubdevs.weather.feature.weather

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.patronhubdevs.weather.core.common.TimeFormat
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.common.WeatherCodes
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.designsystem.AnimatedWeatherIcon
import dev.patronhubdevs.weather.core.designsystem.GlassCard
import dev.patronhubdevs.weather.core.designsystem.WeatherBackground
import dev.patronhubdevs.weather.core.designsystem.WeatherIcons
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.domain.WeatherAlertEvaluator
import dev.patronhubdevs.weather.domain.WeatherBundle
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import kotlin.math.roundToInt

const val ATTRIBUTION_TEXT = "Weather data by Open-Meteo.com"
const val ATTRIBUTION_URL = "https://open-meteo.com/"

@Composable
fun WeatherScreen(viewModel: WeatherViewModel, onOpenLocations: () -> Unit, onOpenForecast: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WeatherContent(state, onRefresh = viewModel::refresh, onOpenLocations = onOpenLocations, onOpenForecast = onOpenForecast)
}

/** Stateless so it can be unit/UI tested with fixtures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherContent(
    state: WeatherUiState,
    onRefresh: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenForecast: () -> Unit,
    nowSeconds: Long = System.currentTimeMillis() / 1000,
) {
    val bundle = state.bundle
    WeatherBackground(
        condition = WeatherCodes.condition(bundle?.current?.weatherCode),
        isDay = bundle?.current?.isDay ?: true,
    ) {
        when {
            state.placesLoaded && state.place == null -> EmptyState(onOpenLocations)
            bundle == null && state.isRefreshing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White) }
            bundle == null -> ErrorState(state.error, onRefresh)
            else -> PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("dashboard"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Header(state, bundle, nowSeconds, onOpenLocations) }
                    state.error?.let { item { StatusBanner(it, bundle) } }
                    WeatherAlertEvaluator.severeHint(bundle, nowSeconds)?.let { hint ->
                        item {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Text("Severe weather in the forecast", fontWeight = FontWeight.Bold)
                                Text(
                                    "${WeatherCodes.describe(hint.weatherCode)} around ${TimeFormat.time(hint.time, bundle.utcOffsetSeconds)}. Model-based advisory, not an official warning.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    item { CurrentBlock(bundle, state.settings) }
                    item { HourlyCard(bundle, state.settings, nowSeconds, onOpenForecast) }
                    item { DetailsGrid(bundle, state.settings) }
                    item { Attribution() }
                }
            }
        }
    }
}

@Composable
private fun Header(state: WeatherUiState, bundle: WeatherBundle, now: Long, onOpenLocations: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpenLocations).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(state.place?.name.orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("Updated ${TimeFormat.relative(now, bundle.fetchedAt)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun StatusBanner(error: WeatherException.Kind, bundle: WeatherBundle) {
    val at = TimeFormat.time(bundle.fetchedAt, bundle.utcOffsetSeconds)
    val text = when (error) {
        WeatherException.Kind.NETWORK -> "You're offline. Showing saved data from $at."
        WeatherException.Kind.SERVER -> "The weather service is unavailable. Showing saved data from $at."
        WeatherException.Kind.INVALID_DATA -> "The service returned unusable data. Showing saved data from $at."
        WeatherException.Kind.UNKNOWN -> "Couldn't refresh. Showing saved data from $at."
    }
    GlassCard(Modifier.fillMaxWidth().testTag("status_banner")) { Text(text, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun CurrentBlock(b: WeatherBundle, s: AppSettings) {
    val c = b.current
    val today = b.daily.firstOrNull()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedWeatherIcon(c.weatherCode, c.isDay, Modifier.size(120.dp))
        Text(Units.temperature(c.temperatureC, s.temperatureUnit), fontSize = 88.sp, fontWeight = FontWeight.Light, modifier = Modifier.testTag("current_temp"))
        Text(WeatherCodes.describe(c.weatherCode), style = MaterialTheme.typography.titleLarge)
        Text(
            buildString {
                append("Feels like ${Units.temperature(c.feelsLikeC, s.temperatureUnit)}")
                if (today != null) append("  ·  H ${Units.temperature(today.tempMaxC, s.temperatureUnit)}  L ${Units.temperature(today.tempMinC, s.temperatureUnit)}")
            },
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun HourlyCard(b: WeatherBundle, s: AppSettings, now: Long, onOpenForecast: () -> Unit) {
    val hours = b.hourly.filter { it.time + 3600 > now }.take(24)
    if (hours.isEmpty()) return
    GlassCard(Modifier.fillMaxWidth().clickable(onClick = onOpenForecast)) {
        Text("Next 24 hours", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(hours, key = { it.time }) { h ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(48.dp).semantics(mergeDescendants = true) {},
                ) {
                    Text(TimeFormat.hour(h.time, b.utcOffsetSeconds), style = MaterialTheme.typography.labelMedium)
                    Image(painterResource(WeatherIcons.res(h.weatherCode, h.isDay)), WeatherCodes.describe(h.weatherCode), Modifier.size(32.dp).padding(vertical = 2.dp))
                    Text(Units.temperature(h.temperatureC, s.temperatureUnit), fontWeight = FontWeight.SemiBold)
                    val p = h.precipProbability
                    Text(if (p != null && p >= 20) "$p%" else " ", style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color(0xFF9CD0FF))
                }
            }
        }
    }
}

private data class Tile(val title: String, val value: String, val sub: String? = null)

@Composable
private fun DetailsGrid(b: WeatherBundle, s: AppSettings) {
    val c = b.current
    val today = b.daily.firstOrNull()
    val tiles = buildList {
        add(Tile("Humidity", c.humidity?.let { "$it%" } ?: "–"))
        add(Tile("Wind", Units.speed(c.windSpeedKmh, s.speedUnit), c.windDirectionDeg?.let { "From ${Units.compass(it)}" }))
        add(Tile("UV index", c.uvIndex?.let { it.roundToInt().toString() } ?: "–", c.uvIndex?.let { Units.uvLabel(it) }))
        add(Tile("Visibility", Units.visibility(c.visibilityM, s.speedUnit)))
        add(Tile("Pressure", Units.pressure(c.pressureHpa)))
        add(
            Tile(
                "Sun",
                "↑ ${today?.sunrise?.let { TimeFormat.time(it, b.utcOffsetSeconds) } ?: "–"}",
                "↓ ${today?.sunset?.let { TimeFormat.time(it, b.utcOffsetSeconds) } ?: "–"}",
            ),
        )
        b.airQuality?.usAqi?.let { add(Tile("Air quality", "AQI $it", Units.aqiLabel(it))) }
        today?.let {
            add(Tile("Precipitation", Units.precipitation(it.precipitationSumMm, s.speedUnit), it.precipProbabilityMax?.let { p -> "$p% chance today" }))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { t ->
                    GlassCard(
                        Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${t.title}: ${t.value} ${t.sub.orEmpty()}" },
                    ) {
                        Text(t.title, style = MaterialTheme.typography.labelMedium)
                        Text(t.value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        if (t.sub != null) Text(t.sub, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun Attribution() {
    val uri = LocalUriHandler.current
    Text(
        ATTRIBUTION_TEXT,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable { uri.openUri(ATTRIBUTION_URL) }.padding(vertical = 12.dp),
    )
}

@Composable
private fun EmptyState(onOpenLocations: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Welcome", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Add a city, or allow location access to see the weather where you are. Approximate location is enough.",
            textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 16.dp),
        )
        Button(onClick = onOpenLocations) { Text("Choose location") }
    }
}

@Composable
private fun ErrorState(error: WeatherException.Kind?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No weather data yet", style = MaterialTheme.typography.headlineSmall)
        Text(
            when (error) {
                WeatherException.Kind.NETWORK -> "You appear to be offline and nothing is saved for this location yet."
                else -> "The weather service didn't return usable data."
            },
            textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 16.dp),
        )
        OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}
