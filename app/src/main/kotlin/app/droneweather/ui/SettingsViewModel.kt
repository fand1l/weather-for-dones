package app.droneweather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.droneweather.core.CoarseLocation
import app.droneweather.core.DroneProfile
import app.droneweather.data.Place
import app.droneweather.data.PlaceRepository
import app.droneweather.data.ProfileRepository
import app.droneweather.data.SettingsRepository
import app.droneweather.location.GnssSource
import app.droneweather.work.RefreshScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GpsFix {
    data object Idle : GpsFix
    data object Searching : GpsFix
    data object Failed : GpsFix
    data class Found(val location: CoarseLocation) : GpsFix
}

data class SettingsUiState(
    val places: List<Place> = emptyList(),
    val profiles: List<DroneProfile> = emptyList(),
    val wifiRefresh: Boolean = false,
    val gpsFix: GpsFix = GpsFix.Idle,
)

class SettingsViewModel(
    private val places: PlaceRepository,
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val gnss: GnssSource,
    private val scheduler: RefreshScheduler,
) : ViewModel() {
    private val gpsFix = MutableStateFlow<GpsFix>(GpsFix.Idle)
    private var gpsJob: Job? = null

    val uiState: StateFlow<SettingsUiState> =
        combine(places.all, profiles.all, settings.settings, gpsFix) { places, profiles, settings, fix ->
            SettingsUiState(places, profiles, settings.wifiRefresh, fix)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun addPlace(name: String, location: CoarseLocation) {
        viewModelScope.launch { settings.selectPlace(places.add(name, location)) }
    }

    fun deletePlace(place: Place) {
        viewModelScope.launch { places.delete(place) }
    }

    fun saveProfile(profile: DroneProfile) {
        viewModelScope.launch { settings.selectProfile(profiles.save(profile)) }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch { profiles.delete(id) }
    }

    fun setWifiRefresh(enabled: Boolean) {
        viewModelScope.launch {
            settings.setWifiRefresh(enabled)
            scheduler.setEnabled(enabled)
        }
    }

    fun locate() {
        gpsJob?.cancel()
        gpsFix.value = GpsFix.Searching
        gpsJob = viewModelScope.launch {
            gpsFix.value = gnss.currentLocation()?.let(GpsFix::Found) ?: GpsFix.Failed
        }
    }

    fun stopLocating() {
        gpsJob?.cancel()
        gpsFix.value = GpsFix.Idle
    }
}
