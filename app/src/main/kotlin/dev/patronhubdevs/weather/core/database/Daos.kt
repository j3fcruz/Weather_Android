package dev.patronhubdevs.weather.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY isCurrent DESC, createdAt ASC")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY isCurrent DESC, createdAt ASC")
    suspend fun getAll(): List<PlaceEntity>

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun get(id: Long): PlaceEntity?

    @Query("SELECT * FROM places WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrent(): PlaceEntity?

    @Insert
    suspend fun insert(place: PlaceEntity): Long

    @Update
    suspend fun update(place: PlaceEntity)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE placeId = :placeId")
    fun observe(placeId: Long): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE placeId = :placeId")
    suspend fun get(placeId: Long): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeatherCacheEntity)
}

@Dao
interface WidgetConfigDao {
    @Query("SELECT * FROM widget_config WHERE appWidgetId = :id")
    suspend fun get(id: Int): WidgetConfigEntity?

    @Query("SELECT * FROM widget_config")
    suspend fun getAll(): List<WidgetConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WidgetConfigEntity)

    @Query("DELETE FROM widget_config WHERE appWidgetId = :id")
    suspend fun delete(id: Int)
}
