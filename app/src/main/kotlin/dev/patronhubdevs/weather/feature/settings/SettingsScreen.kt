package dev.patronhubdevs.weather.feature.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.patronhubdevs.weather.BuildConfig
import dev.patronhubdevs.weather.core.common.SpeedUnit
import dev.patronhubdevs.weather.core.common.TemperatureUnit
import dev.patronhubdevs.weather.core.common.ThemeMode
import dev.patronhubdevs.weather.core.common.Units
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    fun update(block: (AppSettings) -> AppSettings) { viewModelScope.launch { repository.update(block) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onOpenAbout: () -> Unit = {}) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationsAllowed = remember(s) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { /* state re-read on next composition */ }

    // Ask for the runtime permission the first time any alert is switched on (Android 13+).
    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Settings", style = MaterialTheme.typography.headlineSmall) }

            item { Section("Units") }
            item { ChipRow("Temperature", TemperatureUnit.entries, s.temperatureUnit, { it.symbol }) { v -> viewModel.update { it.copy(temperatureUnit = v) } } }
            item { ChipRow("Wind speed", SpeedUnit.entries, s.speedUnit, { it.label }) { v -> viewModel.update { it.copy(speedUnit = v) } } }
            item { Text("Choosing mph also shows rain and snow in inches and visibility in miles.", style = MaterialTheme.typography.bodySmall) }

            item { Section("Appearance") }
            item { ChipRow("Theme", ThemeMode.entries, s.themeMode, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) { v -> viewModel.update { it.copy(themeMode = v) } } }

            item { Section("Background refresh") }
            item { ChipRow("Widget & alert refresh", listOf(30, 60, 120, 240), s.refreshIntervalMinutes, { if (it < 60) "$it min" else "${it / 60} h" }) { v -> viewModel.update { it.copy(refreshIntervalMinutes = v) } } }
            item { Text("Runs only while widgets or alerts need it, on a network connection and when the battery isn't low. Android may delay updates to save power (Doze, battery saver, app standby).", style = MaterialTheme.typography.bodySmall) }

            item { Section("Notifications") }
            item { ToggleRow("Rain approaching", "Heads-up when rain is likely within about 3 hours", s.notifyRain) { on -> if (on) requestNotificationsIfNeeded(); viewModel.update { it.copy(notifyRain = on) } } }
            item { ToggleRow("Severe weather advisories", "Forecast-based (storms, heavy rain/snow, freezing rain). Not an official warning service.", s.notifySevere) { on -> if (on) requestNotificationsIfNeeded(); viewModel.update { it.copy(notifySevere = on) } } }
            item { ToggleRow("Daily summary", "Once a day at ${"%02d:00".format(s.dailySummaryHour)}", s.dailySummary) { on -> if (on) requestNotificationsIfNeeded(); viewModel.update { it.copy(dailySummary = on) } } }
            if (s.dailySummary) item { Stepper("Summary time", "%02d:00".format(s.dailySummaryHour), onMinus = { viewModel.update { it.copy(dailySummaryHour = (it.dailySummaryHour + 23) % 24) } }, onPlus = { viewModel.update { it.copy(dailySummaryHour = (it.dailySummaryHour + 1) % 24) } }) }
            item { ToggleRow("Temperature alerts", "When the next two days cross your thresholds", s.tempAlerts) { on -> if (on) requestNotificationsIfNeeded(); viewModel.update { it.copy(tempAlerts = on) } } }
            if (s.tempAlerts) {
                item {
                    Stepper("High at or above", Units.temperatureWithUnit(s.highThresholdC, s.temperatureUnit),
                        onMinus = { viewModel.update { st -> st.copy(highThresholdC = stepThreshold(st.highThresholdC, st.temperatureUnit, -1)) } },
                        onPlus = { viewModel.update { st -> st.copy(highThresholdC = stepThreshold(st.highThresholdC, st.temperatureUnit, +1)) } })
                }
                item {
                    Stepper("Low at or below", Units.temperatureWithUnit(s.lowThresholdC, s.temperatureUnit),
                        onMinus = { viewModel.update { st -> st.copy(lowThresholdC = stepThreshold(st.lowThresholdC, st.temperatureUnit, -1)) } },
                        onPlus = { viewModel.update { st -> st.copy(lowThresholdC = stepThreshold(st.lowThresholdC, st.temperatureUnit, +1)) } })
                }
            }
            if ((s.needsBackgroundPlace) && !notificationsAllowed) {
                item {
                    Column {
                        Text("Notifications are blocked for this app in system settings, so no alerts will be shown.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Text("Open notification settings") }
                    }
                }
            }
            item { Text("Alerts use the app's selected location (for \"current location\", the last position seen while the app was open) and are skipped when forecast data is older than a few hours.", style = MaterialTheme.typography.bodySmall) }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { Section("About") }
            item {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenAbout).padding(vertical = 8.dp).testTag("settings_about").semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("About PatronHubDevs Weather", style = MaterialTheme.typography.bodyLarge)
                        Text("Version ${BuildConfig.VERSION_NAME} · PatronHubDevs IT Services", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

/** ±1 in the user's display unit, stored back as °C. */
internal fun stepThreshold(currentC: Double, unit: TemperatureUnit, direction: Int): Double {
    val displayed = Units.toTemperature(currentC, unit).roundToInt() + direction
    return Units.fromTemperature(displayed.toDouble(), unit)
}

@Composable
private fun Section(title: String) =
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(text(o)) }) }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(vertical = 4.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = onMinus) { Text("−") }
        Text(value, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onPlus) { Text("+") }
    }
}
