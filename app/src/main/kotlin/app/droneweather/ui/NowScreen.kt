package app.droneweather.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private const val MIN_ALTITUDE = 10
private const val MAX_ALTITUDE = 500
private const val ALTITUDE_STEP = 10
private val ALTITUDE_PRESETS = listOf(30, 60, 120, 300)

@Composable
fun NowScreen(viewModel: ForecastViewModel, onAddPlace: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NowContent(
        state,
        onRefresh = viewModel::refresh,
        onSelectPlace = viewModel::selectPlace,
        onSelectProfile = viewModel::selectProfile,
        onAltitudePreview = viewModel::previewAltitude,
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
    onAltitudePreview: (Int) -> Unit,
    onAltitudeChange: (Int) -> Unit,
    onAddPlace: () -> Unit,
) {
    if (!state.isLoaded) return
    if (state.place == null) {
        NoPlaces(onAddPlace)
        return
    }
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        state = pull,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                pull, state.isRefreshing, Modifier.align(Alignment.TopCenter),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            ForecastHeader(state, onRefresh, onSelectPlace, onSelectProfile, onAddPlace)
            VerdictCard(state)
            RefreshErrors(state.refreshResult)
            Spacer(Modifier.height(16.dp))
            AltitudePicker(state.altitudeM, onAltitudePreview, onAltitudeChange)
            val current = state.current
            val verdict = state.verdict
            if (current != null && verdict != null) {
                Spacer(Modifier.height(16.dp))
                Metrics(verdict, current)
                Spacer(Modifier.height(16.dp))
                OtherConditions(state, current)
            }
            Text(
                stringResource(R.string.weather_only),
                Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VerdictCard(state: ForecastUiState) {
    val motion = MaterialTheme.motionScheme
    val verdict = state.verdict
    val level = verdict?.level ?: Level.UNKNOWN
    val container by animateColorAsState(level.color, motion.defaultEffectsSpec(), label = "verdict container")
    val onColor by animateColorAsState(level.onColor, motion.defaultEffectsSpec(), label = "verdict content")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLargeIncreased)
            .drawBehind { drawRect(container) }
            .animateContentSize(motion.defaultSpatialSpec())
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                VerdictTime(state, onColor)
                val headline = if (state.forecast == null) stringResource(R.string.no_forecast_title) else level.label()
                AnimatedContent(
                    headline,
                    transitionSpec = {
                        (slideInVertically(motion.defaultSpatialSpec()) { it / 2 } + fadeIn(motion.defaultEffectsSpec()))
                            .togetherWith(fadeOut(motion.fastEffectsSpec()))
                    },
                    label = "headline",
                ) {
                    Text(
                        it,
                        style = if (state.forecast == null) MaterialTheme.typography.headlineMediumEmphasized
                        else MaterialTheme.typography.displaySmallEmphasized,
                        fontWeight = FontWeight.ExtraBold,
                        color = onColor,
                        // «Обережно» на вузькому екрані має зменшитись, а не розірватися посеред слова.
                        autoSize = TextAutoSize.StepBased(22.sp, 36.sp),
                        maxLines = if (state.forecast == null) 2 else 1,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            LevelBadge(level, 88.dp, color = level.onColor.copy(alpha = 0.18f), iconColor = onColor)
        }
        Spacer(Modifier.height(8.dp))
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
private fun VerdictTime(state: ForecastUiState, color: Color) {
    val zone = state.forecast?.value?.zone ?: return
    val start = state.current?.hour?.time ?: return
    Text(
        stringResource(R.string.now_interval, start.clock(zone), (start + Duration.ofHours(1)).clock(zone)),
        style = MaterialTheme.typography.labelLargeEmphasized,
        color = color,
    )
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
private fun AltitudePicker(altitudeM: Int, onPreview: (Int) -> Unit, onChange: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.altitude)
    val slider = remember {
        SliderState(
            altitudeM.toFloat(),
            steps = (MAX_ALTITUDE - MIN_ALTITUDE) / ALTITUDE_STEP - 1,
            trackRange = MIN_ALTITUDE.toFloat()..MAX_ALTITUDE.toFloat(),
        )
    }
    val motion = MaterialTheme.motionScheme
    // Готова висота з кнопки: повзунок доїжджає до неї пружиною.
    LaunchedEffect(altitudeM) {
        if (slider.isDragging || slider.value.roundToInt() == altitudeM) return@LaunchedEffect
        slider.shouldAutoSnap = false
        try {
            animate(
                slider.value, altitudeM.toFloat(), animationSpec = motion.defaultSpatialSpec(),
            ) { value, _ -> slider.value = value.coerceIn(slider.trackRange) }
        } finally {
            slider.shouldAutoSnap = true
            slider.value = altitudeM.toFloat()
        }
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
                RollingText(
                    stringResource(R.string.metres, altitudeM),
                    altitudeM,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            }
            Slider(
                state = slider,
                onValueChange = {
                    if (it != slider.value) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    slider.value = it
                    onPreview(it.roundToInt())
                },
                onValueChangeFinished = { onChange(slider.value.roundToInt()) },
                modifier = Modifier.semantics { contentDescription = label },
                track = {
                    SliderDefaults.Track(
                        it,
                        trackCornerSize = 12.dp,
                        modifier = Modifier.height(36.dp),
                        // П'ятдесят поділок злилися б у суцільну смугу.
                        drawTick = { _, _ -> },
                    )
                },
            )
            AltitudePresets(altitudeM) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onChange(it)
            }
        }
    }
}

@Composable
private fun AltitudePresets(altitudeM: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        ALTITUDE_PRESETS.forEachIndexed { index, preset ->
            ToggleButton(
                checked = preset == altitudeM,
                onCheckedChange = { onSelect(preset) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    ALTITUDE_PRESETS.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(stringResource(R.string.metres, preset), maxLines = 1) }
        }
    }
}

@Composable
private fun Metrics(verdict: Verdict, current: HourAssessment) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        verdict.checks.forEachIndexed { index, check ->
            val value = animatedCheck(check).formattedValue()
            val direction = current.wind.directionDeg.takeIf { check.metric == Metric.WIND }
            ValueRow(
                index,
                verdict.checks.size,
                check.metric.label(current.wind.gustsEstimated),
                if (direction == null) value else stringResource(R.string.wind_from, value, compass(direction)),
                level = check.level,
            )
        }
    }
}

