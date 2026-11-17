package dev.patronhubdevs.weather.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.patronhubdevs.weather.CountingWidgetRefresher
import dev.patronhubdevs.weather.FakeCacheDao
import dev.patronhubdevs.weather.FakePlaceDao
import dev.patronhubdevs.weather.FakeProvider
import dev.patronhubdevs.weather.FakeWidgetConfigDao
import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.NoGeocoding
import dev.patronhubdevs.weather.RecordingNotifier
import dev.patronhubdevs.weather.core.database.WidgetConfigEntity
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.domain.AlertType
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.PlaceSearchResult
import dev.patronhubdevs.weather.domain.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.ZonedDateTime
import java.time.ZoneId

/** Covers the logic behind the widget/alert refresh job without Android: fetch, cache, widget update, alert de-duplication. */
class BackgroundSyncTest {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var file: File
    private lateinit var settings: SettingsRepository
    private val places = FakePlaceDao()
    private val cache = FakeCacheDao()
    private val widgetConfigs = FakeWidgetConfigDao()
    private val widgets = CountingWidgetRefresher()
    private val notifier = RecordingNotifier()
    private lateinit var locations: LocationRepository

    @Before fun setUp() {
        file = File.createTempFile("settings", ".preferences_pb").also { it.delete() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
        locations = LocationRepository(places, NoGeocoding)
    }

    @After fun tearDown() { scope.coroutineContext[Job]?.cancel(); file.delete() }

    private fun sync(provider: FakeProvider): BackgroundSync {
        val repo = WeatherRepository(provider, cache, Json { ignoreUnknownKeys = true })
        return BackgroundSync(settings, locations, widgetConfigs, repo, WeatherSync(repo), widgets, notifier)
    }

    private val rainSoon = Fixtures.bundle(
        fetchedAt = Fixtures.now,
        hourly = (0..23).map { if (it == 1) Fixtures.hour(1, code = 61, prob = 90, mm = 1.5) else Fixtures.hour(it) },
    )

    @Test fun nothingToDoWithoutWidgetsOrAlerts() = runBlocking {
        val provider = FakeProvider { _, _ -> Fixtures.bundle() }
        locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        assertEquals(BackgroundSync.Outcome.SUCCESS, sync(provider).run(Fixtures.now))
        assertEquals(0, provider.calls)
        assertEquals(0, widgets.calls)
    }

    @Test fun refreshesPlacesUsedByWidgetsThenUpdatesWidgets() = runBlocking {
        val provider = FakeProvider { _, _ -> Fixtures.bundle(fetchedAt = Fixtures.now) }
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        widgetConfigs.upsert(WidgetConfigEntity(appWidgetId = 7, placeId = id, theme = "DYNAMIC"))

        assertEquals(BackgroundSync.Outcome.SUCCESS, sync(provider).run(Fixtures.now))
        assertEquals(1, provider.calls)
        assertNotNull(cache.get(id))
        assertEquals(1, widgets.calls)
    }

    @Test fun widgetPinnedToNoPlaceFollowsAppSelection() = runBlocking {
        val provider = FakeProvider { _, _ -> Fixtures.bundle(fetchedAt = Fixtures.now) }
        locations.add(PlaceSearchResult("A", null, 1.0, 1.0))
        val b = locations.add(PlaceSearchResult("B", null, 50.0, 50.0))
        settings.update { it.copy(selectedPlaceId = b) }
        widgetConfigs.upsert(WidgetConfigEntity(1, placeId = 0, theme = "LIGHT"))

        sync(provider).run(Fixtures.now)
        assertNotNull(cache.get(b))
    }

    @Test fun allFetchesFailingRequestsRetryAndLeavesWidgetsAlone() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        widgetConfigs.upsert(WidgetConfigEntity(7, id, "DYNAMIC"))
        assertEquals(BackgroundSync.Outcome.RETRY, sync(FakeProvider.failing()).run(Fixtures.now))
        assertEquals(0, widgets.calls)      // no refresh loop while offline
        assertNull(cache.get(id))
    }

    @Test fun rainAlertIsDeliveredOncePerSignature() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        settings.update { it.copy(selectedPlaceId = id, notifyRain = true) }
        val job = sync(FakeProvider { _, _ -> rainSoon })

        job.run(Fixtures.now)
        job.run(Fixtures.now + 120)

        assertEquals(1, notifier.delivered.size)
        assertEquals(AlertType.RAIN, notifier.delivered.single().type)
    }

    @Test fun alertIsRetriedLaterWhenNotificationsCannotBePosted() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        settings.update { it.copy(selectedPlaceId = id, notifyRain = true) }
        val job = sync(FakeProvider { _, _ -> rainSoon })

        notifier.canPost = false
        job.run(Fixtures.now)
        assertTrue(notifier.delivered.isEmpty())

        notifier.canPost = true
        job.run(Fixtures.now + 120)
        assertEquals(1, notifier.delivered.size)    // signature wasn't recorded while blocked
    }

    @Test fun noAlertsFromStaleCacheWhenOffline() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        settings.update { it.copy(selectedPlaceId = id, notifyRain = true) }
        sync(FakeProvider { _, _ -> rainSoon }).run(Fixtures.now)           // fills the cache
        notifier.delivered.clear()
        // Much later, offline: cached data is >3 h old so nothing may be announced.
        val later = Fixtures.now + 5 * 3600
        sync(FakeProvider.failing()).run(later)
        assertTrue(notifier.delivered.isEmpty())
    }

    @Test fun dailySummaryDeliveredWhenEnabledAndDataFresh() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        settings.update { it.copy(selectedPlaceId = id, dailySummary = true) }
        sync(FakeProvider { _, _ -> Fixtures.bundle(fetchedAt = Fixtures.now) }).runDailySummary(Fixtures.now)
        assertEquals(AlertType.DAILY, notifier.delivered.single().type)
        assertTrue(notifier.delivered.single().title.contains("Berlin"))
    }

    @Test fun dailySummaryDisabledDoesNothing() = runBlocking {
        val id = locations.add(PlaceSearchResult("Berlin", null, 52.5, 13.4))
        settings.update { it.copy(selectedPlaceId = id) }
        val provider = FakeProvider { _, _ -> Fixtures.bundle() }
        sync(provider).runDailySummary(Fixtures.now)
        assertEquals(0, provider.calls)
        assertTrue(notifier.delivered.isEmpty())
    }

    @Test fun schedulerComputesNextDailyRunDelay() {
        val zone = ZoneId.of("Europe/Berlin")
        val at0600 = ZonedDateTime.of(2026, 11, 15, 6, 0, 0, 0, zone)
        assertEquals(60 * 60 * 1000L, RefreshScheduler.delayUntilHourMillis(7, at0600))
        val at0730 = ZonedDateTime.of(2026, 11, 15, 7, 30, 0, 0, zone)
        assertEquals((23 * 60 + 30) * 60 * 1000L, RefreshScheduler.delayUntilHourMillis(7, at0730))
        val exactly0700 = ZonedDateTime.of(2026, 11, 15, 7, 0, 0, 0, zone)
        assertEquals(24 * 60 * 60 * 1000L, RefreshScheduler.delayUntilHourMillis(7, exactly0700))
    }
}
