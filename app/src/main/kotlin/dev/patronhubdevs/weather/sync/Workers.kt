package dev.patronhubdevs.weather.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.feature.widgets.WidgetRegistry
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backgroundSync: BackgroundSync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (backgroundSync.run()) {
        BackgroundSync.Outcome.SUCCESS -> Result.success()
        // Bounded retries with exponential backoff; the next periodic run tries again anyway.
        BackgroundSync.Outcome.RETRY -> if (runAttemptCount < 3) Result.retry() else Result.success()
    }
}

@HiltWorker
class DailySummaryWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backgroundSync: BackgroundSync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        backgroundSync.runDailySummary()
        return Result.success()
    }
}

/**
 * Battery-friendly scheduling: one periodic job (>= 15 min, network + battery-not-low constraints,
 * WorkManager batches it with other work and respects Doze/standby) that exists only while widgets
 * or alerts need it. No exact alarms, no foreground services, no background location.
 */
@Singleton
class RefreshScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) {
    suspend fun sync() = apply(settingsRepository.settings.first(), WidgetRegistry.hasWidgets(context))

    fun apply(s: AppSettings, hasWidgets: Boolean) {
        val wm = WorkManager.getInstance(context)

        if (hasWidgets || s.anyAlertEnabled) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(s.refreshIntervalMinutes.coerceAtLeast(15).toLong(), TimeUnit.MINUTES)
                .setConstraints(networkConstraints(requireBatteryNotLow = true))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            wm.cancelUniqueWork(PERIODIC)
        }

        if (s.dailySummary) {
            val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayUntilHourMillis(s.dailySummaryHour), TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        } else {
            wm.cancelUniqueWork(DAILY)
        }
    }

    companion object {
        const val PERIODIC = "weather_refresh"
        const val DAILY = "daily_summary"
        const val NOW = "weather_refresh_now"

        private fun networkConstraints(requireBatteryNotLow: Boolean) = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(requireBatteryNotLow)
            .build()

        /** One-off refresh (widget added/configured). KEEP avoids stacking duplicate requests. */
        fun requestRefreshNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<RefreshWorker>()
                .setConstraints(networkConstraints(requireBatteryNotLow = false))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
        }

        fun delayUntilHourMillis(hour: Int, now: ZonedDateTime = ZonedDateTime.now()): Long {
            var next = now.withHour(hour.coerceIn(0, 23)).withMinute(0).withSecond(0).withNano(0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            return Duration.between(now, next).toMillis()
        }
    }
}
