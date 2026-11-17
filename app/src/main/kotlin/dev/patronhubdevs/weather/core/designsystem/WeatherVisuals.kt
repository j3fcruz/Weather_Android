package dev.patronhubdevs.weather.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.patronhubdevs.weather.core.common.Condition
import dev.patronhubdevs.weather.core.common.WeatherCodes
import kotlin.math.sin

object WeatherPalette {
    /** Gradients are dark enough for white text (contrast checked against the lightest stop). */
    fun gradient(c: Condition, isDay: Boolean): List<Color> {
        val day = when (c) {
            Condition.CLEAR -> listOf(Color(0xFF2A6FD3), Color(0xFF17479A))
            Condition.PARTLY_CLOUDY -> listOf(Color(0xFF3A6FB8), Color(0xFF23487F))
            Condition.CLOUDY -> listOf(Color(0xFF5A6D83), Color(0xFF39475A))
            Condition.FOG -> listOf(Color(0xFF66768A), Color(0xFF45515F))
            Condition.DRIZZLE, Condition.RAIN -> listOf(Color(0xFF3F5A78), Color(0xFF22344A))
            Condition.SNOW -> listOf(Color(0xFF5A7692), Color(0xFF3D566F))
            Condition.THUNDERSTORM -> listOf(Color(0xFF34385C), Color(0xFF161830))
        }
        return if (isDay) day else day.map { lerp(it, Color(0xFF050A1F), 0.55f) }
    }
}

@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Full-screen condition-driven gradient with a light precipitation animation; content is white-on-glass. */
@Composable
fun WeatherBackground(condition: Condition, isDay: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(WeatherPalette.gradient(condition, isDay)))) {
        PrecipitationOverlay(condition)
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

@Composable
fun PrecipitationOverlay(condition: Condition) {
    val snow = condition == Condition.SNOW
    val wet = condition == Condition.RAIN || condition == Condition.DRIZZLE || condition == Condition.THUNDERSTORM
    if ((!snow && !wet) || reducedMotion()) return
    val transition = rememberInfiniteTransition(label = "precip")
    val progress by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (snow) 7000 else 1300, easing = LinearEasing)),
        label = "progress",
    )
    Canvas(Modifier.fillMaxSize()) {
        val count = if (condition == Condition.DRIZZLE) 24 else 40
        for (i in 0 until count) {
            val seed = ((i * 7919) % 1000) / 1000f
            val x = (((i * 131) % 100) / 100f) * size.width
            val y = ((progress + seed) % 1f) * size.height
            if (snow) {
                drawCircle(Color.White.copy(alpha = 0.65f), 2.5.dp.toPx(), Offset(x + sin((progress + seed) * 6.2832f) * 14.dp.toPx(), y))
            } else {
                drawLine(Color.White.copy(alpha = 0.28f), Offset(x, y), Offset(x - 5.dp.toPx(), y + 16.dp.toPx()), 1.5.dp.toPx())
            }
        }
    }
}

/** Semi-transparent "glass" surface. (True backdrop blur is not available to Compose on all API levels.) */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .then(Modifier.graphicsLayer())
            .padding(16.dp),
        content = content,
    )
}

/** Weather icon with a gentle idle animation (sun rotates, others float). Honors "remove animations". */
@Composable
fun AnimatedWeatherIcon(code: Int?, isDay: Boolean, modifier: Modifier = Modifier, animate: Boolean = true) {
    val resId = WeatherIcons.res(code, isDay)
    val description = WeatherCodes.describe(code)
    if (!animate || reducedMotion()) {
        Image(painterResource(resId), description, modifier)
        return
    }
    val sunny = WeatherCodes.condition(code) == Condition.CLEAR && isDay
    val transition = rememberInfiniteTransition(label = "icon")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "spin")
    val bob by transition.animateFloat(-1f, 1f, infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "bob")
    Image(
        painter = painterResource(resId),
        contentDescription = description,
        modifier = modifier.graphicsLayer {
            if (sunny) rotationZ = spin else translationY = bob * 4.dp.toPx()
        },
    )
}
