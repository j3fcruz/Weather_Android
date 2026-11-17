package dev.patronhubdevs.weather.feature.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.patronhubdevs.weather.core.common.WeatherException
import dev.patronhubdevs.weather.core.datastore.AppSettings
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.core.location.DeviceLocationProvider
import dev.patronhubdevs.weather.core.location.ReverseGeocoder
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.LocationResolver
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.WeatherBundle
import dev.patronhubdevs.weather.domain.WeatherRepository
import dev.patronhubdevs.weather.domain.WidgetRefresher
import dev.patronhubdevs.weather.sync.WeatherSync
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WeatherUiState(
    val place: Place? = null,
    val bundle: WeatherBundle? = null,
    val isRefreshing: Boolean = false,
    /** Set when the last refresh failed; the cached [bundle] (if any) is still shown. */
    val error: WeatherException.Kind? = null,
    val settings: AppSettings = AppSettings(),
    val placesLoaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val weatherSync: WeatherSync,
    private val deviceLocation: DeviceLocationProvider,
    private val reverseGeocoder: ReverseGeocoder,
    private val widgetRefresher: WidgetRefresher,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val places: StateFlow<List<Place>?> =
        locationRepository.observePlaces().map<List<Place>, List<Place>?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val refreshing = MutableStateFlow(false)
    private val refreshError = MutableStateFlow<WeatherException.Kind?>(null)
    private var lastFixMillis = 0L

    private val activePlace: Flow<Place?> =
        combine(places, settings) { list, s -> list?.let { LocationResolver.resolve(0, s.selectedPlaceId, it) } }.distinctUntilChanged()

    val uiState: StateFlow<WeatherUiState> = combine(
        activePlace.flatMapLatest { p ->
            if (p == null) flowOf<Pair<Place?, WeatherBundle?>>(null to null)
            else weatherRepository.observe(p.id).map<WeatherBundle?, Pair<Place?, WeatherBundle?>> { b -> p to b }
        },
        refreshing, refreshError, settings, places,
    ) { (place, bundle), isRefreshing, error, s, list ->
        WeatherUiState(place, bundle, isRefreshing, error, s, placesLoaded = list != null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WeatherUiState())

    init {
        // Whenever the active place changes, show the cache immediately and refresh if it is older than 10 minutes.
        viewModelScope.launch {
            activePlace.filterNotNull().distinctUntilChangedBy { it.id }.collectLatest { refresh(it, maxAgeSec = 600) }
        }
    }

    fun refresh() {
        val place = uiState.value.place ?: return
        viewModelScope.launch { refresh(place, maxAgeSec = 0) }
    }

    private suspend fun refresh(place: Place, maxAgeSec: Long) {
        refreshing.value = true
        try {
            val result = weatherSync.refresh(place, maxAgeSec)
            refreshError.value = result.exceptionOrNull()?.let { (it as? WeatherException)?.kind ?: WeatherException.Kind.UNKNOWN }
            if (result.isSuccess) widgetRefresher.updateAll()
        } finally {
            refreshing.value = false
        }
    }

    fun selectPlace(id: Long) {
        viewModelScope.launch { settingsRepository.update { it.copy(selectedPlaceId = id) } }
    }

    /** Called when the app comes to the foreground. */
    fun onAppForeground() {
        viewModelScope.launch {
            if (deviceLocation.hasPermission() && System.currentTimeMillis() - lastFixMillis > 10 * 60_000L) {
                updateCurrentPlace(selectIfNothingChosen = true)
            }
            uiState.value.place?.let { refresh(it, maxAgeSec = 600) }
        }
    }

    /** User explicitly asked for "my location" (permission already granted). */
    fun useCurrentLocation() {
        viewModelScope.launch { updateCurrentPlace(selectIfNothingChosen = false, forceSelect = true) }
    }

    private suspend fun updateCurrentPlace(selectIfNothingChosen: Boolean, forceSelect: Boolean = false) {
        val fix = deviceLocation.currentFix() ?: return
        val named = reverseGeocoder.lookup(fix.latitude, fix.longitude)
        val id = locationRepository.upsertCurrent(fix.latitude, fix.longitude, named?.first ?: "Current location", named?.second)
        lastFixMillis = System.currentTimeMillis()
        if (forceSelect || (selectIfNothingChosen && settings.value.selectedPlaceId == 0L)) {
            settingsRepository.update { it.copy(selectedPlaceId = id) }
        }
    }
}
