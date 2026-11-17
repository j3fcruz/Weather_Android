package dev.patronhubdevs.weather.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [PlaceEntity::class, WeatherCacheEntity::class, WidgetConfigEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun weatherCacheDao(): WeatherCacheDao
    abstract fun widgetConfigDao(): WidgetConfigDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "weather.db").build()

    @Provides fun placeDao(db: AppDatabase): PlaceDao = db.placeDao()
    @Provides fun weatherCacheDao(db: AppDatabase): WeatherCacheDao = db.weatherCacheDao()
    @Provides fun widgetConfigDao(db: AppDatabase): WidgetConfigDao = db.widgetConfigDao()
}
