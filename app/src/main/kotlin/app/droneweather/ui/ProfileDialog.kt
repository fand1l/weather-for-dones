package app.droneweather.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.droneweather.R
import app.droneweather.core.DroneProfile
import app.droneweather.core.Limit
import app.droneweather.core.Metric
import app.droneweather.core.isConsistent

/** Видимість користувач вводить у кілометрах, решту — в одиницях [Limit]. */
private val Metric.inputScale: Double get() = if (this == Metric.VISIBILITY) 1000.0 else 1.0

private fun Double.asInput(): String =
    if (this == Math.rint(this)) toLong().toString() else toString().replace('.', ',')

@Composable
internal fun ProfileDialog(
    profile: DroneProfile,
    isNew: Boolean,
    onSave: (DroneProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    val limits = profile.limits
    var yellow by rememberSaveable { mutableStateOf(limits.map { (m, l) -> m.name to (l.yellow / m.inputScale).asInput() }.toMap()) }
    var red by rememberSaveable { mutableStateOf(limits.map { (m, l) -> m.name to (l.red / m.inputScale).asInput() }.toMap()) }
    var enabled by rememberSaveable { mutableStateOf(limits.map { (m, l) -> m.name to l.enabled }.toMap()) }

    val edited: Map<Metric, Limit?> = Metric.entries.associateWith { metric ->
        val y = parseDecimal(yellow[metric.name].orEmpty())
        val r = parseDecimal(red[metric.name].orEmpty())
        val isEnabled = enabled[metric.name] ?: true
        when {
            y != null && r != null ->
                Limit(y * metric.inputScale, r * metric.inputScale, isEnabled).takeIf { metric.isConsistent(it) }
            else -> null
        } ?: limits[metric]?.copy(enabled = false)?.takeIf { !isEnabled }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.add_profile else R.string.edit_profile)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(stringResource(R.string.place_name)) },
                    singleLine = true,
                )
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
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(DroneProfile(profile.id, name.trim(), edited.mapValues { checkNotNull(it.value) }))
                },
                enabled = name.isNotBlank() && edited.values.none { it == null },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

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
    val unit = stringResource(
        when (metric) {
            Metric.WIND, Metric.GUSTS -> R.string.limit_from_ms
            Metric.PRECIPITATION -> R.string.limit_from_percent
            Metric.VISIBILITY -> R.string.limit_below_km
            Metric.KP -> R.string.limit_from_kp
        },
    )
    Column {
        Row(
            Modifier.fillMaxWidth().toggleable(enabled, role = Role.Switch, onValueChange = onEnabledChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(metric.label(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(enabled, onCheckedChange = null)
        }
        if (!enabled) {
            Text(stringResource(R.string.limit_disabled), style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LimitField(stringResource(R.string.limit_yellow), unit, yellow, !valid, onYellowChange, Modifier.weight(1f))
            LimitField(stringResource(R.string.limit_red), unit, red, !valid, onRedChange, Modifier.weight(1f))
        }
        if (!valid) {
            Text(
                stringResource(R.string.limit_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun LimitField(
    label: String,
    unit: String,
    value: String,
    isError: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(label) },
        supportingText = { Text(unit) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
