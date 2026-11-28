package dev.patronhubdevs.weather

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.core.launcher.LauncherIconController
import dev.patronhubdevs.weather.sync.RefreshScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PatronWeatherApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var scheduler: RefreshScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    private data class Plan(val interval: Int, val alerts: Boolean, val daily: Boolean, val dailyHour: Int)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { LauncherIconController.schedule(this@PatronWeatherApp) }
        // Re-plan background work whenever a scheduling-relevant setting changes (and once at startup).
        appScope.launch {
            settingsRepository.settings
                .map { Plan(it.refreshIntervalMinutes, it.anyAlertEnabled, it.dailySummary, it.dailySummaryHour) }
                .distinctUntilChanged()
                .collect { scheduler.sync() }
        }
    }
}
