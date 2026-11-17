package dev.patronhubdevs.weather.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.patronhubdevs.weather.core.database.WidgetConfigDao
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.LocationResolver
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.domain.WeatherRepository
import dev.patronhubdevs.weather.domain.WidgetRefresher
import dev.patronhubdevs.weather.sync.RefreshScheduler
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

enum class WidgetTheme(val label: String) {
    DYNAMIC("Dynamic (follows the weather)"),
    SYSTEM("Follow system light/dark"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class WidgetState(
    val appWidgetId: Int,
    val theme: WidgetTheme,
    val place: Place?,
    val bundle: WeatherBundle?,
    val settings: AppSettings,
)

object WidgetRegistry {
    val receivers: List<Class<*>> = listOf(
        SmallWeatherWidgetReceiver::class.java,
        MediumWeatherWidgetReceiver::class.java,
        LargeWeatherWidgetReceiver::class.java,
        HourlyWeatherWidgetReceiver::class.java,
        MinimalWeatherWidgetReceiver::class.java,
    )

    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return receivers.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }
}

/** Widgets read only the Room cache: they work with the app closed and with no network. */
@Singleton
class WidgetDataSource @Inject constructor(
    private val configDao: WidgetConfigDao,
    private val locations: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val settingsRepository: SettingsRepository,
) {
    suspend fun load(appWidgetId: Int): WidgetState {
        val settings = settingsRepository.settings.first()
        val cfg = configDao.get(appWidgetId)
        val place = LocationResolver.resolve(cfg?.placeId ?: 0L, settings.selectedPlaceId, locations.getAll())
        val bundle = place?.let { weatherRepository.cached(it.id) }
        val theme = WidgetTheme.entries.firstOrNull { it.name == cfg?.theme } ?: WidgetTheme.DYNAMIC
        return WidgetState(appWidgetId, theme, place, bundle, settings)
    }
}

@Singleton
class GlanceWidgetRefresher @Inject constructor(@ApplicationContext private val context: Context) : WidgetRefresher {
    override suspend fun updateAll() {
        SmallWeatherWidget().updateAll(context)
        MediumWeatherWidget().updateAll(context)
        LargeWeatherWidget().updateAll(context)
        HourlyWeatherWidget().updateAll(context)
        MinimalWeatherWidget().updateAll(context)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun dataSource(): WidgetDataSource
    fun scheduler(): RefreshScheduler
    fun configDao(): WidgetConfigDao
}

fun Context.widgetEntryPoint(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)
