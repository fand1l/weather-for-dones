package app.droneweather

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.droneweather.core.CoarseLocation
import app.droneweather.core.DroneProfile
import app.droneweather.core.Level
import app.droneweather.core.Limit
import app.droneweather.core.Metric
import app.droneweather.core.PlaceCandidate
import app.droneweather.data.ForecastRepository
import app.droneweather.data.PlaceRepository
import app.droneweather.data.ProfileRepository
import app.droneweather.data.SettingsRepository
import app.droneweather.data.createHttpClient
import app.droneweather.ui.ForecastUiState
import app.droneweather.ui.ForecastViewModel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import java.io.File
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ForecastViewModelTest {
    private val database = testDatabase()
    private val clock = MutableClock()
    private val engine = MockEngine {
        respond(if (it.url.host == "api.open-meteo.com") weatherJson() else KP_JSON)
    }
    private val forecasts = ForecastRepository(createHttpClient(engine), database.cacheDao(), clock, Dispatchers.IO)
    private val places = PlaceRepository(database.placeDao(), forecasts)
    private val profiles = ProfileRepository(database.profileDao(), "Типовий")
    private val settings = SettingsRepository(
        PreferenceDataStoreFactory.create {
            val context = ApplicationProvider.getApplicationContext<Context>()
            File(context.cacheDir, "settings-${System.nanoTime()}.preferences_pb")
        },
    )
    private lateinit var viewModel: ForecastViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = ForecastViewModel(places, profiles, settings, forecasts, clock)
    }

    @AfterTest
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
        database.close()
    }

    private suspend fun awaitState(condition: (ForecastUiState) -> Boolean) =
        withTimeout(10.seconds) { viewModel.uiState.first(condition) }

    private suspend fun addLviv() = 
        places.add(PlaceCandidate("Львів", "Львівська обл.", CoarseLocation.of(49.8, 24.0)!!))

    @Test
    fun `without a forecast there is no verdict`() = runBlocking<Unit> {
        addLviv()
        val state = awaitState { it.place != null }
        assertNull(state.verdict)
        assertTrue(engine.requestHistory.isEmpty(), "застосунок не має звертатися до мережі сам")
    }

    @Test
    fun `refresh, altitude and profile all change the verdict`() = runBlocking<Unit> {
        addLviv()
        awaitState { it.place != null }
        viewModel.refresh()
        // 14:40 у Києві; гірша з двох годин на 100 м: вітер 7,0 · 1,025 = 7,2, пориви 10,2.
        val initial = awaitState { it.verdict != null && it.kp != null }
        assertEquals(Level.YELLOW, initial.verdict!!.level)
        assertEquals(listOf(Metric.GUSTS), initial.verdict.reasons.map { it.metric })

        viewModel.previewAltitude(500)
        assertEquals(Level.RED, awaitState { it.altitudeM == 500 && it.verdict != null }.verdict!!.level)
        viewModel.setAltitude(10)
        assertEquals(Level.GREEN, awaitState { it.altitudeM == 10 && it.verdict != null }.verdict!!.level)

        val strict = DroneProfile.DEFAULT_LIMITS + (Metric.WIND to Limit(1.0, 2.0))
        viewModel.selectProfile(profiles.save(DroneProfile(0, "Малий", strict)))
        val changed = awaitState { it.profile?.name == "Малий" && it.verdict != null }
        assertEquals(Level.RED, changed.verdict!!.level)
        assertEquals(strict, changed.profile!!.limits)
    }

    @Test
    fun `old forecast is stale and then expires instead of staying green`() = runBlocking<Unit> {
        addLviv()
        awaitState { it.place != null }
        viewModel.refresh()
        awaitState { it.forecast != null && !it.isRefreshing }
        clock.time = NOW + Duration.ofHours(7)
        viewModel.setAltitude(20)
        assertTrue(awaitState { it.altitudeM == 20 && it.forecast != null }.isStale)
        clock.time = NOW + Duration.ofDays(3)
        viewModel.setAltitude(30)
        assertNull(awaitState { it.altitudeM == 30 && it.forecast != null }.verdict)
    }
}
