package app.droneweather.core

import java.time.Instant
import java.time.ZoneId

/** Вітер на висоті [heightM] над землею. */
data class WindLevel(val heightM: Double, val speedMs: Double, val directionDeg: Double?)

data class HourForecast(
    val time: Instant,
    val temperatureC: Double?,
    val dewPointC: Double?,
    val precipitationMm: Double?,
    val precipitationProbability: Double?,
    val visibilityM: Double?,
    val cloudCover: Double?,
    val cloudCoverLow: Double?,
    val gusts10mMs: Double?,
    /** Відсортовано за висотою. */
    val wind: List<WindLevel>,
)

data class Daylight(val sunrise: Instant, val sunset: Instant)

data class Forecast(
    val zone: ZoneId,
    val hours: List<HourForecast>,
    val daylight: List<Daylight>,
)
