package dev.patronhubdevs.weather.core

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.patronhubdevs.weather.core.database.AppDatabase
import dev.patronhubdevs.weather.core.database.PlaceEntity
import dev.patronhubdevs.weather.core.database.WeatherCacheEntity
import dev.patronhubdevs.weather.core.database.WidgetConfigEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    private fun place(name: String, current: Boolean = false, at: Long = 1) =
        PlaceEntity(name = name, subtitle = null, latitude = 1.0, longitude = 2.0, isCurrent = current, createdAt = at)

    @Test fun placesAreOrderedCurrentFirstThenByCreation() = runBlocking {
        db.placeDao().insert(place("B", at = 2))
        db.placeDao().insert(place("A", at = 1))
        db.placeDao().insert(place("Here", current = true, at = 3))
        assertEquals(listOf("Here", "A", "B"), db.placeDao().observeAll().first().map { it.name })
        assertEquals("Here", db.placeDao().getCurrent()?.name)
    }

    @Test fun cachePersistsAndIsReplaced() = runBlocking {
        val id = db.placeDao().insert(place("A"))
        db.weatherCacheDao().upsert(WeatherCacheEntity(id, "{\"v\":1}", 10))
        db.weatherCacheDao().upsert(WeatherCacheEntity(id, "{\"v\":2}", 20))
        assertEquals("{\"v\":2}", db.weatherCacheDao().get(id)?.payload)
        assertEquals(20L, db.weatherCacheDao().observe(id).first()?.fetchedAt)
    }

    @Test fun deletingAPlaceRemovesItsCache() = runBlocking {
        val id = db.placeDao().insert(place("A"))
        db.weatherCacheDao().upsert(WeatherCacheEntity(id, "{}", 1))
        db.placeDao().delete(id)
        assertNull(db.weatherCacheDao().get(id))
    }

    @Test fun widgetConfigUpsertReadDelete() = runBlocking {
        db.widgetConfigDao().upsert(WidgetConfigEntity(42, 7, "LIGHT"))
        db.widgetConfigDao().upsert(WidgetConfigEntity(42, 8, "DARK"))
        assertEquals(8L, db.widgetConfigDao().get(42)?.placeId)
        assertEquals(1, db.widgetConfigDao().getAll().size)
        db.widgetConfigDao().delete(42)
        assertNull(db.widgetConfigDao().get(42))
        assertNotNull(db.widgetConfigDao())
    }
}
