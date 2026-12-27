package app.droneweather.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.DroneProfile
import app.droneweather.data.Place

private const val NEW_PROFILE = -1L

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onAddPlace: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editedProfileId by rememberSaveable { mutableStateOf<Long?>(null) }

    SettingsContent(
        state,
        onAddPlace = onAddPlace,
        onDeletePlace = viewModel::deletePlace,
        onEditProfile = { editedProfileId = it.id },
        onAddProfile = { editedProfileId = NEW_PROFILE },
        onDeleteProfile = { viewModel.deleteProfile(it.id) },
        onWifiRefreshChange = viewModel::setWifiRefresh,
    )

    val edited = when (val id = editedProfileId) {
        null -> null
        NEW_PROFILE -> DroneProfile(0, "", DroneProfile.DEFAULT_LIMITS)
        else -> state.profiles.find { it.id == id }
    }
    if (edited != null) {
        ProfileDialog(
            edited,
            isNew = editedProfileId == NEW_PROFILE,
            onSave = {
                viewModel.saveProfile(it)
                editedProfileId = null
            },
            onDismiss = { editedProfileId = null },
        )
    }
}

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    onAddPlace: () -> Unit,
    onDeletePlace: (Place) -> Unit,
    onEditProfile: (DroneProfile) -> Unit,
    onAddProfile: () -> Unit,
    onDeleteProfile: (DroneProfile) -> Unit,
    onWifiRefreshChange: (Boolean) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
        SectionTitle(stringResource(R.string.settings_places))
        state.places.forEach { place ->
            NamedRow(place.name, place.location.toString(), onDelete = {
                pendingDelete = place.name to { onDeletePlace(place) }
            })
        }
        TextButton(onAddPlace, Modifier.padding(horizontal = 4.dp)) { Text(stringResource(R.string.add_place)) }

        Spacer(Modifier.height(16.dp))
        SectionTitle(stringResource(R.string.settings_profiles))
        Caption(stringResource(R.string.profile_note))
        state.profiles.forEach { profile ->
            NamedRow(
                profile.name,
                stringResource(R.string.edit_profile),
                onClick = { onEditProfile(profile) },
                // Профіль з id 0 — вбудований, у базі його ще немає.
                onDelete = if (profile.id == 0L) null else {
                    { pendingDelete = profile.name to { onDeleteProfile(profile) } }
                },
            )
        }
        TextButton(onAddProfile, Modifier.padding(horizontal = 4.dp)) { Text(stringResource(R.string.add_profile)) }

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(state.wifiRefresh, role = Role.Switch, onValueChange = onWifiRefreshChange)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_wifi), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_wifi_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(16.dp))
            Switch(state.wifiRefresh, onCheckedChange = null)
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle(stringResource(R.string.settings_sources))
        SourceLink(stringResource(R.string.source_weather), "https://open-meteo.com/")
        SourceLink(stringResource(R.string.source_kp), "https://www.swpc.noaa.gov/products/planetary-k-index")
        Caption(stringResource(R.string.weather_only))
    }

    pendingDelete?.let { (name, delete) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_named, name)) },
            confirmButton = {
                TextButton({
                    delete()
                    pendingDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton({ pendingDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SourceLink(text: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { uriHandler.openUri(url) }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun NamedRow(title: String, subtitle: String, onClick: (() -> Unit)? = null, onDelete: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onDelete != null) {
            IconButton(onDelete) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_named, title))
            }
        }
    }
}
