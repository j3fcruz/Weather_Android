package dev.patronhubdevs.weather.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.patronhubdevs.weather.sync.RefreshScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Shared lifecycle handling: schedule/cancel background refresh as widgets come and go,
 * request a first refresh when a widget is added, and clean up per-widget configuration.
 */
abstract class BaseWeatherReceiver : GlanceAppWidgetReceiver() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        RefreshScheduler.requestRefreshNow(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        syncSchedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        syncSchedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        receiverScope.launch {
            try {
                val ep = context.widgetEntryPoint()
                appWidgetIds.forEach { ep.configDao().delete(it) }
                ep.scheduler().sync()
            } finally {
                pending.finish()
            }
        }
    }

    private fun syncSchedule(context: Context) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                context.widgetEntryPoint().scheduler().sync()
            } finally {
                pending.finish()
            }
        }
    }
}

class SmallWeatherWidgetReceiver : BaseWeatherReceiver() { override val glanceAppWidget: GlanceAppWidget = SmallWeatherWidget() }
class MediumWeatherWidgetReceiver : BaseWeatherReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWeatherWidget() }
class LargeWeatherWidgetReceiver : BaseWeatherReceiver() { override val glanceAppWidget: GlanceAppWidget = LargeWeatherWidget() }
class HourlyWeatherWidgetReceiver : BaseWeatherReceiver() { override val glanceAppWidget: GlanceAppWidget = HourlyWeatherWidget() }
class MinimalWeatherWidgetReceiver : BaseWeatherReceiver() { override val glanceAppWidget: GlanceAppWidget = MinimalWeatherWidget() }
