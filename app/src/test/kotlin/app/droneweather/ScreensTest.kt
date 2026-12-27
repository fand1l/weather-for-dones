package app.droneweather

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.droneweather.core.CoarseLocation
import app.droneweather.core.DroneProfile
import app.droneweather.core.GnssSummary
import app.droneweather.core.Noaa
import app.droneweather.core.OpenMeteo
import app.droneweather.core.assessAll
import app.droneweather.data.Cached
import app.droneweather.data.DataError
import app.droneweather.data.Place
import app.droneweather.data.RefreshResult
import app.droneweather.location.GnssState
import app.droneweather.ui.AddPlaceDialog
import app.droneweather.ui.AppScaffold
import app.droneweather.ui.AppTheme
import app.droneweather.ui.ForecastUiState
import app.droneweather.ui.GpsFix
import app.droneweather.ui.HoursContent
import app.droneweather.ui.NowContent
import app.droneweather.ui.ProfileDialog
import app.droneweather.ui.SatellitesContent
import app.droneweather.ui.SettingsContent
import app.droneweather.ui.SettingsUiState
import app.droneweather.ui.Tab
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Перевіряє вміст екранів і зберігає їхні знімки в app/build/screenshots. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "uk-w393dp-h851dp-xhdpi")
class ScreensTest {
    private companion object {
        // Діалог із текстовим полем на ширших екранах у Robolectric ніколи не стає idle,
        // навіть порожній AlertDialog з одним OutlinedTextField.
        const val DIALOG_SCREEN = "uk-w320dp-h851dp-xhdpi"
    }

    @get:Rule
    val compose = createComposeRule()

    private val lviv = Place(1, "Львів, полігон", CoarseLocation.of(49.8, 24.0)!!)
    private val profile = DroneProfile(0, "Орієнтовні пороги", DroneProfile.DEFAULT_LIMITS)

    private fun state(
        now: Instant = NOW,
        altitude: Int = 100,
        withKp: Boolean = true,
        error: DataError? = null,
    ): ForecastUiState {
        val forecast = OpenMeteo.parse(weatherJson())
        val kp = if (withKp) Noaa.parseKp(KP_JSON) else null
        return ForecastUiState(
            places = listOf(lviv),
            place = lviv,
            profiles = listOf(profile),
            profile = profile,
            altitudeM = altitude,
            now = now,
            forecast = Cached(forecast, NOW - Duration.ofMinutes(130)),
            kp = kp?.let { Cached(it, NOW - Duration.ofMinutes(130)) },
            hours = assessAll(forecast, kp, altitude.toDouble(), profile.limits),
            isLoaded = true,
            refreshResult = error?.let { RefreshResult(it, it) },
        )
    }

    private fun show(tab: Tab, content: @Composable () -> Unit) = compose.setContent {
        AppTheme { AppScaffold(tab, onTabChange = {}, content = content) }
    }

    private fun save(name: String, dialog: Boolean = false) {
        val node = if (dialog) compose.onNode(isDialog()) else compose.onNode(isRoot())
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use {
            node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun showNow(state: ForecastUiState) = show(Tab.NOW) { NowContent(state, {}, {}, {}, {}, {}) }
    private fun showHours(state: ForecastUiState) = show(Tab.HOURS) { HoursContent(state, {}, {}, {}, {}) }

    @Test
    fun now_yellow() {
        showNow(state())
        compose.onNodeWithText("Обережно").assertExists()
        compose.onNodeWithText("Пориви 10,4 м/с").assertExists()
        compose.onNodeWithText("Прогноз: 2 год 10 хв тому").assertExists()
        save("now-yellow")
    }

    @Test
    @Config(qualifiers = "+night")
    fun now_red_dark() {
        showNow(state(now = NOW + Duration.ofHours(8), altitude = 300))
        compose.onNodeWithText("Не летіти").assertExists()
        compose.onNodeWithText("Ризик обледеніння", substring = true).assertExists()
        save("now-red-dark")
    }

    @Test
    fun now_green() {
        showNow(state(altitude = 10))
        compose.onNodeWithText("Летіти").assertExists()
        save("now-green")
    }

    @Test
    fun now_missing_kp_is_not_green() {
        showNow(state(altitude = 10, withKp = false, error = DataError.Network))
        compose.onNodeWithText("Летіти").assertDoesNotExist()
        compose.onNodeWithText("Немає даних: Kp").assertExists()
        compose.onNodeWithText("Немає зв’язку. Показано збережені дані.").assertExists()
        save("now-unknown")
    }

    @Test
    fun now_expired_forecast() {
        showNow(state(now = NOW + Duration.ofDays(3)))
        compose.onNodeWithText("Немає даних").assertExists()
        compose.onNodeWithText("застарів", substring = true).assertExists()
    }

    @Test
    fun now_without_places() {
        showNow(ForecastUiState(isLoaded = true))
        compose.onNodeWithText("Додайте першу точку").assertExists()
        save("now-empty")
    }

    @Test
    fun hours() {
        showHours(state())
        compose.onNodeWithText("Неділя, 27 грудня").assertExists()
        save("hours")
    }

    @Test
    @Config(qualifiers = "+w851dp-h393dp-land-night")
    fun hours_landscape_dark() {
        showHours(state(altitude = 300))
        save("hours-landscape-dark")
    }

    @Test
    fun satellites() {
        val summary = GnssSummary(23, 14, 38.2, listOf("GPS" to 9, "Galileo" to 7, "BeiDou" to 7))
        show(Tab.SATELLITES) { SatellitesContent(GnssState.Active(summary), false, {}, {}, {}) }
        save("satellites")
    }

    @Test
    fun settings() {
        val state = SettingsUiState(listOf(lviv), listOf(profile, profile.copy(id = 3, name = "Mavic")), true)
        show(Tab.SETTINGS) { SettingsContent(state, {}, {}, {}, {}, {}, {}) }
        save("settings")
    }

    @Test
    @Config(qualifiers = DIALOG_SCREEN)
    fun place_dialog_rounds_and_validates() {
        var saved: Pair<String, CoarseLocation>? = null
        compose.setContent {
            AppTheme { Surface { AddPlaceDialog(GpsFix.Idle, { true }, {}, { n, l -> saved = n to l }, {}) } }
        }
        compose.onNodeWithText("Зберегти").assertIsNotEnabled()
        compose.onNodeWithText("Назва").performTextInput("Поле")
        compose.onNodeWithText("Широта").performTextInput("49,8397")
        compose.onNodeWithText("Довгота").performTextInput("24.0297")
        compose.onNodeWithText("Збережеться як 49.8, 24.0").assertExists()
        save("place-dialog", dialog = true)
        compose.onNodeWithText("Зберегти").performClick()
        assertEquals("Поле" to CoarseLocation.of(49.8, 24.0)!!, saved)
    }

    @Test
    @Config(qualifiers = DIALOG_SCREEN)
    fun profile_dialog() {
        compose.setContent { AppTheme { Surface { ProfileDialog(profile, false, {}, {}) } } }
        compose.onNodeWithText("Зберегти").assertIsEnabled()
        save("profile-dialog", dialog = true)
        compose.onNodeWithText("8").performTextReplacement("13")
        compose.onNodeWithText("Червоний поріг має бути не м’якшим за жовтий").assertExists()
        compose.onNodeWithText("Зберегти").assertIsNotEnabled()
    }
}
