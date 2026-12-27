package app.droneweather.core

import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ParsingTest {
    private val body = """
        {"latitude":49.8,"longitude":24.0,"elevation":300.0,"utc_offset_seconds":7200,"timezone":"Europe/Kyiv",
         "hourly":{"time":[1798372800,1798376400],
           "temperature_2m":[1.5,null],"visibility":[24140.0,null],"wind_gusts_10m":[7.2,8.0],
           "wind_speed_10m":[3.0,3.5],"wind_direction_10m":[270,280],
           "wind_speed_80m":[null,6.0],
           "wind_speed_120m":[7.0,7.5],
           "wind_speed_180m":[8.0,8.5],
           "wind_speed_975hPa":[7.5,7.5],"geopotential_height_975hPa":[330.0,330.0],
           "wind_speed_925hPa":[11.0,11.5],"geopotential_height_925hPa":[770.0,775.0],
           "wind_speed_850hPa":[15.0,null],"geopotential_height_850hPa":[1450.0,1460.0]},
         "daily":{"time":[1798322400],"sunrise":[1798352400],"sunset":[1798381800]}}
    """

    @Test
    fun `parses hours with gaps as missing values`() {
        val forecast = OpenMeteo.parse(body)
        assertEquals(ZoneId.of("Europe/Kyiv"), forecast.zone)
        assertEquals(2, forecast.hours.size)
        val (first, second) = forecast.hours
        assertEquals(Instant.ofEpochSecond(1798372800), first.time)
        assertEquals(24140.0, first.visibilityM)
        assertNull(second.visibilityM)
        assertNull(first.cloudCover)
        assertEquals(1, forecast.daylight.size)
    }

    @Test
    fun `pressure levels are converted to height above ground and dropped below 180 m`() {
        val (first, second) = OpenMeteo.parse(body).hours
        assertEquals(listOf(10.0, 120.0, 180.0, 470.0, 1150.0), first.wind.map { it.heightM })
        assertEquals(listOf(10.0, 80.0, 120.0, 180.0, 475.0), second.wind.map { it.heightM })
    }

    @Test
    fun `without elevation pressure levels are unusable`() {
        val hour = OpenMeteo.parse(body.replace("\"elevation\":300.0,", "")).hours.first()
        assertEquals(180.0, hour.wind.last().heightM)
    }

    @Test
    fun `rejects bodies that are not a forecast`() {
        listOf("<html>", "[]", "{}", """{"error":true,"reason":"x"}""", """{"hourly":{"time":[]}}""").forEach {
            assertFailsWith<IllegalArgumentException>(it) { OpenMeteo.parse(it) }
        }
    }

    @Test
    fun `parses the object format of Kp`() {
        val kp = Noaa.parseKp(
            """[{"time_tag":"2026-12-27T09:00:00","kp":2.33,"observed":"observed","noaa_scale":null},
                {"time_tag":"2026-12-27T12:00:00","kp":5.67,"observed":"predicted","noaa_scale":"G1"}]""",
        )
        assertEquals(2.33, kp.at(Instant.parse("2026-12-27T11:59:59Z")))
        assertEquals(5.67, kp.at(Instant.parse("2026-12-27T12:00:00Z")))
        assertNull(kp.at(Instant.parse("2026-12-27T15:00:00Z")))
        assertNull(kp.at(Instant.parse("2026-12-27T08:59:59Z")))
    }

    @Test
    fun `parses a real NOAA forecast of 27 December 2026`() {
        val kp = Noaa.parseKp(javaClass.getResource("/kp-forecast-2026-12-27.json")!!.readText())
        assertEquals(1.67, kp.at(Instant.parse("2026-12-20T01:30:00Z")))
        assertEquals(1.67, kp.at(Instant.parse("2026-12-30T02:59:59Z")))
        assertNull(kp.at(Instant.parse("2026-12-30T03:00:00Z")))
    }

    @Test
    fun `parses the capitalised key of the observed Kp file`() {
        val kp = Noaa.parseKp(
            """[{"time_tag": "2026-12-27T12:00:00", "Kp": 1.0, "a_running": 4, "station_count": 8}]""",
        )
        assertEquals(1.0, kp.at(Instant.parse("2026-12-27T12:00:00Z")))
    }

    @Test
    fun `parses the old table format of Kp`() {
        val kp = Noaa.parseKp(
            """[["time_tag","kp","observed","noaa_scale"],["2026-03-01 00:00:00","3.67","observed",null]]""",
        )
        assertEquals(3.67, kp.at(Instant.parse("2026-03-01T01:00:00Z")))
    }

    @Test
    fun `gap between Kp intervals is missing data`() {
        val kp = Noaa.parseKp(
            """[{"time_tag":"2026-12-27T00:00:00","kp":1},{"time_tag":"2026-12-27T09:00:00","kp":1}]""",
        )
        assertNull(kp.at(Instant.parse("2026-12-27T04:00:00Z")))
    }

    @Test
    fun `rejects Kp bodies without values`() {
        listOf("[]", "{}", "<html>", """[{"time":"x","k":1}]""", """[{"time_tag":"2026-12-27T00:00:00","kp":-1}]""")
            .forEach { assertFailsWith<IllegalArgumentException>(it) { Noaa.parseKp(it) } }
    }

    @Test
    fun `satellite summary counts only satellites with a signal`() {
        val summary = summarize(
            listOf(40.0, 38.0, 36.0, 34.0, 10.0).map { Satellite("GPS", it, usedInFix = it > 30) } +
                Satellite("Galileo", 0.0, usedInFix = false),
        )
        assertEquals(5, summary.visible)
        assertEquals(4, summary.usedInFix)
        assertEquals(37.0, summary.signalDbHz)
        assertEquals(listOf("GPS" to 5), summary.byConstellation)
    }
}
