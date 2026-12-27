package app.droneweather.core

import kotlin.math.ln
import kotlin.math.max

data class WindAtHeight(
    val speedMs: Double?,
    val directionDeg: Double?,
    val gustsMs: Double?,
    /** Прогноз поривів є лише для 10 м, вище це оцінка. */
    val gustsEstimated: Boolean,
)

fun windAt(hour: HourForecast, heightM: Double): WindAtHeight {
    val level = interpolate(hour.wind, heightM)
    val wind10 = hour.wind.firstOrNull { it.heightM == 10.0 }?.speedMs
    val gusts10 = hour.gusts10mMs
    val estimated = heightM > 10
    val gusts = when {
        !estimated -> gusts10
        level == null || wind10 == null || gusts10 == null -> null
        else -> level.speedMs + max(0.0, gusts10 - wind10)
    }
    return WindAtHeight(level?.speedMs, level?.directionDeg, gusts, estimated)
}

/**
 * Інтерполяція за логарифмом висоти: біля землі вітер росте швидко, а далі повільніше, тож
 * лінійна між 10 і 80 м занижувала б його саме на типових висотах польоту.
 * Поза межами наявних рівнів значення не вигадуємо.
 */
internal fun interpolate(levels: List<WindLevel>, heightM: Double): WindLevel? {
    val lowest = levels.firstOrNull() ?: return null
    if (heightM < lowest.heightM) return if (lowest.heightM <= 10) lowest else null
    if (heightM == lowest.heightM) return lowest
    val upperIndex = levels.indexOfFirst { it.heightM >= heightM }
    if (upperIndex < 1) return null
    val low = levels[upperIndex - 1]
    val high = levels[upperIndex]
    val fraction = ln(heightM / low.heightM) / ln(high.heightM / low.heightM)
    return WindLevel(
        heightM,
        low.speedMs + (high.speedMs - low.speedMs) * fraction,
        interpolateDirection(low.directionDeg, high.directionDeg, fraction),
    )
}

private fun interpolateDirection(from: Double?, to: Double?, fraction: Double): Double? {
    if (from == null || to == null) return null
    val shortestTurn = (to - from + 540).mod(360.0) - 180
    return (from + shortestTurn * fraction).mod(360.0)
}
