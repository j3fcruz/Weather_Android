package dev.patronhubdevs.weather.feature.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.TextAlign
import dev.patronhubdevs.weather.AppRoutes
import dev.patronhubdevs.weather.core.common.TimeFormat
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.common.WeatherCodes
import dev.patronhubdevs.weather.core.designsystem.WeatherIcons
import dev.patronhubdevs.weather.domain.WeatherBundle

abstract class BaseWeatherWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val state = context.widgetEntryPoint().dataSource().load(appWidgetId)
        provideContent { Content(state) }
    }

    @Composable
    abstract fun Content(state: WidgetState)
}

private fun txt(color: androidx.glance.unit.ColorProvider, size: Int, bold: Boolean = false, center: Boolean = false) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = if (center) TextAlign.Center else TextAlign.Start)

private fun paletteFor(state: WidgetState): WidgetPalette {
    val c = state.bundle?.current
    return WidgetPalettes.of(state.theme, c?.let { WeatherCodes.condition(it.weatherCode) }, c?.isDay ?: true)
}

private fun updatedLabel(b: WeatherBundle) =
    (if (isStale(b)) "Outdated · " else "") + TimeFormat.time(b.fetchedAt, b.utcOffsetSeconds)

/** 2x2: temperature, condition, icon. */
class SmallWeatherWidget : BaseWeatherWidget() {
    @Composable
    override fun Content(state: WidgetState) {
        val palette = paletteFor(state)
        val b = state.bundle
        WidgetRoot(state, palette, AppRoutes.TODAY) {
            if (b == null) EmptyWidgetContent(state, palette) else {
                val c = b.current
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
                    Image(ImageProvider(WeatherIcons.res(c.weatherCode, c.isDay)), WeatherCodes.describe(c.weatherCode), GlanceModifier.size(40.dp))
                    Text(Units.temperature(c.temperatureC, state.settings.temperatureUnit), style = txt(palette.primary, 32, bold = true), maxLines = 1)
                    Text(WeatherCodes.describe(c.weatherCode), style = txt(palette.secondary, 12, center = true), maxLines = 1)
                    Text(state.place?.name.orEmpty(), style = txt(palette.secondary, 11, center = true), maxLines = 1)
                }
            }
        }
    }
}

