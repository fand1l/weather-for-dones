package app.droneweather.core

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindTest {
    private val levels = listOf(
        WindLevel(10.0, 4.0, 350.0),
        WindLevel(80.0, 8.0, 10.0),
        WindLevel(120.0, 9.0, 20.0),
        WindLevel(180.0, 10.0, 30.0),
        WindLevel(450.0, 14.0, 40.0),
    )

    private fun hour(wind: List<WindLevel> = levels, gusts: Double? = 7.0) = testHour(wind = wind, gusts = gusts)

    @Test
    fun `exact level is returned unchanged`() {
        levels.forEach { assertEquals(it.speedMs, interpolate(levels, it.heightM)!!.speedMs, 1e-9) }
    }

    @Test
    fun `between levels follows the logarithm of height`() {
        // ln(30/10) / ln(80/10) = 0.52832
        assertEquals(6.1133, interpolate(levels, 30.0)!!.speedMs, 1e-3)
    }

    @Test
    fun `interpolates between 180 m and a pressure level`() {
        val speed = interpolate(levels, 300.0)!!.speedMs
        assertTrue(speed > 10.0 && speed < 14.0)
    }

    @Test
    fun `direction turns the short way through north`() {
        val direction = assertNotNull(interpolate(levels, 28.2843)!!.directionDeg)
        assertEquals(0.0, (direction + 180).mod(360.0) - 180, 0.01)
    }

    @Test
    fun `below 10 m uses the 10 m wind`() {
        assertEquals(4.0, interpolate(levels, 3.0)!!.speedMs)
    }

    @Test
    fun `never extrapolates above the highest level`() {
        assertNull(interpolate(levels, 451.0))
        assertNull(interpolate(emptyList(), 50.0))
        assertNull(interpolate(levels.drop(1), 50.0))
    }

    @Test
    fun `gusts aloft add the surface gust excess and are marked as an estimate`() {
        val wind = windAt(hour(), 80.0)
        assertEquals(11.0, wind.gustsMs!!, 1e-9)
        assertTrue(wind.gustsEstimated)
    }

    @Test
    fun `gusts at 10 m are the forecast itself`() {
        val wind = windAt(hour(), 10.0)
        assertEquals(7.0, wind.gustsMs)
        assertFalse(wind.gustsEstimated)
    }

    @Test
    fun `gusts below mean wind do not reduce the estimate`() {
        assertEquals(8.0, windAt(hour(gusts = 3.0), 80.0).gustsMs!!, 1e-9)
    }

    @Test
    fun `gusts are unknown when any input is missing`() {
        assertNull(windAt(hour(gusts = null), 80.0).gustsMs)
        assertNull(windAt(hour(), 1000.0).gustsMs)
    }
}

internal fun testHour(
    time: Instant = Instant.parse("2026-12-27T12:00:00Z"),
    wind: List<WindLevel> = listOf(WindLevel(10.0, 3.0, 0.0), WindLevel(120.0, 5.0, 0.0)),
    gusts: Double? = 5.0,
    temperature: Double? = 15.0,
    dewPoint: Double? = 5.0,
    precipitation: Double? = 0.0,
    probability: Double? = 0.0,
    visibility: Double? = 20_000.0,
    lowCloud: Double? = 0.0,
) = HourForecast(time, temperature, dewPoint, precipitation, probability, visibility, 0.0, lowCloud, gusts, wind)
