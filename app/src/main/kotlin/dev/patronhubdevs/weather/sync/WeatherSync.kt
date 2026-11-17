package dev.patronhubdevs.weather.sync

import dev.patronhubdevs.weather.core.database.WidgetConfigDao
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.domain.AlertCandidate
import dev.patronhubdevs.weather.domain.AlertNotifier
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.LocationResolver
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.WeatherAlertEvaluator
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.domain.WeatherRepository
import dev.patronhubdevs.weather.domain.WidgetRefresher
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeatherSync @Inject constructor(private val repository: WeatherRepository) {
    /** Returns the cached bundle if it is younger than [maxAgeSec]; otherwise fetches. */
    suspend fun refresh(
        place: Place,
        maxAgeSec: Long = 0,
        nowSec: Long = System.currentTimeMillis() / 1000,
    ): Result<WeatherBundle> {
        if (maxAgeSec > 0) {
            repository.cached(place.id)?.let { if (nowSec - it.fetchedAt in 0..maxAgeSec) return Result.success(it) }
        }
        return repository.refresh(place)
    }
}

/** The unit of work behind WorkManager: refresh every place that widgets or alerts need, then react. */
@Singleton
class BackgroundSync @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val locations: LocationRepository,
    private val widgetConfigDao: WidgetConfigDao,
    private val weatherRepository: WeatherRepository,
    private val sync: WeatherSync,
    private val widgetRefresher: WidgetRefresher,
    private val notifier: AlertNotifier,
) {
    enum class Outcome { SUCCESS, RETRY }

    suspend fun run(nowSec: Long = System.currentTimeMillis() / 1000): Outcome {
        val s = settingsRepository.settings.first()
        val all = locations.getAll()
        val primary = LocationResolver.resolve(0, s.selectedPlaceId, all)

        val targets = LinkedHashMap<Long, Place>()
        widgetConfigDao.getAll().forEach { cfg ->
            LocationResolver.resolve(cfg.placeId, s.selectedPlaceId, all)?.let { targets[it.id] = it }
        }
        if (s.anyAlertEnabled && primary != null) targets[primary.id] = primary
        if (targets.isEmpty()) return Outcome.SUCCESS

        var anySuccess = false
        var anyFailure = false
        for (place in targets.values) {
            if (sync.refresh(place, maxAgeSec = FRESH_ENOUGH_SEC, nowSec = nowSec).isSuccess) anySuccess = true else anyFailure = true
        }
        // Only touch widgets when something succeeded: avoids refresh loops while offline.
        if (anySuccess) widgetRefresher.updateAll()

        if (s.anyAlertEnabled && primary != null) {
            weatherRepository.cached(primary.id)?.let { bundle ->
                deliver(primary, WeatherAlertEvaluator.evaluate(bundle, s, nowSec))
            }
        }
        return if (anyFailure && !anySuccess) Outcome.RETRY else Outcome.SUCCESS
    }

    suspend fun runDailySummary(nowSec: Long = System.currentTimeMillis() / 1000) {
        val s = settingsRepository.settings.first()
        if (!s.dailySummary) return
        val primary = LocationResolver.resolve(0, s.selectedPlaceId, locations.getAll()) ?: return
        sync.refresh(primary, maxAgeSec = FRESH_ENOUGH_SEC, nowSec = nowSec) // failure is fine: cache is used only if fresh
        val bundle = weatherRepository.cached(primary.id) ?: return
        WeatherAlertEvaluator.dailySummary(bundle, s, primary.name, nowSec)?.let { deliver(primary, listOf(it)) }
    }

    private suspend fun deliver(place: Place, candidates: List<AlertCandidate>) {
        for (c in candidates) {
            val key = c.type.key
            if (settingsRepository.alertSignature(key) == c.signature) continue
            if (notifier.notify(place, c)) settingsRepository.setAlertSignature(key, c.signature)
        }
    }

    private companion object {
        const val FRESH_ENOUGH_SEC = 600L
    }
}
