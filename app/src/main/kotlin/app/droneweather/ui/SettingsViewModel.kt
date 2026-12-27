package app.droneweather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.droneweather.core.DroneProfile
import app.droneweather.data.Place
import app.droneweather.data.PlaceRepository
import app.droneweather.data.ProfileRepository
import app.droneweather.data.SettingsRepository
import app.droneweather.work.RefreshScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val places: List<Place> = emptyList(),
    val profiles: List<DroneProfile> = emptyList(),
    val wifiRefresh: Boolean = false,
)

class SettingsViewModel(
    private val places: PlaceRepository,
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val scheduler: RefreshScheduler,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> =
        combine(places.all, profiles.all, settings.settings) { places, profiles, settings ->
            SettingsUiState(places, profiles, settings.wifiRefresh)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun renamePlace(id: Long, name: String) {
        viewModelScope.launch { places.rename(id, name) }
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
}
