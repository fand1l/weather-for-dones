package app.droneweather.core

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Kp за тригодинними інтервалами; ключ — початок інтервалу. */
data class KpForecast(private val intervals: Map<Instant, Double>) {
    private val sorted = intervals.toSortedMap()

    fun at(time: Instant): Double? {
        val start = sorted.headMap(time.plusNanos(1)).takeIf { it.isNotEmpty() }?.lastKey() ?: return null
        return if (time < start + INTERVAL) sorted[start] else null
    }

    private companion object {
        val INTERVAL: Duration = Duration.ofHours(3)
    }
}

object Noaa {
    /** Містить і виміряні значення за минулі дні, і прогноз на три дні, тому другий файл не потрібен. */
    const val KP_URL = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json"

    /**
     * Розуміє обидва формати: масив об'єктів (з березня 2026) і старий масив масивів із
     * заголовком у першому рядку.
     *
     * @throws IllegalArgumentException якщо жодного значення не знайдено.
     */
    fun parseKp(body: String): KpForecast {
        val rows = Json.parseToJsonElement(body).jsonArray
        val records = if (rows.firstOrNull() is JsonArray) fromTable(rows) else rows.filterIsInstance<JsonObject>()
        val intervals = records.mapNotNull { record ->
            val fields = record.entries.associate { (key, value) -> key.lowercase() to value }
            val time = fields["time_tag"]?.jsonPrimitive?.contentOrNull?.let(::parseUtc)
            val kp = (fields["kp"] ?: fields["kp_index"])?.jsonPrimitive?.doubleOrNull
            if (time == null || kp == null || kp !in 0.0..9.0) null else time to kp
        }.toMap()
        require(intervals.isNotEmpty()) { "no Kp values" }
        return KpForecast(intervals)
    }

    private fun fromTable(rows: JsonArray): List<Map<String, JsonElement>> {
        val header = rows.first().jsonArray.map { it.jsonPrimitive.content }
        return rows.drop(1).map { header.zip(it.jsonArray).toMap() }
    }

    private fun parseUtc(text: String): Instant? =
        try {
            LocalDateTime.parse(text.trim().removeSuffix("Z").replace(' ', 'T')).toInstant(ZoneOffset.UTC)
        } catch (_: DateTimeException) {
            null
        }
}
