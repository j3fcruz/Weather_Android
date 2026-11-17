package dev.patronhubdevs.weather.feature.widgets

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.patronhubdevs.weather.MainActivity
import dev.patronhubdevs.weather.R
import dev.patronhubdevs.weather.core.common.Condition
import dev.patronhubdevs.weather.domain.WeatherBundle

data class WidgetPalette(val background: Int?, val primary: androidx.glance.unit.ColorProvider, val secondary: androidx.glance.unit.ColorProvider)

object WidgetPalettes {
    private val white = Color.White
    private val whiteSoft = Color(0xCCFFFFFF)
    private val inkDay = Color(0xFF14202E)
    private val inkSoftDay = Color(0xFF4A5B70)
    private val softNight = Color(0xFFB4C0D0)

    fun of(theme: WidgetTheme, condition: Condition?, isDay: Boolean): WidgetPalette = when (theme) {
        WidgetTheme.DYNAMIC -> WidgetPalette(dynamicBackground(condition, isDay), ColorProvider(white), ColorProvider(whiteSoft))
        WidgetTheme.LIGHT -> WidgetPalette(R.drawable.bg_widget_light, ColorProvider(inkDay), ColorProvider(inkSoftDay))
        WidgetTheme.DARK -> WidgetPalette(R.drawable.bg_widget_dark, ColorProvider(white), ColorProvider(softNight))
        WidgetTheme.SYSTEM -> WidgetPalette(R.drawable.bg_widget_system, ColorProvider(day = inkDay, night = white), ColorProvider(day = inkSoftDay, night = softNight))
    }

    /** Transparent, text-only palette for the minimal widget. */
    fun minimal(theme: WidgetTheme): WidgetPalette = when (theme) {
        WidgetTheme.LIGHT -> WidgetPalette(null, ColorProvider(inkDay), ColorProvider(inkSoftDay))
        else -> WidgetPalette(null, ColorProvider(white), ColorProvider(whiteSoft))
    }

    fun dynamicBackground(c: Condition?, isDay: Boolean): Int = when (c) {
        Condition.THUNDERSTORM -> R.drawable.bg_widget_storm
        Condition.RAIN, Condition.DRIZZLE -> R.drawable.bg_widget_rain
        Condition.SNOW -> R.drawable.bg_widget_snow
        Condition.FOG -> R.drawable.bg_widget_fog
        Condition.CLOUDY -> R.drawable.bg_widget_cloudy
        else -> if (isDay) R.drawable.bg_widget_clear_day else R.drawable.bg_widget_clear_night
    }
}

/** Root of every widget: dynamic/themed background + tap-to-open. Works for any size. */
@Composable
fun WidgetRoot(state: WidgetState, palette: WidgetPalette, route: String, padding: Dp = 12.dp, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val intent = MainActivity.intent(context, route, state.place?.id ?: 0L)
        .apply { data = Uri.parse("phdweather://widget/${state.appWidgetId}/$route") }
    Box(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground().clickable(actionStartActivity(intent)),
        contentAlignment = Alignment.Center,
    ) {
        palette.background?.let {
            Image(provider = ImageProvider(it), contentDescription = null, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        Box(modifier = GlanceModifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun EmptyWidgetContent(state: WidgetState, palette: WidgetPalette) {
    val (title, body) = when {
        state.place == null -> "No location" to "Open the app to add one"
        else -> "No data yet" to "Waiting for the first update"
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
        Text(title, style = TextStyle(color = palette.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(body, style = TextStyle(color = palette.secondary, fontSize = 11.sp), maxLines = 2)
    }
}

fun isStale(bundle: WeatherBundle, nowSec: Long = System.currentTimeMillis() / 1000): Boolean = nowSec - bundle.fetchedAt > 3 * 3600

/** Hours that have not fully passed yet, starting with the current one. */
fun upcomingHours(bundle: WeatherBundle, nowSec: Long = System.currentTimeMillis() / 1000) =
    bundle.hourly.filter { it.time + 3600 > nowSec }
