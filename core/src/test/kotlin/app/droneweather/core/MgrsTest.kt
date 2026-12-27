package app.droneweather.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MgrsTest {
    private data class Sample(val point: GeoPoint, val metre: String, val tenKm: String)

    /** Еталон пораховано незалежною бібліотекою GeoTrans (пакет Python `mgrs`). */
    private val samples = javaClass.getResource("/mgrs-samples.tsv")!!.readText().trim().lines().map {
        val (latitude, longitude, metre, tenKm) = it.split('\t')
        Sample(GeoPoint(latitude.toDouble(), longitude.toDouble()), metre, tenKm)
    }

    @Test
    fun `parses squares to within a metre of the reference`() {
        assertTrue(samples.size > 300)
        samples.forEach { (point, metre) ->
            val parsed = assertNotNull(Mgrs.parse(metre), metre)
            val northM = abs(parsed.latitude - point.latitude) * 111_700
            val eastM = abs(parsed.longitude - point.longitude) * 111_700 * cos(Math.toRadians(point.latitude))
            assertTrue(northM < 1.5 && eastM < 1.5, "$metre: $northM, $eastM")
        }
    }

    @Test
    fun `formats the same 10 km square as the reference`() {
        samples.forEach { (point, _, tenKm) ->
            assertEquals(tenKm.trimStart('0'), Mgrs.square10km(point)?.replace(" ", ""), "$point")
        }
    }

    @Test
    fun `accepts spaces, lower case and lookalike Cyrillic letters`() {
        val expected = Mgrs.parse("36TWQ8695878220")
        assertNotNull(expected)
        assertEquals(expected, Mgrs.parse(" 36t wq 86958 78220 "))
        assertEquals(expected, Mgrs.parse("36Т WQ 86958 78220"))
    }

    @Test
    fun `shorter references point to the middle of the square`() {
        val point = assertNotNull(Mgrs.parse("35U KR 8 2"))
        assertEquals("35U KR 8 2", Mgrs.square10km(point))
        assertEquals("35U KR 8 2", Mgrs.square10km(assertNotNull(Mgrs.parse("35U KR 86 25"))))
    }

    @Test
    fun `rejects what is not a usable reference`() {
        listOf(
            "", "Львів", "35U", "35U KR", "35U KR 123", "35U KR 123456 123456", "61U KR 12 12", "0U KR 12 12",
            "35I KR 12 12", "35U IR 12 12", "35U KW 12 12", "36U KR 12 12", "49.8, 24.0",
        ).forEach { assertNull(Mgrs.parse(it), it) }
    }

    @Test
    fun `poles have no square`() {
        assertNull(Mgrs.square10km(GeoPoint(85.0, 0.0)))
        assertNull(Mgrs.square10km(GeoPoint(-81.0, 0.0)))
    }
}