@Composable
private fun animatedCheck(check: Check): Check {
    val value = check.value ?: return check
    return check.copy(value = animatedNumber(value))
}

@Composable
private fun OtherConditions(state: ForecastUiState, current: HourAssessment) {
    val missing = stringResource(R.string.value_missing)
    val hour = current.hour
    val forecast = state.forecast?.value ?: return
    val today = state.now.atZone(forecast.zone).toLocalDate()
    val daylight = forecast.daylight.find { it.sunrise.atZone(forecast.zone).toLocalDate() == today }
    val rows = listOfNotNull(
        stringResource(R.string.temperature) to
            (hour.temperatureC?.let { stringResource(R.string.value_celsius, it.oneDecimal()) } ?: missing),
        stringResource(R.string.precipitation_amount) to
            (hour.precipitationMm?.let { stringResource(R.string.value_mm, it.oneDecimal()) } ?: missing),
        stringResource(R.string.clouds) to
            (hour.cloudCover?.let { stringResource(R.string.value_percent, it.whole()) } ?: missing),
        daylight?.let { stringResource(R.string.sunrise) to it.sunrise.clock(forecast.zone) },
        daylight?.let { stringResource(R.string.sunset) to it.sunset.clock(forecast.zone) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { index, (label, value) -> ValueRow(index, rows.size, label, value) }
    }
}

@Composable
private fun ValueRow(index: Int, count: Int, label: String, value: String, level: Level? = null) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.semantics(mergeDescendants = true) {},
        leadingContent = level?.let { { LevelBadge(it, 24.dp) } },
        trailingContent = { Text(value, style = MaterialTheme.typography.titleMediumEmphasized) },
        verticalAlignment = Alignment.CenterVertically,
    ) { Text(label) }
}
