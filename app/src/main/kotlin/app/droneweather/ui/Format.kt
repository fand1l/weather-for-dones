package app.droneweather.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import app.droneweather.R
import app.droneweather.core.Check
import app.droneweather.core.Level
import app.droneweather.core.Metric
import app.droneweather.data.DataError
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Ukrainian = Locale.forLanguageTag("uk")
private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm", Ukrainian)
private val DayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Ukrainian)

fun Instant.clock(zone: ZoneId): String = TimeFormat.format(atZone(zone))
fun Instant.day(zone: ZoneId): String =
    DayFormat.format(atZone(zone)).replaceFirstChar { it.titlecase(Ukrainian) }

fun Double.oneDecimal(): String = String.format(Ukrainian, "%.1f", this)
fun Double.whole(): String = roundToInt().toString()

fun kilometres(metres: Double): String =
    (metres / 1000).let { if (it < 10) it.oneDecimal() else it.whole() }

@Composable
fun Level.label(): String = stringResource(
    when (this) {
        Level.GREEN -> R.string.level_green
        Level.UNKNOWN -> R.string.level_unknown
        Level.YELLOW -> R.string.level_yellow
        Level.RED -> R.string.level_red
    },
)

@Composable
fun Metric.label(gustsEstimated: Boolean = false): String = stringResource(
    when (this) {
        Metric.WIND -> R.string.metric_wind
        Metric.GUSTS -> if (gustsEstimated) R.string.metric_gusts_estimated else R.string.metric_gusts
        Metric.PRECIPITATION -> R.string.metric_precipitation
        Metric.VISIBILITY -> R.string.metric_visibility
        Metric.KP -> R.string.metric_kp
    },
)

@Composable
fun Check.formattedValue(): String {
    val value = value ?: return stringResource(R.string.value_missing)
    return when (metric) {
        Metric.WIND, Metric.GUSTS -> stringResource(R.string.value_ms, value.oneDecimal())
        Metric.PRECIPITATION -> stringResource(R.string.value_percent, value.whole())
        Metric.VISIBILITY -> stringResource(R.string.value_km, kilometres(value))
        Metric.KP -> value.oneDecimal()
    }
}

@Composable
fun compass(degrees: Double): String =
    stringArrayResource(R.array.compass)[(degrees / 45).roundToInt().mod(8)]

@Composable
fun ageText(fetchedAt: Instant, now: Instant): String {
    val age = Duration.between(fetchedAt, now)
    return when {
        age.toMinutes() < 1 -> stringResource(R.string.age_now)
        age.toHours() < 1 -> stringResource(R.string.age_minutes, age.toMinutes())
        age.toDays() < 1 -> stringResource(R.string.age_hours, age.toHours(), age.toMinutes() % 60)
        else -> stringResource(R.string.age_days, age.toDays(), age.toHours() % 24)
    }
}

@Composable
fun DataError.message(): String = when (this) {
    DataError.Network -> stringResource(R.string.error_network)
    DataError.Format -> stringResource(R.string.error_format)
    is DataError.Server ->
        if (code == 429) stringResource(R.string.error_rate_limit) else stringResource(R.string.error_server, code)
}
