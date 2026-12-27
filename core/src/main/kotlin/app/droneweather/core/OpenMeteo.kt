package app.droneweather.core

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object OpenMeteo {
    private val surfaceHeights = listOf(10, 80, 120, 180)
    private val pressureLevels = listOf(975, 950, 925, 900, 850)

    private val hourlyVariables = listOf(
        "temperature_2m", "dew_point_2m", "precipitation", "precipitation_probability",
        "visibility", "cloud_cover", "cloud_cover_low", "wind_gusts_10m",
    ) + surfaceHeights.flatMap { listOf("wind_speed_${it}m", "wind_direction_${it}m") } +
        pressureLevels.flatMap {
            listOf("wind_speed_${it}hPa", "wind_direction_${it}hPa", "geopotential_height_${it}hPa")
        }

    fun url(location: CoarseLocation): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${location.latitude}&longitude=${location.longitude}" +
            "&hourly=${hourlyVariables.joinToString(",")}" +
            "&daily=sunrise,sunset&wind_speed_unit=ms&timezone=auto&timeformat=unixtime"

    /** @throws IllegalArgumentException якщо відповідь не схожа на прогноз. */
    fun parse(body: String): Forecast {
        val root = Json.parseToJsonElement(body).jsonObject
        val hourly = requireNotNull(root["hourly"]) { "no hourly" }.jsonObject
        val times = requireNotNull(hourly.numbers("time")) { "no hourly.time" }
        require(times.isNotEmpty() && times.none { it == null }) { "bad hourly.time" }
        val elevation = root["elevation"]?.jsonPrimitive?.doubleOrNull
        val columns = hourlyVariables.associateWith { hourly.numbers(it) }

        fun at(name: String, i: Int): Double? = columns[name]?.getOrNull(i)

        val hours = times.mapIndexed { i, time ->
            HourForecast(
                time = Instant.ofEpochSecond(time!!.toLong()),
                temperatureC = at("temperature_2m", i),
                dewPointC = at("dew_point_2m", i),
                precipitationMm = at("precipitation", i),
                precipitationProbability = at("precipitation_probability", i),
                visibilityM = at("visibility", i),
                cloudCover = at("cloud_cover", i),
                cloudCoverLow = at("cloud_cover_low", i),
                gusts10mMs = at("wind_gusts_10m", i),
                wind = windLevels(elevation) { name -> at(name, i) },
            )
        }

        val daily = root["daily"]?.jsonObject
        val sunrises = daily?.numbers("sunrise").orEmpty()
        val sunsets = daily?.numbers("sunset").orEmpty()
        val daylight = sunrises.zip(sunsets) { rise, set ->
            // За полярного дня чи ночі сходу й заходу немає.
            if (rise == null || set == null || set <= rise) null
            else Daylight(Instant.ofEpochSecond(rise.toLong()), Instant.ofEpochSecond(set.toLong()))
        }.filterNotNull()

        return Forecast(zone(root), hours, daylight)
    }

    private fun windLevels(elevation: Double?, value: (String) -> Double?): List<WindLevel> {
        val surface = surfaceHeights.mapNotNull { height ->
            value("wind_speed_${height}m")?.let {
                WindLevel(height.toDouble(), it, value("wind_direction_${height}m"))
            }
        }
        if (elevation == null) return surface
        // geopotential_height рахується від рівня моря, а висота польоту — від землі.
        val upper = pressureLevels.mapNotNull { level ->
            val height = value("geopotential_height_${level}hPa")?.minus(elevation)
            val speed = value("wind_speed_${level}hPa")
            if (height == null || speed == null || height <= surfaceHeights.last()) null
            else WindLevel(height, speed, value("wind_direction_${level}hPa"))
        }
        return surface + upper.sortedBy { it.heightM }
    }

    private fun zone(root: JsonObject): ZoneId =
        try {
            ZoneId.of(root["timezone"]?.jsonPrimitive?.contentOrNull.orEmpty())
        } catch (_: DateTimeException) {
            ZoneOffset.ofTotalSeconds(root["utc_offset_seconds"]?.jsonPrimitive?.intOrNull ?: 0)
        }

    private fun JsonObject.numbers(name: String): List<Double?>? =
        get(name)?.jsonArray?.map { it.jsonPrimitive.doubleOrNull }
}