/** 4x2: temperature, location, humidity, wind, condition. */
class MediumWeatherWidget : BaseWeatherWidget() {
    @Composable
    override fun Content(state: WidgetState) {
        val palette = paletteFor(state)
        val b = state.bundle
        WidgetRoot(state, palette, AppRoutes.TODAY) {
            if (b == null) EmptyWidgetContent(state, palette) else {
                val c = b.current
                val s = state.settings
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = GlanceModifier.width(88.dp)) {
                        Image(ImageProvider(WeatherIcons.res(c.weatherCode, c.isDay)), WeatherCodes.describe(c.weatherCode), GlanceModifier.size(40.dp))
                        Text(Units.temperature(c.temperatureC, s.temperatureUnit), style = txt(palette.primary, 30, bold = true), maxLines = 1)
                    }
                    Column(modifier = GlanceModifier.defaultWeight().padding(start = 8.dp)) {
                        Text(state.place?.name.orEmpty(), style = txt(palette.primary, 15, bold = true), maxLines = 1)
                        Text(WeatherCodes.describe(c.weatherCode), style = txt(palette.secondary, 12), maxLines = 1)
                        Spacer(GlanceModifier.height(4.dp))
                        Text("Humidity  ${c.humidity?.let { "$it%" } ?: "–"}", style = txt(palette.primary, 12), maxLines = 1)
                        Text("Wind  ${Units.speed(c.windSpeedKmh, s.speedUnit)} ${Units.compass(c.windDirectionDeg).takeIf { c.windDirectionDeg != null }.orEmpty()}", style = txt(palette.primary, 12), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 4x4 (resizable): current weather + hourly strip + upcoming days; content adapts to the size. */
class LargeWeatherWidget : BaseWeatherWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    @Composable
    override fun Content(state: WidgetState) {
        val palette = paletteFor(state)
        val b = state.bundle
        WidgetRoot(state, palette, AppRoutes.FORECAST) {
            if (b == null) EmptyWidgetContent(state, palette) else {
                val size = LocalSize.current
                val s = state.settings
                val c = b.current
                val hourCount = ((size.width.value - 24f) / 46f).toInt().coerceIn(3, 8)
                val dayRows = ((size.height.value - 176f) / 24f).toInt().coerceIn(0, 6)
                val hours = upcomingHours(b).take(hourCount)
                val days = b.daily.drop(1).take(dayRows)
                val today = b.daily.firstOrNull()

                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                        Text(state.place?.name.orEmpty(), style = txt(palette.primary, 14, bold = true), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                        Text(updatedLabel(b), style = txt(palette.secondary, 10), maxLines = 1)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
                        Image(ImageProvider(WeatherIcons.res(c.weatherCode, c.isDay)), WeatherCodes.describe(c.weatherCode), GlanceModifier.size(46.dp))
                        Spacer(GlanceModifier.width(8.dp))
                        Text(Units.temperature(c.temperatureC, s.temperatureUnit), style = txt(palette.primary, 38, bold = true), maxLines = 1)
                        Spacer(GlanceModifier.width(10.dp))
                        Column {
                            Text(WeatherCodes.describe(c.weatherCode), style = txt(palette.primary, 13), maxLines = 1)
                            Text("H ${Units.temperature(today?.tempMaxC, s.temperatureUnit)}  L ${Units.temperature(today?.tempMinC, s.temperatureUnit)}", style = txt(palette.secondary, 12), maxLines = 1)
                        }
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    HourStrip(b, hours, state, palette)
                    if (days.isNotEmpty()) Spacer(GlanceModifier.height(6.dp))
                    days.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth().height(24.dp)) {
                            Text(TimeFormat.weekday(d.date, b.utcOffsetSeconds), style = txt(palette.primary, 12), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                            Image(ImageProvider(WeatherIcons.res(d.weatherCode, true)), WeatherCodes.describe(d.weatherCode), GlanceModifier.size(20.dp))
                            Spacer(GlanceModifier.width(8.dp))
                            Text("${Units.temperature(d.tempMinC, s.temperatureUnit)} / ${Units.temperature(d.tempMaxC, s.temperatureUnit)}", style = txt(palette.primary, 12, bold = true), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourStrip(b: WeatherBundle, hours: List<dev.patronhubdevs.weather.domain.HourlyForecast>, state: WidgetState, palette: WidgetPalette, showPrecip: Boolean = false) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        hours.forEach { h ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = GlanceModifier.defaultWeight()) {
                Text(TimeFormat.hour(h.time, b.utcOffsetSeconds), style = txt(palette.secondary, 11), maxLines = 1)
                Image(ImageProvider(WeatherIcons.res(h.weatherCode, h.isDay)), WeatherCodes.describe(h.weatherCode), GlanceModifier.size(26.dp))
                Text(Units.temperature(h.temperatureC, state.settings.temperatureUnit), style = txt(palette.primary, 13, bold = true), maxLines = 1)
                if (showPrecip) {
                    val p = h.precipProbability
                    Text(if (p != null && p >= 20) "$p%" else " ", style = txt(palette.secondary, 10), maxLines = 1)
                }
            }
        }
    }
}

/**
 * Hourly widget. Android app widgets (RemoteViews) cannot host a horizontal scroller, so instead of
 * scrolling the widget shows as many hours as its current width allows; resize it to see more.
 */
class HourlyWeatherWidget : BaseWeatherWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    @Composable
    override fun Content(state: WidgetState) {
        val palette = paletteFor(state)
        val b = state.bundle
        WidgetRoot(state, palette, AppRoutes.FORECAST, padding = 10.dp) {
            if (b == null) EmptyWidgetContent(state, palette) else {
                val size = LocalSize.current
                val count = ((size.width.value - 20f) / 46f).toInt().coerceIn(3, 8)
                Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
                        Text(state.place?.name.orEmpty(), style = txt(palette.primary, 13, bold = true), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                        Text(updatedLabel(b), style = txt(palette.secondary, 10), maxLines = 1)
                    }
                    HourStrip(b, upcomingHours(b).take(count), state, palette, showPrecip = true)
                }
            }
        }
    }
}

/** Transparent, compact, temperature only. */
class MinimalWeatherWidget : BaseWeatherWidget() {
    @Composable
    override fun Content(state: WidgetState) {
        val palette = WidgetPalettes.minimal(state.theme)
        val b = state.bundle
        WidgetRoot(state, palette, AppRoutes.TODAY, padding = 4.dp) {
            Text(
                text = if (b == null) "–" else Units.temperature(b.current.temperatureC, state.settings.temperatureUnit),
                style = txt(palette.primary, 36, bold = true, center = true),
                maxLines = 1,
            )
        }
    }
}
