package dev.patronhubdevs.weather

import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.database.PlaceDao
import dev.patronhubdevs.weather.core.database.PlaceEntity
import dev.patronhubdevs.weather.core.database.WeatherCacheDao
import dev.patronhubdevs.weather.core.database.WeatherCacheEntity
import dev.patronhubdevs.weather.core.database.WidgetConfigDao
import dev.patronhubdevs.weather.core.database.WidgetConfigEntity
import dev.patronhubdevs.weather.core.network.GeocodingApi
import dev.patronhubdevs.weather.core.network.GeocodingResponse
import dev.patronhubdevs.weather.domain.AlertCandidate
import dev.patronhubdevs.weather.domain.AlertNotifier
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.ProviderInfo
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.domain.WeatherProvider
import dev.patronhubdevs.weather.domain.WidgetRefresher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePlaceDao : PlaceDao {
    private val rows = MutableStateFlow<List<PlaceEntity>>(emptyList())
    private var nextId = 1L
    private fun sorted(l: List<PlaceEntity>) = l.sortedWith(compareByDescending<PlaceEntity> { it.isCurrent }.thenBy { it.createdAt })
    override fun observeAll(): Flow<List<PlaceEntity>> = rows.map(::sorted)
    override suspend fun getAll() = sorted(rows.value)
    override suspend fun get(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun getCurrent() = rows.value.firstOrNull { it.isCurrent }
    override suspend fun insert(place: PlaceEntity): Long { val id = nextId++; rows.value = rows.value + place.copy(id = id); return id }
    override suspend fun update(place: PlaceEntity) { rows.value = rows.value.map { if (it.id == place.id) place else it } }
    override suspend fun delete(id: Long) { rows.value = rows.value.filterNot { it.id == id } }
}

class FakeCacheDao : WeatherCacheDao {
    val map = MutableStateFlow<Map<Long, WeatherCacheEntity>>(emptyMap())
    override fun observe(placeId: Long): Flow<WeatherCacheEntity?> = map.map { it[placeId] }
    override suspend fun get(placeId: Long) = map.value[placeId]
    override suspend fun upsert(entity: WeatherCacheEntity) { map.value = map.value + (entity.placeId to entity) }
}

class FakeWidgetConfigDao : WidgetConfigDao {
    val rows = mutableMapOf<Int, WidgetConfigEntity>()
    override suspend fun get(id: Int) = rows[id]
    override suspend fun getAll() = rows.values.toList()
    override suspend fun upsert(entity: WidgetConfigEntity) { rows[entity.appWidgetId] = entity }
    override suspend fun delete(id: Int) { rows.remove(id) }
}

class FakeProvider(var behaviour: (Double, Double) -> WeatherBundle) : WeatherProvider {
    var calls = 0
    override val info = ProviderInfo("Fake", "Fake data", "https://example.invalid", false, false)
    override suspend fun fetch(latitude: Double, longitude: Double): WeatherBundle { calls++; return behaviour(latitude, longitude) }

    companion object {
        fun failing(kind: WeatherException.Kind = WeatherException.Kind.NETWORK) =
            FakeProvider { _, _ -> throw WeatherException(kind, "fake failure") }
    }
}

object NoGeocoding : GeocodingApi {
    override suspend fun search(name: String, count: Int, language: String, format: String, countryCode: String?): GeocodingResponse = error("not used in this test")
}

class RecordingNotifier(var canPost: Boolean = true) : AlertNotifier {
    val delivered = mutableListOf<AlertCandidate>()
    override fun notify(place: Place, alert: AlertCandidate): Boolean { if (canPost) delivered += alert; return canPost }
}

class CountingWidgetRefresher : WidgetRefresher {
    var calls = 0
    override suspend fun updateAll() { calls++ }
}
