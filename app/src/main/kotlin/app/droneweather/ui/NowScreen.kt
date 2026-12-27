package app.droneweather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.Check
import app.droneweather.core.HourAssessment
import app.droneweather.core.Icing
import app.droneweather.core.Level
import app.droneweather.core.Metric
import app.droneweather.core.Verdict
import java.time.Duration
import kotlin.math.roundToInt

private const val MIN_ALTITUDE = 10f
private const val MAX_ALTITUDE = 500f
private const val ALTITUDE_STEP = 10

@Composable
fun NowScreen(viewModel: ForecastViewModel, onAddPlace: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NowContent(
        state,
        onRefresh = viewModel::refresh,
        onSelectPlace = viewModel::selectPlace,
        onSelectProfile = viewModel::selectProfile,
        onAltitudeChange = viewModel::setAltitude,
        onAddPlace = onAddPlace,
    )
}

@Composable
internal fun NowContent(
    state: ForecastUiState,
    onRefresh: () -> Unit,
    onSelectPlace: (Long) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onAltitudeChange: (Int) -> Unit,
    onAddPlace: () -> Unit,
) {
    if (!state.isLoaded) return
    if (state.place == null) {
        EmptyMessage(
            stringResource(R.string.no_places_title),
            stringResource(R.string.no_places_body),
            stringResource(R.string.add_place),
            onAddPlace,
        )
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ForecastHeader(state, onRefresh, onSelectPlace, onSelectProfile, Modifier.padding(horizontal = 4.dp))
        val side = Modifier.padding(horizontal = 16.dp)
        VerdictCard(state, side)
        RefreshErrors(state, side)
        AltitudePicker(state.altitudeM, onAltitudeChange, side)
        val current = state.current
        val verdict = state.verdict
        if (current != null && verdict != null) {
            Column(side) {
                verdict.checks.forEach { CheckRow(it, current) }
                OtherConditions(state, current)
            }
        }
        Text(
            stringResource(R.string.weather_only),
            side,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VerdictCard(state: ForecastUiState, modifier: Modifier = Modifier) {
    val verdict = state.verdict
    val level = verdict?.level ?: Level.UNKNOWN
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(level.color)
            .padding(20.dp),
    ) {
        val onColor = level.onColor
        val current = state.current
        if (verdict != null && current != null && state.forecast != null) {
            val zone = state.forecast.value.zone
            val start = current.hour.time
            Text(
                stringResource(R.string.now_interval, start.clock(zone), (start + Duration.ofHours(1)).clock(zone)),
                style = MaterialTheme.typography.labelLarge,
                color = onColor,
            )
        }
        Text(
            if (state.forecast == null) stringResource(R.string.no_forecast_title) else level.label(),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = onColor,
        )
        Spacer(Modifier.height(4.dp))
        when {
            state.forecast == null -> CardLine(stringResource(R.string.no_forecast_body), onColor)
            verdict == null -> CardLine(stringResource(R.string.forecast_expired_body), onColor)
            else -> VerdictReasons(verdict, onColor)
        }
        if (state.forecast != null) {
            Spacer(Modifier.height(16.dp))
            DataAge(state, onColor)
        }
    }
}

@Composable
private fun VerdictReasons(verdict: Verdict, color: Color) {
    val missing = verdict.checks.filter { it.level == Level.UNKNOWN }.map { it.metric.label() }
    when {
        verdict.checks.isEmpty() -> CardLine(stringResource(R.string.all_limits_disabled), color)
        verdict.level == Level.GREEN -> CardLine(stringResource(R.string.within_limits), color)
        verdict.level != Level.UNKNOWN -> verdict.reasons.forEach {
            CardLine("${it.metric.label()} ${it.formattedValue()}", color)
        }
    }
    if (missing.isNotEmpty()) {
        CardLine(stringResource(R.string.missing_metrics, missing.joinToString(", ")), color)
    }
    when (verdict.icing) {
        Icing.RISK -> CardLine("❄ " + stringResource(R.string.icing_risk), color, FontWeight.Bold)
        Icing.UNKNOWN -> CardLine(stringResource(R.string.icing_unknown), color)
        Icing.NONE -> Unit
    }
}

@Composable
private fun CardLine(text: String, color: Color, weight: FontWeight? = null) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = weight, color = color)
}

@Composable
private fun DataAge(state: ForecastUiState, color: Color) {
    val forecast = state.forecast ?: return
    var line = stringResource(R.string.age_forecast, ageText(forecast.fetchedAt, state.now))
    if (state.isStale) line += " (" + stringResource(R.string.age_stale) + ")"
    val kp = state.kp?.let { stringResource(R.string.age_kp, ageText(it.fetchedAt, state.now)) }
        ?: stringResource(R.string.age_kp_missing)
    Text(
        line,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (state.isStale) FontWeight.Bold else null,
        color = color,
    )
    Text(kp, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun AltitudePicker(altitudeM: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var position by remember(altitudeM) { mutableFloatStateOf(altitudeM.toFloat()) }
    fun rounded() = (position / ALTITUDE_STEP).roundToInt() * ALTITUDE_STEP
    val label = stringResource(R.string.altitude)
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.metres, rounded()), style = MaterialTheme.typography.titleLarge)
        }
        Slider(
            value = position,
            onValueChange = { position = it },
            onValueChangeFinished = { onChange(rounded()) },
            valueRange = MIN_ALTITUDE..MAX_ALTITUDE,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun CheckRow(check: Check, current: HourAssessment) {
    val value = check.formattedValue()
    val direction = current.wind.directionDeg.takeIf { check.metric == Metric.WIND }
    ValueRow(
        check.metric.label(current.wind.gustsEstimated),
        if (direction == null) value else stringResource(R.string.wind_from, value, compass(direction)),
        level = check.level,
    )
}

@Composable
private fun OtherConditions(state: ForecastUiState, current: HourAssessment) {
    val missing = stringResource(R.string.value_missing)
    val hour = current.hour
    val zone = state.forecast?.value?.zone ?: return
    ValueRow(
        stringResource(R.string.temperature),
        hour.temperatureC?.let { stringResource(R.string.value_celsius, it.oneDecimal()) } ?: missing,
    )
    ValueRow(
        stringResource(R.string.precipitation_amount),
        hour.precipitationMm?.let { stringResource(R.string.value_mm, it.oneDecimal()) } ?: missing,
    )
    ValueRow(
        stringResource(R.string.clouds),
        hour.cloudCover?.let { stringResource(R.string.value_percent, it.whole()) } ?: missing,
    )
    val today = state.now.atZone(zone).toLocalDate()
    state.forecast.value.daylight.find { it.sunrise.atZone(zone).toLocalDate() == today }?.let {
        ValueRow(stringResource(R.string.sunrise), it.sunrise.clock(zone))
        ValueRow(stringResource(R.string.sunset), it.sunset.clock(zone))
    }
}

@Composable
private fun ValueRow(label: String, value: String, level: Level? = null) {
    val levelLabel = level?.label()
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(level?.color ?: Color.Transparent)
                .semantics { if (levelLabel != null) contentDescription = levelLabel },
        )
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
