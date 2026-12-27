package app.droneweather

import app.droneweather.core.CoarseLocation
import app.droneweather.core.Gazetteer
import app.droneweather.core.GeoPoint
import app.droneweather.core.PlaceFinder
import app.droneweather.core.PlaceSearch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SettlementsAssetTest {
    private val lines = File("src/main/assets/settlements-ua.tsv").readLines().filterNot { it.startsWith("#") }
    private val finder = PlaceFinder(Gazetteer.parse(lines.asSequence()))

    private fun first(query: String) = assertIs<PlaceSearch.Found>(finder.search(query), query).candidates.first()

    @Test
    fun `every row is a Ukrainian name inside Ukraine`() {
        assertTrue(lines.size > 25_000, "${lines.size}")
        val bad = lines.filter { line ->
            val f = line.split('\t')
            f.size != 5 || f[1].isEmpty() || Regex("[A-Za-zыэъё]", RegexOption.IGNORE_CASE).containsMatchIn(f[0]) ||
                f[2].toDouble() !in 44.2..52.5 || f[3].toDouble() !in 22.0..40.4
        }
        assertEquals(emptyList(), bad.take(5))
    }

    @Test
    fun `towns are found by current, old and Latin names`() {
        assertEquals("Львів", first("львів").name)
        assertEquals("Бахмут", first("Артемівськ").name)
        assertEquals("Дніпро", first("Дніпропетровськ").name)
        assertEquals("Самар", first("новомосковськ").name)
        assertEquals("Харків", first("Kharkiv").name)
        assertEquals("Івано-Франківськ", first("івано франк").name)
        assertEquals(CoarseLocation.of(49.1, 25.4), first("бучач").location)
    }

    @Test
    fun `GPS point is named after the nearest settlement`() {
        assertTrue(finder.around(GeoPoint(49.84, 24.03))!!.name.contains("околиці"))
    }
}
