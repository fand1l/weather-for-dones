package app.droneweather.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.droneweather.AppContainer
import app.droneweather.R

enum class Tab(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    NOW(R.string.tab_now, R.drawable.ic_now),
    HOURS(R.string.tab_hours, R.drawable.ic_hours),
    SATELLITES(R.string.tab_satellites, R.drawable.ic_satellite),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun AppRoot(container: AppContainer) {
    val forecastViewModel = viewModel {
        ForecastViewModel(
            container.places, container.profiles, container.settings, container.forecasts, container.clock,
        )
    }
    val settingsViewModel = viewModel {
        SettingsViewModel(
            container.places, container.profiles, container.settings, container.gnss, container.refreshScheduler,
        )
    }
    var tab by rememberSaveable { mutableStateOf(Tab.NOW) }
    var addingPlace by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = tab != Tab.NOW) { tab = Tab.NOW }

    AppScaffold(tab, onTabChange = { tab = it }) {
        when (tab) {
            Tab.NOW -> NowScreen(forecastViewModel, onAddPlace = { addingPlace = true })
            Tab.HOURS -> HoursScreen(forecastViewModel, onAddPlace = { addingPlace = true })
            Tab.SATELLITES -> SatellitesScreen(container.gnss)
            Tab.SETTINGS -> SettingsScreen(settingsViewModel, onAddPlace = { addingPlace = true })
        }
    }

    if (addingPlace) {
        val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
        AddPlaceDialog(
            gpsFix = state.gpsFix,
            hasLocationPermission = container.gnss::hasPermission,
            onLocate = settingsViewModel::locate,
            onSave = { name, location ->
                settingsViewModel.addPlace(name, location)
                settingsViewModel.stopLocating()
                addingPlace = false
            },
            onDismiss = {
                settingsViewModel.stopLocating()
                addingPlace = false
            },
        )
    }
}

@Composable
internal fun AppScaffold(tab: Tab, onTabChange: (Tab) -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab,
                        onClick = { onTabChange(it) },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(stringResource(it.title), maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}
