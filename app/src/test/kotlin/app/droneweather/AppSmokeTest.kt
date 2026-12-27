package app.droneweather

import android.net.NetworkCapabilities
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Справжні Application і MainActivity: від першого запуску до збереженої точки, без мережі. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = DroneWeatherApp::class, qualifiers = "uk-w393dp-h1200dp-xhdpi")
class AppSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun awaitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)

    private fun wifiWork(): List<WorkInfo> =
        WorkManager.getInstance(compose.activity).getWorkInfosForUniqueWork("wifi-refresh").get()

    @Test
    fun first_run() {
        awaitText("Де літаємо?")
        compose.onNodeWithText("Додати точку").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("бучач")
        awaitText("Тернопільська обл., Чортківський р-н")
        compose.onNodeWithText("Тернопільська обл., Чортківський р-н").performClick()
        awaitText("Прогнозу ще немає")
        compose.onNodeWithText("Бучач").assertExists()

        compose.onNodeWithText("Години").performClick()
        awaitText("Прогнозу ще немає")
        compose.onNodeWithText("Супутники").performClick()
        awaitText("Надати дозвіл")

        compose.onNodeWithText("Параметри").performClick()
        awaitText("Тернопільська обл., Чортківський р-н")
        assertTrue(wifiWork().isEmpty(), "фонове оновлення має бути вимкнене, доки його не дозволять")
        compose.onNodeWithText("Оновлювати через Wi-Fi", substring = true).performScrollTo().performClick()
        compose.waitUntil(10_000) { wifiWork().any { !it.state.isFinished } }
        val network = wifiWork().single().constraints.requiredNetworkRequest!!
        assertTrue(network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
        compose.onNodeWithText("Оновлювати через Wi-Fi", substring = true).performClick()
        compose.waitUntil(10_000) { wifiWork().all { it.state == WorkInfo.State.CANCELLED } }
        assertEquals(1, wifiWork().size)
    }
}
