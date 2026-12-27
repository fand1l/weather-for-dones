package app.droneweather.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.DroneProfile
import app.droneweather.core.Limit
import app.droneweather.core.Metric
import app.droneweather.core.isConsistent

/** Видимість користувач вводить у кілометрах, решту — в одиницях [Limit]. */
private val Metric.inputScale: Double get() = if (this == Metric.VISIBILITY) 1000.0 else 1.0

internal fun Double.asInput(): String =
    if (this == Math.rint(this)) toLong().toString() else toString().replace('.', ',')

private fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
fun ProfileScreen(viewModel: SettingsViewModel, key: String, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val found = if (key == NEW_PROFILE) DroneProfile(0, "", DroneProfile.DEFAULT_LIMITS)
    else state.profiles.find { profileKey(it.id) == key }
    // Після збереження вбудований профіль отримує справжній id, а екран ще згортається.
    var profile by remember { mutableStateOf(found) }
    if (profile == null) profile = found
    profile?.let {
        ProfileContent(
            it,
            key,
            onSave = { edited ->
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                viewModel.saveProfile(edited)
                onClose()
            },
            onClose = onClose,
        )
    }
}

@Composable
internal fun ProfileContent(
    profile: DroneProfile,
    key: String,
    onSave: (DroneProfile) -> Unit,
    onClose: () -> Unit,
) {
    val limits = profile.limits
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var yellow by rememberSaveable { mutableStateOf(limits.inputs { it.yellow }) }
    var red by rememberSaveable { mutableStateOf(limits.inputs { it.red }) }
    var enabled by rememberSaveable { mutableStateOf(limits.map { (metric, l) -> metric.name to l.enabled }.toMap()) }

    val edited: Map<Metric, Limit?> = Metric.entries.associateWith { metric ->
        val y = parseDecimal(yellow[metric.name].orEmpty())
        val r = parseDecimal(red[metric.name].orEmpty())
        val isEnabled = enabled[metric.name] ?: true
        val limit = if (y == null || r == null) null
        else Limit(y * metric.inputScale, r * metric.inputScale, isEnabled).takeIf { metric.isConsistent(it) }
        limit ?: limits[metric]?.copy(enabled = false)?.takeIf { !isEnabled }
    }

    Column(
        Modifier
            .fillMaxSize()
            .sharedContainer(key, MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp),
    ) {
        OverlayTitle(stringResource(R.string.profile_title), onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                name, { name = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.place_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            Spacer(Modifier.height(4.dp))
            Metric.entries.forEach { metric ->
                LimitEditor(
                    metric,
                    yellow = yellow[metric.name].orEmpty(),
                    red = red[metric.name].orEmpty(),
                    enabled = enabled[metric.name] ?: true,
                    valid = edited[metric] != null,
                    onYellowChange = { yellow = yellow + (metric.name to it) },
                    onRedChange = { red = red + (metric.name to it) },
                    onEnabledChange = { enabled = enabled + (metric.name to it) },
                )
            }
        }
        Button(
            onClick = {
                onSave(DroneProfile(profile.id, name.trim(), edited.mapValues { checkNotNull(it.value) }))
            },
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .heightIn(ButtonDefaults.MediumContainerHeight),
            enabled = name.isNotBlank() && edited.values.none { it == null },
        ) {
            Text(
                stringResource(R.string.save),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
            )
        }
    }
}

private fun Map<Metric, Limit>.inputs(value: (Limit) -> Double): Map<String, String> =
    map { (metric, limit) -> metric.name to (value(limit) / metric.inputScale).asInput() }.toMap()

@Composable
private fun LimitEditor(
    metric: Metric,
    yellow: String,
    red: String,
    enabled: Boolean,
    valid: Boolean,
    onYellowChange: (String) -> Unit,
    onRedChange: (String) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec())
    val exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
    val unit = stringResource(
        when (metric) {
            Metric.WIND, Metric.GUSTS -> R.string.limit_from_ms
            Metric.PRECIPITATION -> R.string.limit_from_percent
            Metric.VISIBILITY -> R.string.limit_below_km
            Metric.KP -> R.string.limit_from_kp
        },
    )
    Surface(shape = MaterialTheme.shapes.largeIncreased, color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(enabled, role = Role.Switch) {
                        haptics.performHapticFeedback(
                            if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                        )
                        onEnabledChange(it)
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(metric.label(), style = MaterialTheme.typography.titleMediumEmphasized)
                    AnimatedVisibility(!enabled, enter = enter, exit = exit) {
                        Text(stringResource(R.string.limit_disabled), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Switch(enabled, onCheckedChange = null)
            }
            AnimatedVisibility(enabled, enter = enter, exit = exit) {
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LimitField(R.string.limit_yellow, unit, yellow, !valid, onYellowChange, Modifier.weight(1f))
                        LimitField(R.string.limit_red, unit, red, !valid, onRedChange, Modifier.weight(1f))
                    }
                    AnimatedVisibility(!valid, enter = enter, exit = exit) {
                        Text(
                            stringResource(R.string.limit_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LimitField(
    label: Int,
    unit: String,
    value: String,
    isError: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(stringResource(label)) },
        supportingText = { Text(unit) },
        isError = isError,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
