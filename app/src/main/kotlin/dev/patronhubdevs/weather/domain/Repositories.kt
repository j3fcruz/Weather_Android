package dev.patronhubdevs.weather.domain

import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.database.PlaceDao
import dev.patronhubdevs.weather.core.database.PlaceEntity
import dev.patronhubdevs.weather.core.database.WeatherCacheDao
import dev.patronhubdevs.weather.core.database.WeatherCacheEntity
import dev.patronhubdevs.weather.core.network.GeocodingApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

fun PlaceEntity.toPlace() = Place(id, name, subtitle, latitude, longitude, isCurrent)

@Singleton
class WeatherRepository @Inject constructor(
    private val provider: WeatherProvider,
    private val cacheDao: WeatherCacheDao,
    private val json: Json,
) {
    val providerInfo: ProviderInfo get() = provider.info

    fun observe(placeId: Long): Flow<WeatherBundle?> = cacheDao.observe(placeId).map { it?.decode() }

    suspend fun cached(placeId: Long): WeatherBundle? = cacheDao.get(placeId)?.decode()

    /** Fetches fresh data and writes it to the cache. On failure the existing cache is left untouched. */
    suspend fun refresh(place: Place): Result<WeatherBundle> = try {
        val bundle = provider.fetch(place.latitude, place.longitude)
        cacheDao.upsert(WeatherCacheEntity(place.id, json.encodeToString(bundle), bundle.fetchedAt))
        Result.success(bundle)
    } catch (e: CancellationException) {
        throw e
    } catch (e: WeatherException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(WeatherException(WeatherException.Kind.UNKNOWN, e.message ?: "Unknown error", e))
    }

    private fun WeatherCacheEntity.decode(): WeatherBundle? =
        try { json.decodeFromString<WeatherBundle>(payload) } catch (e: SerializationException) { null }
}

@Singleton
class LocationRepository @Inject constructor(
    private val dao: PlaceDao,
    private val geocodingApi: GeocodingApi,
) {
    fun observePlaces(): Flow<List<Place>> = dao.observeAll().map { list -> list.map { it.toPlace() } }
    suspend fun getAll(): List<Place> = dao.getAll().map { it.toPlace() }
    suspend fun get(id: Long): Place? = dao.get(id)?.toPlace()

    /**
     * Understands "Sta. Rosa, Laguna, Philippines", "sto tomas batangas", plain "Cebu", etc.
     * The geocoder only matches a single place name, so qualifiers (province/region/country) are applied here.
     */
    suspend fun search(query: String): Result<List<PlaceSearchResult>> {
        val attempts = PlaceQuery.candidates(query)
        if (attempts.isEmpty()) return Result.success(emptyList())
        val language = Locale.getDefault().language
        return try {
            for (attempt in attempts) {
                val code = PlaceQuery.countryCode(attempt.qualifiers)
                var hits = fetch(attempt.name, language, code)
                if (hits.isEmpty() && code != null) hits = fetch(attempt.name, language, null)
                val ranked = PlaceQuery.rank(hits, attempt.name, attempt.qualifiers)
                if (ranked.isNotEmpty()) return Result.success(ranked)
            }
            Result.success(emptyList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(WeatherException(WeatherException.Kind.NETWORK, "Network unavailable", e))
        } catch (e: HttpException) {
            Result.failure(WeatherException(WeatherException.Kind.SERVER, "Search service error (${e.code()})", e))
        } catch (e: SerializationException) {
            Result.failure(WeatherException(WeatherException.Kind.INVALID_DATA, "Unexpected response", e))
        }
    }

    private suspend fun fetch(name: String, language: String, countryCode: String?): List<GeoHit> =
        geocodingApi.search(name, 100, language, "json", countryCode).results.orEmpty().mapNotNull { r ->
            GeoHit(
                name = r.name ?: return@mapNotNull null,
                latitude = r.latitude ?: return@mapNotNull null,
                longitude = r.longitude ?: return@mapNotNull null,
                admins = listOfNotNull(r.admin1, r.admin2, r.admin3, r.admin4),
                country = r.country, countryCode = r.countryCode, population = r.population,
            )
        }

    /** Adds the place, or returns the id of an existing saved place within ~1 km (neighbouring towns stay separate). */
    suspend fun add(result: PlaceSearchResult, nowMillis: Long = System.currentTimeMillis()): Long {
        dao.getAll().firstOrNull {
            !it.isCurrent && abs(it.latitude - result.latitude) < 0.01 && abs(it.longitude - result.longitude) < 0.01
        }?.let { return it.id }
        return dao.insert(PlaceEntity(name = result.name, subtitle = result.subtitle, latitude = result.latitude, longitude = result.longitude, createdAt = nowMillis))
    }

    suspend fun upsertCurrent(latitude: Double, longitude: Double, name: String, subtitle: String?, nowMillis: Long = System.currentTimeMillis()): Long {
        val existing = dao.getCurrent()
        return if (existing == null) {
            dao.insert(PlaceEntity(name = name, subtitle = subtitle, latitude = latitude, longitude = longitude, isCurrent = true, createdAt = nowMillis))
        } else {
            dao.update(existing.copy(name = name, subtitle = subtitle, latitude = latitude, longitude = longitude))
            existing.id
        }
    }

    suspend fun remove(id: Long) = dao.delete(id)
}
