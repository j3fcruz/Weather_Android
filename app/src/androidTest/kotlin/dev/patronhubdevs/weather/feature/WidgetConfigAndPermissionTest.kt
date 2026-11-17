package dev.patronhubdevs.weather.feature

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.patronhubdevs.weather.core.common.ThemeMode
import dev.patronhubdevs.weather.core.database.AppDatabase
import dev.patronhubdevs.weather.core.database.PlaceEntity
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.core.designsystem.PatronWeatherTheme
import dev.patronhubdevs.weather.core.location.DeviceLocationProvider
import dev.patronhubdevs.weather.core.network.GeocodingApi
import dev.patronhubdevs.weather.core.network.GeocodingResponse
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.WidgetRefresher
import dev.patronhubdevs.weather.feature.widgets.WidgetConfigScreen
import dev.patronhubdevs.weather.feature.widgets.WidgetConfigViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class WidgetConfigAndPermissionTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val grant: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.ACCESS_COARSE_LOCATION)

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: AppDatabase
    private lateinit var storeFile: File
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var refreshed = 0

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        storeFile = File(context.cacheDir, "cfg-test.preferences_pb").also { it.delete() }
    }

    @After fun tearDown() { db.close(); scope.coroutineContext[Job]?.cancel(); storeFile.delete() }

    private fun viewModel(): WidgetConfigViewModel {
        val geocoding = object : GeocodingApi {
            override suspend fun search(name: String, count: Int, language: String, format: String, countryCode: String?) = GeocodingResponse()
        }
        return WidgetConfigViewModel(
            locations = LocationRepository(db.placeDao(), geocoding),
            settingsRepository = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { storeFile }),
            configDao = db.widgetConfigDao(),
            widgetRefresher = object : WidgetRefresher { override suspend fun updateAll() { refreshed++ } },
            context = context,
        )
    }

    @Test fun savingWritesConfigurationRefreshesWidgetsAndReturnsOk() {
        val placeId = runBlocking { db.placeDao().insert(PlaceEntity(name = "Oslo", subtitle = null, latitude = 59.9, longitude = 10.7, createdAt = 1)) }
        var saved = false
        compose.setContent { PatronWeatherTheme(ThemeMode.LIGHT) { WidgetConfigScreen(viewModel(), appWidgetId = 42) { saved = true } } }

        compose.onNodeWithText("Oslo").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { saved }

        val cfg = runBlocking { db.widgetConfigDao().get(42) }
        assertEquals(placeId, cfg?.placeId)
        assertEquals("DARK", cfg?.theme)
        assertTrue(refreshed >= 1)
    }

    @Test fun cancelledConfigurationWritesNothing() {
        compose.setContent { PatronWeatherTheme(ThemeMode.LIGHT) { WidgetConfigScreen(viewModel(), appWidgetId = 43) {} } }
        assertNull(runBlocking { db.widgetConfigDao().get(43) })
    }

    @Test fun locationPermissionIsDetectedWhenGranted() {
        val provider = DeviceLocationProvider(context)
        assertTrue(provider.hasPermission())
        assertFalse(provider.hasPreciseLocation())   // only coarse was granted: approximate location must be enough
    }

    @Test fun noPermissionMeansNoLocationAndNoCrash() = runBlocking {
        val denying = object : ContextWrapper(context) {
            override fun checkPermission(permission: String, pid: Int, uid: Int) = PackageManager.PERMISSION_DENIED
            override fun checkSelfPermission(permission: String) = PackageManager.PERMISSION_DENIED
        }
        val provider = DeviceLocationProvider(denying)
        assertFalse(provider.hasPermission())
        assertNull(provider.currentFix())
    }
}
