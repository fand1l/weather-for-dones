package app.droneweather.core

import java.time.Duration
import java.time.Instant
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/** Від кращого до гіршого. UNKNOWN гірший за GREEN: без даних не можна сказати «летіти». */
enum class Level { GREEN, UNKNOWN, YELLOW, RED }

@Serializable
enum class Metric(val lowerIsWorse: Boolean = false) {
    WIND, GUSTS, PRECIPITATION, VISIBILITY(lowerIsWorse = true), KP
}

/** Одиниці: м/с, %, метри видимості, бали Kp. */
@Serializable
data class Limit(val yellow: Double, val red: Double, val enabled: Boolean = true)

data class DroneProfile(val id: Long, val name: String, val limits: Map<Metric, Limit>) {
    companion object {
        /** Орієнтовні пороги, не з інструкції до конкретного дрона. */
        val DEFAULT_LIMITS = mapOf(
            Metric.WIND to Limit(8.0, 12.0),
            Metric.GUSTS to Limit(10.0, 14.0),
            Metric.PRECIPITATION to Limit(30.0, 60.0),
            Metric.VISIBILITY to Limit(3000.0, 1000.0),
            Metric.KP to Limit(5.0, 7.0),
        )
    }
}

data class Check(val metric: Metric, val value: Double?, val level: Level)

enum class Icing { NONE, UNKNOWN, RISK }

data class Verdict(val checks: List<Check>, val icing: Icing) {
    val level: Level = checks.maxOfOrNull { it.level } ?: Level.UNKNOWN

    /** Показники, що визначили колір. */
    val reasons: List<Check> = if (level == Level.GREEN) emptyList() else checks.filter { it.level == level }
}

data class HourAssessment(
    val hour: HourForecast,
    val wind: WindAtHeight,
    val kp: Double?,
    val verdict: Verdict,
)

/** Порівнює значення з точністю, з якою його видно на екрані: «10,0» за порога 10 не має бути зеленим. */
fun Metric.levelOf(value: Double?, limit: Limit): Level {
    if (value == null || value.isNaN()) return Level.UNKNOWN
    val shown = if (this == Metric.VISIBILITY) value else (value * 10).roundToLong() / 10.0
    return when {
        if (lowerIsWorse) shown < limit.red else shown >= limit.red -> Level.RED
        if (lowerIsWorse) shown < limit.yellow else shown >= limit.yellow -> Level.YELLOW
        else -> Level.GREEN
    }
}

fun assess(hour: HourForecast, kp: Double?, heightM: Double, limits: Map<Metric, Limit>): HourAssessment {
    val wind = windAt(hour, heightM)
    val checks = Metric.entries.mapNotNull { metric ->
        val limit = limits[metric]?.takeIf { it.enabled } ?: return@mapNotNull null
        val value = when (metric) {
            Metric.WIND -> wind.speedMs
            Metric.GUSTS -> wind.gustsMs
            Metric.PRECIPITATION -> hour.precipitationProbability
            Metric.VISIBILITY -> hour.visibilityM
            Metric.KP -> kp
        }
        Check(metric, value, metric.levelOf(value, limit))
    }
    return HourAssessment(hour, wind, kp, Verdict(checks, icing(hour)))
}

fun assessAll(
    forecast: Forecast,
    kp: KpForecast?,
    heightM: Double,
    limits: Map<Metric, Limit>,
): List<HourAssessment> = forecast.hours.map { assess(it, kp?.at(it.time), heightM, limits) }

/**
 * Вердикт на [now]. Пориви й опади в Open-Meteo стосуються години, що передує мітці часу, тож
 * для 14:40 потрібні обидві мітки, 14:00 і 15:00; з кожного показника береться гірше значення.
 * Повертає null, якщо прогноз не покриває цей час.
 */
fun currentVerdict(hours: List<HourAssessment>, now: Instant): Verdict? {
    val index = currentHourIndex(hours.map { it.hour }, now) ?: return null
    val current = hours[index].verdict
    val next = hours.getOrNull(index + 1)?.verdict ?: return null
    val checks = current.checks.zip(next.checks) { a, b -> worse(a, b) }
    return Verdict(checks, maxOf(current.icing, next.icing))
}

fun currentHourIndex(hours: List<HourForecast>, now: Instant): Int? =
    hours.indexOfLast { it.time <= now }
        .takeIf { it >= 0 && now < hours[it].time + Duration.ofHours(1) }

private fun worse(a: Check, b: Check): Check {
    if (a.level != b.level) return if (a.level > b.level) a else b
    if (a.value == null || b.value == null) return a
    val bIsWorse = if (a.metric.lowerIsWorse) b.value < a.value else b.value > a.value
    return if (bIsWorse) b else a
}

private const val FOG_VISIBILITY_M = 1000.0
private const val FOG_DEW_POINT_SPREAD_C = 1.0
private const val LOW_CLOUD_PERCENT = 50.0

fun icing(hour: HourForecast): Icing {
    val temperature = hour.temperatureC ?: return Icing.UNKNOWN
    if (temperature !in -10.0..2.0) return Icing.NONE
    val conditions = listOf(
        hour.precipitationMm?.let { it > 0 },
        hour.visibilityM?.let { it < FOG_VISIBILITY_M },
        hour.dewPointC?.let { temperature - it <= FOG_DEW_POINT_SPREAD_C },
        hour.cloudCoverLow?.let { it >= LOW_CLOUD_PERCENT },
    )
    return when {
        conditions.any { it == true } -> Icing.RISK
        conditions.any { it == null } -> Icing.UNKNOWN
        else -> Icing.NONE
    }
}

/** Червоний поріг не може спрацьовувати пізніше за жовтий. */
fun Metric.isConsistent(limit: Limit): Boolean =
    limit.yellow >= 0 && limit.red >= 0 &&
        if (lowerIsWorse) limit.red <= limit.yellow else limit.red >= limit.yellow
