package app.droneweather.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PlaceFinderTest {
    private val finder = PlaceFinder(
        Gazetteer.parse(sequenceOf("Львів\tЛьвівська обл.\t49.83826\t24.02324\t", "Львівське\tХерсонська обл.\t46.8\t33.5\t")),
    )

    @Test
    fun `finds a town and rounds its location`() {
        val found = assertIs<PlaceSearch.Found>(finder.search("Львів")).candidates
        assertEquals(PlaceCandidate("Львів", "Львівська обл.", CoarseLocation.of(49.8, 24.0)!!), found.first())
        assertEquals(2, found.size)
    }

    @Test
    fun `MGRS becomes a place named after the nearest town`() {
        val found = assertIs<PlaceSearch.Found>(finder.search("35U KR 86436 25040")).candidates.single()
        assertEquals(PlaceCandidate("Львів, околиці", "35U KR 8 2", CoarseLocation.of(49.8, 24.0)!!), found)
    }

    @Test
    fun `MGRS far from any town is named by its square`() {
        assertEquals("56H LH 3 5", assertIs<PlaceSearch.Found>(finder.search("56HLH3551")).candidates.single().name)
    }

    @Test
    fun `explains why nothing is shown`() {
        assertEquals(PlaceSearch.Empty, finder.search("  "))
        assertEquals(PlaceSearch.NotFound, finder.search("Атлантида"))
        assertEquals(PlaceSearch.InvalidMgrs, finder.search("35U KR 864"))
        assertEquals(PlaceSearch.InvalidMgrs, finder.search("49.8, 24.0"))
    }
}
