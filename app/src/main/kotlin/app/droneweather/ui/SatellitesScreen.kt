package app.droneweather.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
    val motion = MaterialTheme.motionScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.tab_satellites), style = MaterialTheme.typography.headlineMediumEmphasized)
        AnimatedContent(
            state,
            transitionSpec = {
                (scaleIn(motion.defaultSpatialSpec(), 0.9f) + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            // Нові дані не перезапускають перехід, він лише між станами.
            contentKey = { it::class },
            label = "gnss",
        ) { shown ->
            when (shown) {
                GnssState.NoReceiver -> Text(stringResource(R.string.gps_missing))
                // Після кількох відмов система більше не показує запит, тож лишаємо шлях через налаштування.
                GnssState.NoPermission -> ActionMessage(
                    stringResource(R.string.satellites_permission),
                    stringResource(if (permissionRefused) R.string.open_app_settings else R.string.grant_permission),
                    if (permissionRefused) onOpenAppSettings else onRequestPermission,
                )
                GnssState.Disabled -> ActionMessage(
                    stringResource(R.string.gps_disabled),
                    stringResource(R.string.open_location_settings),
                    onOpenLocationSettings,
                )
                GnssState.Searching -> Column(
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ContainedLoadingIndicator(Modifier.size(120.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.satellites_searching), textAlign = TextAlign.Center)
                }
                is GnssState.Active -> Summary(shown.summary)
            }
        }
        Text(
            stringResource(R.string.satellites_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActionMessage(text: String, action: String, onAction: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        Button(onAction, shapes = ButtonDefaults.shapes()) { Text(action) }
    }
}

@Composable
private fun Summary(summary: GnssSummary) {
    val motion = MaterialTheme.motionScheme
    val share by animateFloatAsState(
        if (summary.visible == 0) 0f else summary.usedInFix.toFloat() / summary.visible,
        motion.slowSpatialSpec(),
        label = "used share",
    )
    val used = stringResource(R.string.satellites_used)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            val stroke = with(LocalDensity.current) { Stroke(14.dp.toPx(), cap = StrokeCap.Round) }
            CircularWavyProgressIndicator(
                progress = { share.coerceIn(0f, 1f) },
                modifier = Modifier.size(220.dp).clearAndSetSemantics {},
                stroke = stroke,
                trackStroke = stroke,
                wavelength = 44.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RollingText(
                    summary.usedInFix.toString(),
                    summary.usedInFix,
                    style = MaterialTheme.typography.displayLargeEmphasized,
                )
                Text(used, style = MaterialTheme.typography.labelLarge)
            }
        }
        val signal = summary.signalDbHz?.let { stringResource(R.string.value_dbhz, it.whole()) }
            ?: stringResource(R.string.value_missing)
        Figures(
            listOf(
                stringResource(R.string.satellites_visible) to summary.visible.toString(),
                stringResource(R.string.satellites_signal) to signal,
            ),
        )
        if (summary.byConstellation.isNotEmpty()) {
            Text(stringResource(R.string.satellites_by_system), style = MaterialTheme.typography.titleMediumEmphasized)
            Figures(summary.byConstellation.map { (name, count) -> name to count.toString() })
        }
    }
}

@Composable
private fun Figures(rows: List<Pair<String, String>>) {
    Column(
        Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        rows.forEachIndexed { index, (label, value) ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index, rows.size),
                modifier = Modifier.semantics(mergeDescendants = true) {},
                trailingContent = { Text(value, style = MaterialTheme.typography.titleLargeEmphasized) },
                verticalAlignment = Alignment.CenterVertically,
            ) { Text(label) }
        }
    }
}
