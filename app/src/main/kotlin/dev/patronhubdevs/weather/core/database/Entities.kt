package dev.patronhubdevs.weather.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subtitle: String?,
    val latitude: Double,
    val longitude: Double,
    val isCurrent: Boolean = false,
    val createdAt: Long,
)

/** Last successful forecast per place, stored as the JSON of WeatherBundle (offline mode + widgets). */
@Entity(
    tableName = "weather_cache",
    foreignKeys = [ForeignKey(entity = PlaceEntity::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE)],
)
data class WeatherCacheEntity(
    @PrimaryKey val placeId: Long,
    val payload: String,
    val fetchedAt: Long,
)

/** Per-widget configuration. placeId == 0 means "follow the app's selected place". */
@Entity(tableName = "widget_config")
data class WidgetConfigEntity(
    @PrimaryKey val appWidgetId: Int,
    val placeId: Long,
    val theme: String,
)
