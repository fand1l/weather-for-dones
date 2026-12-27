package app.droneweather.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VerdictTest {
    private val limits = DroneProfile.DEFAULT_LIMITS
    private val noon = Instant.parse("2026-12-27T12:00:00Z")

    private fun verdict(hour: HourForecast, kp: Double? = 2.0, height: Double = 10.0) =
        assess(hour, kp, height, limits).verdict

    private fun levelOf(metric: Metric, value: Double?) = metric.levelOf(value, limits.getValue(metric))

    @Test
    fun `limits are inclusive for rising metrics`() {
        assertEquals(Level.GREEN, levelOf(Metric.WIND, 7.94))
        assertEquals(Level.YELLOW, levelOf(Metric.WIND, 7.95))
        assertEquals(Level.YELLOW, levelOf(Metric.WIND, 8.0))
        assertEquals(Level.RED, levelOf(Metric.WIND, 12.0))
        assertEquals(Level.YELLOW, levelOf(Metric.GUSTS, 10.0))
        assertEquals(Level.RED, levelOf(Metric.GUSTS, 14.0))
        assertEquals(Level.YELLOW, levelOf(Metric.PRECIPITATION, 30.0))
        assertEquals(Level.RED, levelOf(Metric.PRECIPITATION, 60.0))
        assertEquals(Level.YELLOW, levelOf(Metric.KP, 5.0))
        assertEquals(Level.RED, levelOf(Metric.KP, 7.0))
    }

    @Test
    fun `visibility gets worse as it drops`() {
        assertEquals(Level.GREEN, levelOf(Metric.VISIBILITY, 3000.0))
        assertEquals(Level.YELLOW, levelOf(Metric.VISIBILITY, 2999.0))
        assertEquals(Level.YELLOW, levelOf(Metric.VISIBILITY, 1000.0))
        assertEquals(Level.RED, levelOf(Metric.VISIBILITY, 999.0))
    }

    @Test
    fun `calm clear weather is green without reasons`() {
        val verdict = verdict(testHour())
        assertEquals(Level.GREEN, verdict.level)
        assertTrue(verdict.reasons.isEmpty())
    }

    @Test
    fun `worst metric wins and is named as the reason`() {
        val verdict = verdict(testHour(gusts = 14.5, probability = 40.0))
        assertEquals(Level.RED, verdict.level)
        assertEquals(listOf(Metric.GUSTS), verdict.reasons.map { it.metric })
    }

    @Test
    fun `missing data is never green`() {
        assertEquals(Level.UNKNOWN, verdict(testHour(visibility = null)).level)
        assertEquals(Level.UNKNOWN, verdict(testHour(), kp = null).level)
        assertEquals(Level.UNKNOWN, verdict(testHour(), height = 500.0).level)
    }

    @Test
    fun `missing data does not hide a known danger`() {
        assertEquals(Level.RED, verdict(testHour(visibility = null, probability = 90.0)).level)
        assertEquals(Level.YELLOW, verdict(testHour(visibility = null, probability = 40.0)).level)
    }

    @Test
    fun `disabled limit is ignored but disabling everything is not green`() {
        val withoutKp = limits + (Metric.KP to limits.getValue(Metric.KP).copy(enabled = false))
        assertEquals(Level.GREEN, assess(testHour(), null, 10.0, withoutKp).verdict.level)
        val nothing = limits.mapValues { it.value.copy(enabled = false) }
        assertEquals(Level.UNKNOWN, assess(testHour(), 2.0, 10.0, nothing).verdict.level)
    }

    @Test
    fun `verdict uses wind at the flight height`() {
        val hour = testHour(wind = listOf(WindLevel(10.0, 4.0, 0.0), WindLevel(120.0, 12.5, 0.0)))
        assertEquals(Level.GREEN, verdict(hour, height = 10.0).level)
        assertEquals(Level.RED, verdict(hour, height = 120.0).level)
    }

    private fun assessed(vararg hours: HourForecast) =
        assessAll(Forecast(ZoneOffset.UTC, hours.toList(), emptyList()), KpForecast(mapOf(noon to 2.0)), 10.0, limits)

    @Test
    fun `current verdict takes the worse of the two hours around now`() {
        val hours = assessed(
            testHour(noon, probability = 40.0),
            testHour(noon + Duration.ofHours(1), gusts = 15.0, probability = 10.0),
        )
        val verdict = currentVerdict(hours, noon + Duration.ofMinutes(40))!!
        assertEquals(Level.RED, verdict.level)
        assertEquals(40.0, verdict.checks.first { it.metric == Metric.PRECIPITATION }.value)
        assertEquals(15.0, verdict.checks.first { it.metric == Metric.GUSTS }.value)
    }

    @Test
    fun `current verdict works in zones offset by half an hour`() {
        val start = noon + Duration.ofMinutes(30)
        val hours = assessed(testHour(start), testHour(start + Duration.ofHours(1)))
        assertEquals(Level.GREEN, currentVerdict(hours, noon + Duration.ofMinutes(45))!!.level)
    }

    @Test
    fun `no current verdict outside the forecast`() {
        val hours = assessed(testHour(noon), testHour(noon + Duration.ofHours(1)))
        assertNull(currentVerdict(hours, noon - Duration.ofMinutes(1)))
        assertNull(currentVerdict(hours, noon + Duration.ofHours(2)))
        assertNull(currentVerdict(emptyList(), noon))
    }

    @Test
    fun `icing needs both cold and moisture`() {
        assertEquals(Icing.NONE, icing(testHour(temperature = 0.0, dewPoint = -8.0)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 0.0, dewPoint = -8.0, precipitation = 0.1)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 0.0, dewPoint = -8.0, visibility = 500.0)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 0.0, dewPoint = -0.5)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 0.0, dewPoint = -8.0, lowCloud = 80.0)))
        assertEquals(Icing.NONE, icing(testHour(temperature = 2.1, dewPoint = 2.0, precipitation = 1.0)))
        assertEquals(Icing.NONE, icing(testHour(temperature = -10.1, dewPoint = -10.1)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 2.0, dewPoint = 2.0)))
        assertEquals(Icing.RISK, icing(testHour(temperature = -10.0, dewPoint = -10.0)))
    }

    @Test
    fun `icing is unknown when an input is missing`() {
        assertEquals(Icing.UNKNOWN, icing(testHour(temperature = null)))
        assertEquals(Icing.UNKNOWN, icing(testHour(temperature = 0.0, dewPoint = -8.0, visibility = null)))
        assertEquals(Icing.RISK, icing(testHour(temperature = 0.0, dewPoint = null, precipitation = 1.0)))
    }
}
