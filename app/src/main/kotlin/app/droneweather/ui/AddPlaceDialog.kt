package app.droneweather.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.droneweather.R
import app.droneweather.core.CoarseLocation

internal fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').replace('−', '-').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
internal fun AddPlaceDialog(
    gpsFix: GpsFix,
    hasLocationPermission: () -> Boolean,
    onLocate: () -> Unit,
    onSave: (String, CoarseLocation) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(gpsFix) {
        if (gpsFix is GpsFix.Found) {
            latitude = gpsFix.location.latitude.toString()
            longitude = gpsFix.location.longitude.toString()
        }
    }
    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { onLocate() }

    val lat = parseDecimal(latitude)
    val lon = parseDecimal(longitude)
    val location = if (lat != null && lon != null) CoarseLocation.of(lat, lon) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_place)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(stringResource(R.string.place_name)) },
                    singleLine = true,
                )
                // Звичайна клавіатура: на частині цифрових немає мінуса для західної довготи.
                OutlinedTextField(
                    latitude, { latitude = it },
                    label = { Text(stringResource(R.string.latitude)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    longitude, { longitude = it },
                    label = { Text(stringResource(R.string.longitude)) },
                    singleLine = true,
                )
                if (gpsFix == GpsFix.Searching) {
                    Text(stringResource(R.string.place_gps_searching))
                } else {
                    TextButton({
                        if (hasLocationPermission()) onLocate() else permissionRequest.launch(LocationPermissions)
                    }) { Text(stringResource(R.string.place_from_gps)) }
                }
                if (gpsFix == GpsFix.Failed) {
                    Text(stringResource(R.string.place_gps_failed), color = MaterialTheme.colorScheme.error)
                }
                when {
                    location != null -> Text(stringResource(R.string.place_rounded, location.toString()))
                    latitude.isNotBlank() && longitude.isNotBlank() ->
                        Text(stringResource(R.string.place_invalid), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { location?.let { onSave(name.trim().ifEmpty { it.toString() }, it) } },
                enabled = location != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
