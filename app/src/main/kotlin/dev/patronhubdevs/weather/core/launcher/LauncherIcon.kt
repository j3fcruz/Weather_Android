package dev.patronhubdevs.weather.core.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.LocationResolver
import dev.patronhubdevs.weather.domain.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Pure day/night decision, kept free of Android types so it is unit-testable. All times are epoch seconds. */
object DayNight {
    private const val DAY_SECONDS = 86_400L
    const val FALLBACK_DAY_START_HOUR = 6
    const val FALLBACK_NIGHT_START_HOUR = 18

    /**
     * [daylight] holds (sunrise, sunset) pairs from the cached forecast of the selected place.
     * Day = inside any pair. Night = outside every pair while the cache still covers [nowSec].
     * With no usable cache, falls back to local clock time (06:00–18:00 is day).
     */
    fun isDay(nowSec: Long, daylight: List<Pair<Long, Long>>, fallbackOffsetSec: Int): Boolean {
        val spans = daylight.filter { it.second > it.first }
        if (spans.any { nowSec >= it.first && nowSec < it.second }) return true
        val covered = spans.isNotEmpty() &&
            nowSec >= spans.minOf { it.first } - DAY_SECONDS &&
            nowSec <= spans.maxOf { it.second } + DAY_SECONDS
        return if (covered) false else clockIsDay(nowSec, fallbackOffsetSec)
    }

    fun clockIsDay(nowSec: Long, offsetSec: Int): Boolean {
        val hour = (Math.floorMod(nowSec + offsetSec, DAY_SECONDS) / 3600L).toInt()
        return hour in FALLBACK_DAY_START_HOUR until FALLBACK_NIGHT_START_HOUR
    }
}

/**
 * Switches the launcher icon between the sun (day) and moon (night) artwork by enabling exactly one of the two
 * `<activity-alias>` entries in the manifest. Uses DONT_KILL_APP and only touches components whose state must change.
 */
@Singleton
class LauncherIconController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
) {
    suspend fun refresh(nowSec: Long = System.currentTimeMillis() / 1000) {
        val offset = TimeZone.getDefault().getOffset(nowSec * 1000) / 1000
        val isDay = try {
            val s = settingsRepository.settings.first()
            val place = LocationResolver.resolve(0, s.selectedPlaceId, locationRepository.getAll())
            val daylight = place?.let { weatherRepository.cached(it.id) }?.daily.orEmpty()
                .mapNotNull { d -> d.sunrise?.let { r -> d.sunset?.let { s2 -> r to s2 } } }
            DayNight.isDay(nowSec, daylight, offset)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            DayNight.clockIsDay(nowSec, offset)
        }
        apply(context, isDay)
    }

    companion object {
        private const val DAY_ALIAS = "dev.patronhubdevs.weather.LauncherDay"
        private const val NIGHT_ALIAS = "dev.patronhubdevs.weather.LauncherNight"
        const val WORK_NAME = "launcher_icon"

        private fun component(context: Context, cls: String) = ComponentName(context.packageName, cls)

        /** True when the moon icon is the enabled launcher entry. The manifest default is the sun icon. */
        fun isNightIconActive(context: Context): Boolean =
            context.packageManager.getComponentEnabledSetting(component(context, NIGHT_ALIAS)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED

        fun apply(context: Context, isDay: Boolean) {
            if (isNightIconActive(context) == !isDay) return // already correct: no churn
            val pm = context.packageManager
            // Enable the new entry first so there is never a moment without a launcher entry.
            val on = if (isDay) DAY_ALIAS else NIGHT_ALIAS
            val off = if (isDay) NIGHT_ALIAS else DAY_ALIAS
            pm.setComponentEnabledSetting(component(context, on), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(component(context, off), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }

        /** Low-frequency, constraint-free job so the icon follows sunrise/sunset even when the app is closed. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<LauncherIconWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

@HiltWorker
class LauncherIconWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val controller: LauncherIconController,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        controller.refresh()
        return Result.success()
    }
}
