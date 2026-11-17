package dev.patronhubdevs.weather.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.patronhubdevs.weather.core.database.WidgetConfigDao
import dev.patronhubdevs.weather.core.database.WidgetConfigEntity
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.core.designsystem.PatronWeatherTheme
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.WidgetRefresher
import dev.patronhubdevs.weather.sync.RefreshScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WidgetConfigViewModel @Inject constructor(
    locations: LocationRepository,
    settingsRepository: SettingsRepository,
    private val configDao: WidgetConfigDao,
    private val widgetRefresher: WidgetRefresher,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val places: StateFlow<List<Place>> = locations.observePlaces().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    suspend fun existing(appWidgetId: Int): WidgetConfigEntity? = configDao.get(appWidgetId)

    fun save(appWidgetId: Int, placeId: Long, theme: WidgetTheme, onDone: () -> Unit) {
        viewModelScope.launch {
            configDao.upsert(WidgetConfigEntity(appWidgetId, placeId, theme.name))
            RefreshScheduler.requestRefreshNow(context)
            widgetRefresher.updateAll()
            onDone()
        }
    }
}

/** Shown when a widget is added and when it is reconfigured (long-press → settings). */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {
    private val viewModel: WidgetConfigViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Cancelled unless the user saves: the system then discards the widget that was being added.
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            PatronWeatherTheme(settings.themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    WidgetConfigScreen(viewModel, appWidgetId) {
                        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                        finish()
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetConfigScreen(viewModel: WidgetConfigViewModel, appWidgetId: Int, onSaved: () -> Unit) {
    val places by viewModel.places.collectAsStateWithLifecycle()
    var placeId by rememberSaveable { mutableLongStateOf(0L) }
    var themeName by rememberSaveable { mutableStateOf(WidgetTheme.DYNAMIC.name) }

    LaunchedEffect(appWidgetId) {
        viewModel.existing(appWidgetId)?.let { placeId = it.placeId; themeName = it.theme }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { Text("Widget settings", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)) }
        item { Text("Location", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        item { ChoiceRow("Follow the app's selected location", placeId == 0L) { placeId = 0L } }
        items(places, key = { it.id }) { p ->
            ChoiceRow(if (p.isCurrent) "Current location · ${p.name}" else p.name, placeId == p.id) { placeId = p.id }
        }
        item { Text("Appearance", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
        items(WidgetTheme.entries.toList(), key = { it.name }) { t ->
            ChoiceRow(t.label, themeName == t.name) { themeName = t.name }
        }
        item {
            Button(
                onClick = { viewModel.save(appWidgetId, placeId, WidgetTheme.valueOf(themeName), onSaved) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            ) { Text("Save") }
        }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
