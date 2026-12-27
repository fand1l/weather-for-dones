package app.droneweather.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.droneweather.core.PlaceCandidate
import app.droneweather.core.PlaceSearch
import app.droneweather.data.GazetteerSource
import app.droneweather.data.PlaceRepository
import app.droneweather.data.SettingsRepository
import app.droneweather.location.GnssSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GpsFix {
    data object Idle : GpsFix
    data object Searching : GpsFix
    data object Failed : GpsFix
    data class Found(val candidate: PlaceCandidate) : GpsFix
}

data class AddPlaceUiState(val search: PlaceSearch = PlaceSearch.Empty, val gps: GpsFix = GpsFix.Idle)

class AddPlaceViewModel(
    private val places: PlaceRepository,
    private val settings: SettingsRepository,
    private val gazetteer: GazetteerSource,
    private val gnss: GnssSource,
    private val computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddPlaceUiState())
    val uiState: StateFlow<AddPlaceUiState> = _uiState.asStateFlow()

    /** Окремо від uiState: текстове поле має отримувати введене в тому ж кадрі. */
    var query by mutableStateOf("")
        private set

    private var searchJob: Job? = null
    private var gpsJob: Job? = null

    fun onQueryChange(text: String) {
        query = text
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val finder = gazetteer.finder()
            val result = withContext(computation) { finder.search(text) }
            _uiState.update { it.copy(search = result) }
        }
    }

    fun locate() {
        gpsJob?.cancel()
        _uiState.update { it.copy(gps = GpsFix.Searching) }
        gpsJob = viewModelScope.launch {
            val point = gnss.currentLocation()
            val candidate = point?.let { gazetteer.finder().around(it) }
            _uiState.update { it.copy(gps = candidate?.let(GpsFix::Found) ?: GpsFix.Failed) }
        }
    }

    fun stopLocating() {
        gpsJob?.cancel()
        _uiState.update { if (it.gps == GpsFix.Searching) it.copy(gps = GpsFix.Idle) else it }
    }

    fun add(place: PlaceCandidate) {
        viewModelScope.launch { settings.selectPlace(places.add(place)) }
    }

    fun reset() {
        searchJob?.cancel()
        gpsJob?.cancel()
        query = ""
        _uiState.value = AddPlaceUiState()
    }
}
