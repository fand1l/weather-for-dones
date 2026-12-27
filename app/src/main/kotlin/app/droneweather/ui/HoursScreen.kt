package app.droneweather.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.HourAssessment
import app.droneweather.core.Icing
import app.droneweather.core.Level
import app.droneweather.core.Metric
import java.time.ZoneId

private val TimeWidth = 76.dp
private val CellWidth = 64.dp

@Composable
fun HoursScreen(viewModel: ForecastViewModel, onAddPlace: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HoursContent(state, viewModel::refresh, viewModel::selectPlace, viewModel::selectProfile, onAddPlace)
}

@Composable
internal fun HoursContent(
    state: ForecastUiState,
    onRefresh: () -> Unit,
    onSelectPlace: (Long) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onAddPlace: () -> Unit,
) {
    if (!state.isLoaded) return
    if (state.place == null) {
        NoPlaces(onAddPlace)
        return
    }
    Column(Modifier.fillMaxSize()) {
        ForecastHeader(
            state, onRefresh, onSelectPlace, onSelectProfile, onAddPlace, Modifier.padding(horizontal = 16.dp),
        )
        RefreshErrors(state.refreshResult, Modifier.padding(horizontal = 16.dp))
        if (state.forecast == null || state.upcoming.isEmpty()) {
            EmptyMessage(
                stringResource(R.string.no_forecast_title),
                stringResource(
                    if (state.forecast == null) R.string.no_forecast_body else R.string.forecast_expired_body,
                ),
                stringResource(R.string.refresh),
                onRefresh,
            )
        } else {
            HoursTable(state, state.forecast.value.zone, state.forecast.fetchedAt.let { ageText(it, state.now) })
        }
    }
}

@Composable
private fun HoursTable(state: ForecastUiState, zone: ZoneId, age: String) {
    val scroll = rememberScrollState()
    val days = remember(state.upcoming, zone) {
        state.upcoming.groupBy { it.hour.time.atZone(zone).toLocalDate() }.values.toList()
    }
    Text(
        stringResource(R.string.age_forecast, age),
        Modifier.padding(horizontal = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (state.isStale) FontWeight.Bold else null,
    )
    Surface(
        Modifier.fillMaxSize().padding(horizontal = 8.dp).padding(top = 8.dp),
        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0)),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            HeaderRow(scroll, gustsEstimated = state.upcoming.first().wind.gustsEstimated)
            HourRows(state, days, zone, scroll)
        }
    }
}

@Composable
private fun HourRows(state: ForecastUiState, days: List<List<HourAssessment>>, zone: ZoneId, scroll: ScrollState) {
    val motion = MaterialTheme.motionScheme
    LazyColumn(Modifier.fillMaxSize()) {
        days.forEach { hours ->
            stickyHeader(key = "day-${hours.first().hour.time.epochSecond}") {
                Text(
                    hours.first().hour.time.day(zone),
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(hours, key = { it.hour.time.epochSecond }) {
                HourRow(
                    it,
                    zone,
                    scroll,
                    Modifier.animateItem(
                        motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec(),
                    ),
                )
            }
        }
        item(key = "caption") {
            Text(
                stringResource(R.string.table_caption, state.altitudeM),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HeaderRow(scroll: ScrollState, gustsEstimated: Boolean) {
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        HeaderCell(stringResource(R.string.column_time), TimeWidth)
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            listOf(
                R.string.column_wind,
                if (gustsEstimated) R.string.column_gusts_estimated else R.string.column_gusts,
                R.string.column_precipitation,
                R.string.column_visibility,
                R.string.column_clouds,
                R.string.column_temperature,
                R.string.column_kp,
            ).forEach { HeaderCell(stringResource(it), CellWidth) }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp) {
    Text(
        text,
        Modifier.width(width),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun HourRow(row: HourAssessment, zone: ZoneId, scroll: ScrollState, modifier: Modifier) {
    val hour = row.hour
    val missing = stringResource(R.string.value_missing)
    val levels = row.verdict.checks.associate { it.metric to it.level }
    Row(modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        TimeCell(row, zone)
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            Cell(row.wind.speedMs?.oneDecimal() ?: missing, levels[Metric.WIND])
            Cell(row.wind.gustsMs?.oneDecimal() ?: missing, levels[Metric.GUSTS])
            Cell(
                (hour.precipitationProbability?.whole() ?: missing) +
                    " / " + (hour.precipitationMm?.oneDecimal() ?: missing),
                levels[Metric.PRECIPITATION],
            )
            Cell(hour.visibilityM?.let(::kilometres) ?: missing, levels[Metric.VISIBILITY])
            Cell(hour.cloudCover?.whole() ?: missing)
            Cell(hour.temperatureC?.whole() ?: missing)
            Cell(row.kp?.oneDecimal() ?: missing, levels[Metric.KP])
        }
    }
}

@Composable
private fun TimeCell(row: HourAssessment, zone: ZoneId) {
    val level = row.verdict.level
    val icing = row.verdict.icing == Icing.RISK
    val time = row.hour.time.clock(zone)
    val description = listOfNotNull(
        time,
        level.label(),
        if (icing) stringResource(R.string.icing_risk) else null,
    ).joinToString(", ")
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val container by animateColorAsState(level.color, effects, label = "hour container")
    val content by animateColorAsState(level.onColor, effects, label = "hour content")
    Box(Modifier.width(TimeWidth).padding(horizontal = 6.dp, vertical = 4.dp)) {
        Text(
            if (icing) "$time ❄" else time,
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .drawBehind { drawRect(container) }
                .padding(vertical = 10.dp)
                .semantics { contentDescription = description },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            color = content,
        )
    }
}

@Composable
private fun RowScope.Cell(text: String, level: Level? = null) {
    val alarming = level == Level.YELLOW || level == Level.RED
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val container by animateColorAsState(
        if (alarming) level.color else level?.color?.copy(alpha = 0f) ?: Color.Transparent, effects, label = "cell container",
    )
    val content by animateColorAsState(
        if (alarming) level.onColor else MaterialTheme.colorScheme.onSurface, effects, label = "cell content",
    )
    val description = if (alarming) "$text, ${level.label()}" else text
    Text(
        text,
        Modifier
            .width(CellWidth)
            .align(Alignment.CenterVertically)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(container) }
            .padding(vertical = 8.dp)
            .semantics { contentDescription = description },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        color = content,
    )
}
