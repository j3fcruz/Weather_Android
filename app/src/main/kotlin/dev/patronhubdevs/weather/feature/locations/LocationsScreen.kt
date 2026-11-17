package dev.patronhubdevs.weather.feature.locations

import android.Manifest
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.patronhubdevs.weather.core.datastore.SettingsRepository
import dev.patronhubdevs.weather.domain.LocationRepository
import dev.patronhubdevs.weather.domain.Place
import dev.patronhubdevs.weather.domain.PlaceSearchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<PlaceSearchResult> = emptyList(),
    val error: String? = null,
    val searched: Boolean = false,
)

@HiltViewModel
class LocationsViewModel @Inject constructor(
    private val repository: LocationRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val places: StateFlow<List<Place>> = repository.observePlaces().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val selectedId: StateFlow<Long> = settingsRepository.settings.map { it.selectedPlaceId }.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    fun onQueryChange(q: String) = _search.update { it.copy(query = q, error = null) }

    fun runSearch() {
        val q = _search.value.query
        if (q.trim().length < 2) return
        viewModelScope.launch {
            _search.update { it.copy(loading = true, error = null) }
            repository.search(q).fold(
                onSuccess = { r -> _search.update { it.copy(loading = false, results = r, searched = true) } },
                onFailure = { e -> _search.update { it.copy(loading = false, results = emptyList(), error = e.message ?: "Search failed", searched = true) } },
            )
        }
    }

    fun add(result: PlaceSearchResult, onDone: () -> Unit) {
        viewModelScope.launch {
            val id = repository.add(result)
            settingsRepository.update { it.copy(selectedPlaceId = id) }
            _search.value = SearchState()
            onDone()
        }
    }

    fun select(id: Long, onDone: () -> Unit) {
        viewModelScope.launch { settingsRepository.update { it.copy(selectedPlaceId = id) }; onDone() }
    }

    fun remove(id: Long) {
        viewModelScope.launch {
            repository.remove(id)
            if (selectedId.value == id) settingsRepository.update { it.copy(selectedPlaceId = 0L) }
        }
    }
}

@Composable
fun LocationsScreen(viewModel: LocationsViewModel, onUseCurrentLocation: () -> Unit, onDone: () -> Unit) {
    val places by viewModel.places.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedId.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    var permissionDenied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) { permissionDenied = false; onUseCurrentLocation(); onDone() } else permissionDenied = true
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Locations", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp)) }
            item {
                OutlinedTextField(
                    value = search.query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text("Search city or municipality") },
                    supportingText = { Text("Add the province after a comma, e.g. Sta. Rosa, Laguna") },
                    singleLine = true,
                    trailingIcon = { IconButton(onClick = { viewModel.runSearch() }) { Icon(Icons.Filled.Search, contentDescription = "Search") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.runSearch() }),
                    modifier = Modifier.fillMaxWidth().testTag("search_field"),
                )
            }
            if (search.loading) item { CircularProgressIndicator(Modifier.padding(8.dp)) }
            search.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (search.searched && !search.loading && search.error == null && search.results.isEmpty()) item { Text("No matching places found.") }
            items(search.results, key = { "${it.latitude},${it.longitude}" }) { r ->
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text(r.name) },
                        supportingContent = { r.subtitle?.let { Text(it) } },
                        trailingContent = {
                            IconButton(onClick = { viewModel.add(r, onDone) }) { Icon(Icons.Filled.Add, contentDescription = "Add ${r.name}") }
                        },
                    )
                }
            }
            item {
                Button(onClick = { launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null)
                    Text("Use my current location", modifier = Modifier.padding(start = 8.dp))
                }
                Text(
                    "Location is only read while the app is open, only to fetch weather for where you are. Approximate location is enough.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                )
                if (permissionDenied) Text("Permission denied. You can still search for a city.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { Text("Saved", style = MaterialTheme.typography.titleMedium) }
            if (places.isEmpty()) item { Text("Nothing saved yet.") }
            items(places, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth().clickable { viewModel.select(p.id, onDone) }.testTag("place_${p.id}")) {
                    ListItem(
                        headlineContent = { Text(if (p.isCurrent) "${p.name} (current location)" else p.name) },
                        supportingContent = { Text(listOfNotNull(p.subtitle, if (p.id == selectedId) "Selected" else null).joinToString(" · ").ifBlank { " " }) },
                        trailingContent = {
                            IconButton(onClick = { viewModel.remove(p.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${p.name}") }
                        },
                    )
                }
            }
        }
    }
}
