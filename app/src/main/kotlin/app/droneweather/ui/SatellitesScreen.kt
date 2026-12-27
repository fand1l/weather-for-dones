package app.droneweather.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.GnssSummary
import app.droneweather.location.GnssSource
import app.droneweather.location.GnssState

internal val LocationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun SatellitesScreen(source: GnssSource) {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(source.hasPermission()) }
    var refused by rememberSaveable { mutableStateOf(false) }
    // Дозвіл могли змінити в системних налаштуваннях, поки екран був у фоні.
    LifecycleResumeEffect(source) {
        permitted = source.hasPermission()
        onPauseOrDispose { }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = source.hasPermission()
        refused = !permitted
    }
    val state by remember(source, permitted) { source.satellites() }
        .collectAsStateWithLifecycle(initialValue = if (permitted) GnssState.Searching else GnssState.NoPermission)

    SatellitesContent(
        state,
        permissionRefused = refused,
        onRequestPermission = { request.launch(LocationPermissions) },
        onOpenAppSettings = { context.openAppSettings() },
        onOpenLocationSettings = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
    )
}

private fun Context.openAppSettings() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)

@Composable
internal fun SatellitesContent(
    state: GnssState,
    permissionRefused: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.tab_satellites), style = MaterialTheme.typography.headlineSmall)
        when (state) {
            GnssState.NoReceiver -> Text(stringResource(R.string.gps_missing))
            GnssState.NoPermission -> {
                Text(stringResource(R.string.satellites_permission))
                // Після кількох відмов система більше не показує запит, тож лишаємо шлях через налаштування.
                if (permissionRefused) Button(onOpenAppSettings) { Text(stringResource(R.string.open_app_settings)) }
                else Button(onRequestPermission) { Text(stringResource(R.string.grant_permission)) }
            }
            GnssState.Disabled -> {
                Text(stringResource(R.string.gps_disabled))
                Button(onOpenLocationSettings) { Text(stringResource(R.string.open_location_settings)) }
            }
            GnssState.Searching -> Text(stringResource(R.string.satellites_searching))
            is GnssState.Active -> Summary(state.summary)
        }
        Text(
            stringResource(R.string.satellites_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Summary(summary: GnssSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(R.string.satellites_used), summary.usedInFix.toString())
        Figure(stringResource(R.string.satellites_visible), summary.visible.toString())
        Figure(
            stringResource(R.string.satellites_signal),
            summary.signalDbHz?.let { stringResource(R.string.value_dbhz, it.whole()) }
                ?: stringResource(R.string.value_missing),
        )
        if (summary.byConstellation.isNotEmpty()) {
            Text(stringResource(R.string.satellites_by_system), style = MaterialTheme.typography.titleMedium)
            summary.byConstellation.forEach { (name, count) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(name, Modifier.weight(1f))
                    Text(count.toString(), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}
