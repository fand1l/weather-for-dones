package app.droneweather.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.DroneProfile
import app.droneweather.core.Metric
import app.droneweather.data.Place

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onAddPlace: () -> Unit, onEditProfile: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state,
        onAddPlace = onAddPlace,
        onRenamePlace = viewModel::renamePlace,
        onDeletePlace = viewModel::deletePlace,
        onEditProfile = onEditProfile,
        onDeleteProfile = { viewModel.deleteProfile(it.id) },
        onWifiRefreshChange = viewModel::setWifiRefresh,
    )
}

private val sources = listOf(
    R.string.source_weather to "https://open-meteo.com/",
    R.string.source_kp to "https://www.swpc.noaa.gov/products/planetary-k-index",
    R.string.source_places to "https://www.geonames.org/",
)

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    onAddPlace: () -> Unit,
    onRenamePlace: (Long, String) -> Unit,
    onDeletePlace: (Place) -> Unit,
    onEditProfile: (String) -> Unit,
    onDeleteProfile: (DroneProfile) -> Unit,
    onWifiRefreshChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    var pendingDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var renamed by remember { mutableStateOf<Place?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item(key = "places") { SectionTitle(stringResource(R.string.settings_places)) }
        itemsIndexed(state.places, key = { _, it -> "place-${it.id}" }) { index, place ->
            SegmentedListItem(
                onClick = { renamed = place },
                shapes = ListItemDefaults.segmentedShapes(index, state.places.size),
                modifier = animated(),
                leadingContent = { ShapeIcon(R.drawable.ic_place, MaterialShapes.Cookie6Sided.toShape()) },
                trailingContent = {
                    DeleteButton(place.name) { pendingDelete = place.name to { onDeletePlace(place) } }
                },
                supportingContent = { Text(place.detail) },
            ) { Text(place.name) }
        }
        item(key = ADD_PLACE) { AddButton(ADD_PLACE, stringResource(R.string.add_place), onAddPlace) }

        item(key = "profiles") {
            SectionTitle(stringResource(R.string.settings_profiles), stringResource(R.string.profile_note))
        }
        itemsIndexed(state.profiles, key = { _, it -> profileKey(it.id) }) { index, profile ->
            SegmentedListItem(
                onClick = { onEditProfile(profileKey(profile.id)) },
                shapes = ListItemDefaults.segmentedShapes(index, state.profiles.size),
                modifier = animated().sharedContainer(profileKey(profile.id), MaterialTheme.shapes.extraLarge),
                leadingContent = { ShapeIcon(R.drawable.ic_drone, MaterialShapes.Clover4Leaf.toShape()) },
                // Профіль з id 0 — вбудований, у базі його ще немає.
                trailingContent = if (profile.id == 0L) null else {
                    {
                        DeleteButton(profile.name) {
                            pendingDelete = profile.name to { onDeleteProfile(profile) }
                        }
                    }
                },
                supportingContent = { Text(profile.summary()) },
            ) { Text(profile.name) }
        }
        item(key = NEW_PROFILE) {
            AddButton(NEW_PROFILE, stringResource(R.string.add_profile)) { onEditProfile(NEW_PROFILE) }
        }

        item(key = "wifi") {
            SegmentedListItem(
                checked = state.wifiRefresh,
                onCheckedChange = {
                    haptics.performHapticFeedback(
                        if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                    )
                    onWifiRefreshChange(it)
                },
                shapes = ListItemDefaults.segmentedShapes(0, 1),
                modifier = animated().padding(top = 16.dp),
                trailingContent = { Switch(state.wifiRefresh, onCheckedChange = null) },
                supportingContent = { Text(stringResource(R.string.settings_wifi_body)) },
                verticalAlignment = Alignment.CenterVertically,
            ) { Text(stringResource(R.string.settings_wifi)) }
        }

        item(key = "sources") { SectionTitle(stringResource(R.string.settings_sources)) }
        itemsIndexed(sources, key = { _, it -> it.second }) { index, (text, url) ->
            SegmentedListItem(
                onClick = { uriHandler.openUri(url) },
                shapes = ListItemDefaults.segmentedShapes(index, sources.size),
                modifier = animated(),
            ) { Text(stringResource(text), style = MaterialTheme.typography.bodyMedium) }
        }
        item(key = "note") {
            Text(
                stringResource(R.string.weather_only),
                animated().padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pendingDelete?.let { (name, delete) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_named, name)) },
            confirmButton = {
                TextButton(
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        delete()
                        pendingDelete = null
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton({ pendingDelete = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    renamed?.let { place ->
        RenameDialog(
            place.name,
            onSave = {
                onRenamePlace(place.id, it)
                renamed = null
            },
            onDismiss = { renamed = null },
        )
    }
}

@Composable
private fun LazyItemScope.animated(): Modifier {
    val motion = MaterialTheme.motionScheme
    return Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
}

@Composable
private fun DroneProfile.summary(): String {
    val missing = stringResource(R.string.value_missing)
    fun red(metric: Metric) = limits[metric]?.takeIf { it.enabled }?.red?.asInput() ?: missing
    return stringResource(R.string.profile_summary, red(Metric.WIND), red(Metric.GUSTS))
}

@Composable
private fun LazyItemScope.SectionTitle(text: String, note: String? = null) {
    Column(animated().padding(top = 16.dp, bottom = 8.dp)) {
        Text(text, style = MaterialTheme.typography.titleLargeEmphasized)
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LazyItemScope.AddButton(key: String, text: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = animated().padding(top = 8.dp).sharedContainer(key, MaterialTheme.shapes.extraLarge),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}

@Composable
private fun DeleteButton(name: String, onClick: () -> Unit) {
    IconButton(onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_named, name))
    }
}

@Composable
private fun RenameDialog(name: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_place)) },
        text = {
            OutlinedTextField(text, { text = it }, singleLine = true, shape = MaterialTheme.shapes.large)
        },
        confirmButton = {
            TextButton({ onSave(text.trim()) }, shapes = ButtonDefaults.shapes(), enabled = text.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
        },
    )
}
