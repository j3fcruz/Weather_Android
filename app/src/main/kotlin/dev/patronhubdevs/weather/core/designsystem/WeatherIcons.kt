package dev.patronhubdevs.weather.core.designsystem

import androidx.annotation.DrawableRes
import dev.patronhubdevs.weather.R
import dev.patronhubdevs.weather.core.common.Condition
import dev.patronhubdevs.weather.core.common.WeatherCodes

/** One original icon set, shared by the app and the widgets. */
object WeatherIcons {
    @DrawableRes
    fun res(code: Int?, isDay: Boolean): Int = when (WeatherCodes.condition(code)) {
        Condition.CLEAR -> if (isDay) R.drawable.wx_clear_day else R.drawable.wx_clear_night
        Condition.PARTLY_CLOUDY -> if (isDay) R.drawable.wx_partly_day else R.drawable.wx_partly_night
        Condition.CLOUDY -> R.drawable.wx_cloudy
        Condition.FOG -> R.drawable.wx_fog
        Condition.DRIZZLE -> R.drawable.wx_drizzle
        Condition.RAIN -> R.drawable.wx_rain
        Condition.SNOW -> R.drawable.wx_snow
        Condition.THUNDERSTORM -> R.drawable.wx_thunder
    }
}
