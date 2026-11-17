package dev.patronhubdevs.weather.feature.forecast

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.patronhubdevs.weather.core.common.TimeFormat
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.common.WeatherCodes
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.designsystem.GlassCard
import dev.patronhubdevs.weather.core.designsystem.WeatherBackground
import dev.patronhubdevs.weather.core.designsystem.WeatherIcons
import dev.patronhubdevs.weather.domain.DailyForecast
import dev.patronhubdevs.weather.domain.HourlyForecast
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.feature.weather.Attribution
import dev.patronhubdevs.weather.feature.weather.WeatherViewModel

@Composable
fun ForecastScreen(viewModel: WeatherViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ForecastContent(state.bundle, state.settings)
}

@Composable
fun ForecastContent(bundle: WeatherBundle?, settings: AppSettings, nowSeconds: Long = System.currentTimeMillis() / 1000) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    WeatherBackground(WeatherCodes.condition(bundle?.current?.weatherCode), bundle?.current?.isDay ?: true) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text("Forecast", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp))
            TabRow(selectedTabIndex = tab, containerColor = Color.Transparent, contentColor = Color.White) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Hourly") }, modifier = Modifier.testTag("tab_hourly"))
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Daily") }, modifier = Modifier.testTag("tab_daily"))
            }
            if (bundle == null) {
                Text("No forecast available yet. Pull to refresh on the Today tab.", modifier = Modifier.padding(24.dp), textAlign = TextAlign.Center)
            } else if (tab == 0) {
                HourlyList(bundle, settings, nowSeconds)
            } else {
                DailyList(bundle, settings)
            }
        }
    }
}

@Composable
private fun HourlyList(b: WeatherBundle, s: AppSettings, now: Long) {
    val hours = b.hourly.filter { it.time + 3600 > now }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("hourly_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(hours, key = { it.time }) { h -> HourRow(h, b, s) }
        item { Attribution() }
    }
}

@Composable
private fun HourRow(h: HourlyForecast, b: WeatherBundle, s: AppSettings) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Column(Modifier.width(64.dp)) {
                Text(TimeFormat.hour(h.time, b.utcOffsetSeconds), fontWeight = FontWeight.SemiBold)
                Text(TimeFormat.weekday(h.time, b.utcOffsetSeconds), style = MaterialTheme.typography.labelSmall)
            }
            Image(painterResource(WeatherIcons.res(h.weatherCode, h.isDay)), WeatherCodes.describe(h.weatherCode), Modifier.size(36.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(WeatherCodes.describe(h.weatherCode), style = MaterialTheme.typography.bodyMedium)
                val extras = listOfNotNull(
                    h.precipProbability?.takeIf { it >= 10 }?.let { "$it%" },
                    h.precipitationMm?.takeIf { it > 0.0 }?.let { "Rain ${Units.precipitation(it, s.speedUnit)}" },
                    h.snowfallCm?.takeIf { it > 0.0 }?.let { "Snow ${Units.snowfall(it, s.speedUnit)}" },
                )
                if (extras.isNotEmpty()) Text(extras.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CD0FF))
            }
            Text(Units.temperature(h.temperatureC, s.temperatureUnit), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DailyList(b: WeatherBundle, s: AppSettings) {
    val lo = b.daily.mapNotNull { it.tempMinC }.minOrNull() ?: 0.0
    val hi = b.daily.mapNotNull { it.tempMaxC }.maxOrNull() ?: 1.0
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("daily_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(b.daily.withIndex().toList(), key = { it.value.date }) { (index, d) -> DayRow(d, index == 0, b, s, lo, hi) }
        item { Attribution() }
    }
}

@Composable
private fun DayRow(d: DailyForecast, isToday: Boolean, b: WeatherBundle, s: AppSettings, weekLo: Double, weekHi: Double) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Column(Modifier.width(72.dp)) {
                Text(if (isToday) "Today" else TimeFormat.weekday(d.date, b.utcOffsetSeconds), fontWeight = FontWeight.SemiBold)
                Text(TimeFormat.shortDate(d.date, b.utcOffsetSeconds), style = MaterialTheme.typography.labelSmall)
            }
            Image(painterResource(WeatherIcons.res(d.weatherCode, true)), WeatherCodes.describe(d.weatherCode), Modifier.size(36.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(WeatherCodes.describe(d.weatherCode), style = MaterialTheme.typography.bodySmall)
                val extras = listOfNotNull(
                    d.precipProbabilityMax?.takeIf { it >= 10 }?.let { "$it%" },
                    d.rainSumMm?.takeIf { it > 0.0 }?.let { "Rain ${Units.precipitation(it, s.speedUnit)}" },
                    d.snowfallSumCm?.takeIf { it > 0.0 }?.let { "Snow ${Units.snowfall(it, s.speedUnit)}" },
                )
                if (extras.isNotEmpty()) Text(extras.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CD0FF))
            }
            Text(Units.temperature(d.tempMinC, s.temperatureUnit), Modifier.width(36.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
            RangeBar(d.tempMinC, d.tempMaxC, weekLo, weekHi, Modifier.width(56.dp).padding(horizontal = 6.dp))
            Text(Units.temperature(d.tempMaxC, s.temperatureUnit), Modifier.width(36.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Where today's range sits inside the whole forecast range. */
@Composable
private fun RangeBar(min: Double?, max: Double?, weekLo: Double, weekHi: Double, modifier: Modifier = Modifier) {
    val span = (weekHi - weekLo).coerceAtLeast(0.1)
    val start = (((min ?: weekLo) - weekLo) / span).toFloat().coerceIn(0f, 1f)
    val end = (((max ?: weekHi) - weekLo) / span).toFloat().coerceIn(start, 1f)
    Row(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
        if (start > 0.001f) Spacer(Modifier.weight(start).fillMaxHeight())
        Box(Modifier.weight((end - start).coerceAtLeast(0.02f)).fillMaxHeight().background(Color.White))
        if (end < 0.999f) Spacer(Modifier.weight((1f - end).coerceAtLeast(0.001f)).fillMaxHeight())
    }
}
