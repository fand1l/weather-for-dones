package app.droneweather

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.droneweather.data.AppDatabase
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

val NOW: Instant = Instant.parse("2026-12-27T12:40:00Z")

class MutableClock(var time: Instant = NOW) : Clock() {
    override fun instant() = time
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId) = this
}

fun testDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .build()

/** Доба погодинного прогнозу: зранку тихо, далі вітер посилюється, увечері сніг. */
fun weatherJson(windFactor: Double = 1.0): String {
    val start = Instant.parse("2026-12-26T22:00:00Z").epochSecond
    val hours = 0 until 48
    fun column(value: (Int) -> Any?) = hours.joinToString(",", "[", "]") { value(it).toString() }
    fun wind(base: Double) = column { "%.1f".format(java.util.Locale.ROOT, base * windFactor * (0.4 + it / 24.0)) }
    return """
        {"elevation":300.0,"utc_offset_seconds":7200,"timezone":"Europe/Kyiv","hourly":{
          "time":${column { start + it * 3600L }},
          "temperature_2m":${column { 4.0 - it * 0.3 }},
          "dew_point_2m":${column { 0.5 - it * 0.3 }},
          "precipitation":${column { if (it in 20..26) 0.6 else 0.0 }},
          "precipitation_probability":${column { if (it in 18..28) 70 else 10 }},
          "visibility":${column { if (it in 20..26) 2400.0 else 24140.0 }},
          "cloud_cover":${column { (it * 4).coerceAtMost(100) }},
          "cloud_cover_low":${column { if (it > 17) 80 else 10 }},
          "wind_gusts_10m":${wind(7.0)},
          "wind_speed_10m":${wind(4.0)}, "wind_direction_10m":${column { 300 }},
          "wind_speed_80m":${wind(6.5)}, "wind_direction_80m":${column { 310 }},
          "wind_speed_120m":${wind(7.5)}, "wind_direction_120m":${column { 315 }},
          "wind_speed_180m":${wind(8.5)}, "wind_direction_180m":${column { 320 }},
          "wind_speed_925hPa":${wind(11.0)}, "wind_direction_925hPa":${column { 325 }},
          "geopotential_height_925hPa":${column { 780.0 }},
          "wind_speed_900hPa":${wind(12.0)}, "wind_direction_900hPa":${column { 325 }},
          "geopotential_height_900hPa":${column { 1000.0 }}
        },"daily":{"time":[$start],"sunrise":[${start + 8 * 3600}],"sunset":[${start + 16 * 3600 + 1800}]}}
    """
}

val KP_JSON = (0 until 12).joinToString(",", "[", "]") {
    val time = Instant.parse("2026-12-27T00:00:00Z").plusSeconds(it * 10_800L).toString().removeSuffix("Z")
    """{"time_tag":"$time","kp":${if (it == 6) 5.33 else 2.67},"observed":"predicted","noaa_scale":null}"""
}
