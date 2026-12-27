package app.droneweather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.droneweather.core.DroneProfile
import app.droneweather.core.Forecast
import app.droneweather.core.HourAssessment
import app.droneweather.core.KpForecast
import app.droneweather.core.Verdict
import app.droneweather.core.assessAll
import app.droneweather.core.currentHourIndex
import app.droneweather.core.currentVerdict
import app.droneweather.data.Cached
import app.droneweather.data.ForecastRepository
import app.droneweather.data.Place
import app.droneweather.data.PlaceRepository
import app.droneweather.data.ProfileRepository
import app.droneweather.data.RefreshResult
import app.droneweather.data.SettingsRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForecastUiState(
    val places: List<Place> = emptyList(),
    val place: Place? = null,
    val profiles: List<DroneProfile> = emptyList(),
    val profile: DroneProfile? = null,
    val altitudeM: Int = 100,
    val now: Instant = Instant.EPOCH,
    val forecast: Cached<Forecast>? = null,
    val kp: Cached<KpForecast>? = null,
    val hours: List<HourAssessment> = emptyList(),
    val isLoaded: Boolean = false,
    val isRefreshing: Boolean = false,
    val refreshResult: RefreshResult? = null,
) {
    val verdict: Verdict? = currentVerdict(hours, now)
    private val currentIndex: Int? = currentHourIndex(hours.map { it.hour }, now)
    val current: HourAssessment? = currentIndex?.let { hours[it] }
    val upcoming: List<HourAssessment> = currentIndex?.let { hours.drop(it) }.orEmpty()
    val isStale: Boolean = forecast != null && Duration.between(forecast.fetchedAt, now) >= STALE_AFTER

    private companion object {
        val STALE_AFTER: Duration = Duration.ofHours(6)
    }
}

private data class Selection(
    val places: List<Place>,
    val place: Place?,
    val profiles: List<DroneProfile>,
    val profile: DroneProfile,
    val altitudeM: Int,
)

private data class RefreshStatus(
    val placeId: Long? = null,
    val running: Boolean = false,
    val result: RefreshResult? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ForecastViewModel(
    places: PlaceRepository,
    profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val forecasts: ForecastRepository,
    private val clock: Clock,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val refreshStatus = MutableStateFlow(RefreshStatus())

    /** Висота під пальцем: вердикт змінюється одразу, а на диск вона пишеться, коли палець відпущено. */
    private val liveAltitude = MutableStateFlow<Int?>(null)

    private val ticker = flow {
        while (true) {
            emit(clock.instant())
            delay(20.seconds)
        }
    }

    private val selection = combine(
        places.all, profiles.all, settings.settings, liveAltitude,
    ) { places, profiles, settings, live ->
        Selection(
            places,
            places.find { it.id == settings.placeId } ?: places.firstOrNull(),
            profiles,
            profiles.find { it.id == settings.profileId } ?: profiles.first(),
            live ?: settings.altitudeM,
        )
    }.distinctUntilChanged()

    /** Разом із місцем: після зміни точки прогноз попередньої не має показатися під новою назвою. */
    private val locatedForecast = selection.map { it.place?.location }.distinctUntilChanged()
        .flatMapLatest { location ->
            if (location == null) flowOf(null to null) else forecasts.forecast(location).map { location to it }
        }

    private val assessed = combine(selection, locatedForecast, forecasts.kp) { selected, (location, cached), kp ->
        val forecast = cached.takeIf { location == selected.place?.location }
        ForecastUiState(
            places = selected.places,
            place = selected.place,
            profiles = selected.profiles,
            profile = selected.profile,
            altitudeM = selected.altitudeM,
            forecast = forecast,
            kp = kp,
            hours = forecast?.let {
                assessAll(it.value, kp?.value, selected.altitudeM.toDouble(), selected.profile.limits)
            }.orEmpty(),
            isLoaded = location == selected.place?.location,
        )
    }

    val uiState: StateFlow<ForecastUiState> = combine(assessed, ticker, refreshStatus) { state, _, status ->
        state.copy(
            now = clock.instant(),
            isRefreshing = status.running,
            refreshResult = status.result.takeIf { status.placeId == state.place?.id },
        )
    }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ForecastUiState())

    fun refresh() {
        val place = uiState.value.place ?: return
        if (refreshStatus.value.running) return
        refreshStatus.value = RefreshStatus(place.id, running = true)
        viewModelScope.launch {
            try {
                val result = forecasts.refresh(place.location)
                refreshStatus.update { it.copy(result = result) }
            } finally {
                refreshStatus.update { it.copy(running = false) }
            }
        }
    }

    fun selectPlace(id: Long) {
        viewModelScope.launch { settings.selectPlace(id) }
    }

    fun selectProfile(id: Long) {
        viewModelScope.launch { settings.selectProfile(id) }
    }

    fun previewAltitude(metres: Int) {
        liveAltitude.value = metres
    }

    fun setAltitude(metres: Int) {
        liveAltitude.value = metres
        viewModelScope.launch { settings.setAltitude(metres) }
    }
}
