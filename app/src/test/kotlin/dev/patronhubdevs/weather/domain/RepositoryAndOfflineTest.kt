package dev.patronhubdevs.weather.domain

import dev.patronhubdevs.weather.FakeCacheDao
import dev.patronhubdevs.weather.FakePlaceDao
import dev.patronhubdevs.weather.FakeProvider
import dev.patronhubdevs.weather.Fixtures
import dev.patronhubdevs.weather.NoGeocoding
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.sync.WeatherSync
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryAndOfflineTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val place = Place(1, "Berlin", "Germany", 52.52, 13.41, false)

    private fun repo(provider: FakeProvider, cache: FakeCacheDao = FakeCacheDao()) = WeatherRepository(provider, cache, json) to cache

    @Test fun successfulRefreshIsCachedAndObservable() = runBlocking {
        val (repo, _) = repo(FakeProvider { _, _ -> Fixtures.bundle() })
        assertTrue(repo.refresh(place).isSuccess)
        assertEquals(Fixtures.bundle(), repo.cached(place.id))
        assertEquals(Fixtures.bundle(), repo.observe(place.id).first())
    }

    @Test fun failedRefreshKeepsPreviousCache_offlineMode() = runBlocking {
        val cache = FakeCacheDao()
        val good = WeatherRepository(FakeProvider { _, _ -> Fixtures.bundle(fetchedAt = 123) }, cache, json)
        good.refresh(place)

        val offline = WeatherRepository(FakeProvider.failing(WeatherException.Kind.NETWORK), cache, json)
        val result = offline.refresh(place)

        assertTrue(result.isFailure)
        assertEquals(WeatherException.Kind.NETWORK, (result.exceptionOrNull() as WeatherException).kind)
        assertEquals(123L, offline.cached(place.id)?.fetchedAt)   // still served, with its original timestamp
    }

    @Test fun nothingCachedAndOfflineYieldsNullNotFakeData() = runBlocking {
        val (repo, _) = repo(FakeProvider.failing())
        assertTrue(repo.refresh(place).isFailure)
        assertNull(repo.cached(place.id))
    }

    @Test fun corruptCacheIsTreatedAsMissing() = runBlocking {
        val cache = FakeCacheDao()
        cache.upsert(dev.patronhubdevs.weather.core.database.WeatherCacheEntity(place.id, "{not valid", 1))
        assertNull(WeatherRepository(FakeProvider.failing(), cache, json).cached(place.id))
    }

    @Test fun unexpectedExceptionsAreWrapped() = runBlocking {
        val (repo, _) = repo(FakeProvider { _, _ -> throw IllegalStateException("boom") })
        val e = repo.refresh(place).exceptionOrNull() as WeatherException
        assertEquals(WeatherException.Kind.UNKNOWN, e.kind)
    }

    @Test fun syncSkipsNetworkWhenCacheIsFreshEnough() = runBlocking {
        val provider = FakeProvider { _, _ -> Fixtures.bundle(fetchedAt = Fixtures.now) }
        val (repo, _) = repo(provider)
        val sync = WeatherSync(repo)
        sync.refresh(place, maxAgeSec = 0, nowSec = Fixtures.now)                 // forces fetch
        sync.refresh(place, maxAgeSec = 600, nowSec = Fixtures.now + 300)         // fresh: no fetch
        assertEquals(1, provider.calls)
        sync.refresh(place, maxAgeSec = 600, nowSec = Fixtures.now + 601)         // stale: fetch
        assertEquals(2, provider.calls)
    }

    @Test fun locationRepositoryDeduplicatesNearbyPlacesAndKeepsOneCurrentRow() = runBlocking {
        val repo = LocationRepository(FakePlaceDao(), NoGeocoding)
        val a = repo.add(PlaceSearchResult("Berlin", "Germany", 52.52, 13.41), nowMillis = 1)
        val again = repo.add(PlaceSearchResult("Berlin Mitte", "Germany", 52.5205, 13.4105), nowMillis = 2)
        assertEquals(a, again)

        val cur1 = repo.upsertCurrent(10.0, 20.0, "Here", null, nowMillis = 3)
        val cur2 = repo.upsertCurrent(11.0, 21.0, "There", "Land", nowMillis = 4)
        assertEquals(cur1, cur2)
        val all = repo.getAll()
        assertEquals(2, all.size)
        assertTrue(all.first().isCurrent)                       // current location listed first
        assertEquals("There", all.first().name)
        assertNotNull(repo.get(a))
    }

    @Test fun neighbouringTownsFewKmApartAreKeptSeparate() = runBlocking {
        val repo = LocationRepository(FakePlaceDao(), NoGeocoding)
        val santaRosa = repo.add(PlaceSearchResult("Santa Rosa", "Laguna, Philippines", 14.3122, 121.1114), nowMillis = 1)
        val cabuyao = repo.add(PlaceSearchResult("Cabuyao", "Laguna, Philippines", 14.2724, 121.1252), nowMillis = 2)
        assertTrue(santaRosa != cabuyao)
        assertEquals(2, repo.getAll().size)
    }

    @Test fun searchShorterThanTwoCharactersDoesNotHitTheNetwork() = runBlocking {
        val repo = LocationRepository(FakePlaceDao(), NoGeocoding)   // NoGeocoding throws if called
        assertEquals(emptyList<PlaceSearchResult>(), repo.search(" a ").getOrThrow())
    }
}
