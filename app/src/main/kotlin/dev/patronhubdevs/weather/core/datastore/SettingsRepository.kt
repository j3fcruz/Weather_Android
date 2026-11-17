package dev.patronhubdevs.weather.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.patronhubdevs.weather.core.common.SpeedUnit
import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.common.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** 0 = nothing chosen yet. */
    val selectedPlaceId: Long = 0L,
    val refreshIntervalMinutes: Int = 60,
    // Notifications are opt-in.
    val notifyRain: Boolean = false,
    val notifySevere: Boolean = false,
    val dailySummary: Boolean = false,
    val dailySummaryHour: Int = 7,
    val tempAlerts: Boolean = false,
    val highThresholdC: Double = 32.0,
    val lowThresholdC: Double = 0.0,
) {
    val anyAlertEnabled: Boolean get() = notifyRain || notifySevere || tempAlerts
    val needsBackgroundPlace: Boolean get() = anyAlertEnabled || dailySummary
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> = context.settingsStore
}

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    /** De-duplication memory so the same alert is not delivered twice. */
    suspend fun alertSignature(key: String): String? = store.data.first()[stringPreferencesKey("alert_$key")]

    suspend fun setAlertSignature(key: String, signature: String) {
        store.edit { it[stringPreferencesKey("alert_$key")] = signature }
    }

    private object K {
        val temp = stringPreferencesKey("temperature_unit")
        val speed = stringPreferencesKey("speed_unit")
        val theme = stringPreferencesKey("theme_mode")
        val selected = longPreferencesKey("selected_place")
        val interval = intPreferencesKey("refresh_interval_min")
        val rain = booleanPreferencesKey("notify_rain")
        val severe = booleanPreferencesKey("notify_severe")
        val daily = booleanPreferencesKey("daily_summary")
        val dailyHour = intPreferencesKey("daily_summary_hour")
        val tempAlerts = booleanPreferencesKey("temp_alerts")
        val high = doublePreferencesKey("high_threshold_c")
        val low = doublePreferencesKey("low_threshold_c")
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: default

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            temperatureUnit = this[K.temp].toEnum(d.temperatureUnit),
            speedUnit = this[K.speed].toEnum(d.speedUnit),
            themeMode = this[K.theme].toEnum(d.themeMode),
            selectedPlaceId = this[K.selected] ?: d.selectedPlaceId,
            refreshIntervalMinutes = this[K.interval] ?: d.refreshIntervalMinutes,
            notifyRain = this[K.rain] ?: d.notifyRain,
            notifySevere = this[K.severe] ?: d.notifySevere,
            dailySummary = this[K.daily] ?: d.dailySummary,
            dailySummaryHour = this[K.dailyHour] ?: d.dailySummaryHour,
            tempAlerts = this[K.tempAlerts] ?: d.tempAlerts,
            highThresholdC = this[K.high] ?: d.highThresholdC,
            lowThresholdC = this[K.low] ?: d.lowThresholdC,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[K.temp] = s.temperatureUnit.name
        this[K.speed] = s.speedUnit.name
        this[K.theme] = s.themeMode.name
        this[K.selected] = s.selectedPlaceId
        this[K.interval] = s.refreshIntervalMinutes
        this[K.rain] = s.notifyRain
        this[K.severe] = s.notifySevere
        this[K.daily] = s.dailySummary
        this[K.dailyHour] = s.dailySummaryHour
        this[K.tempAlerts] = s.tempAlerts
        this[K.high] = s.highThresholdC
        this[K.low] = s.lowThresholdC
    }
}
