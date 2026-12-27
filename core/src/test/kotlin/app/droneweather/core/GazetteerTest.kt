package app.droneweather.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GazetteerTest {
    private val gazetteer = Gazetteer.parse(
        """
        # коментар
        Львів	Львівська обл.	49.838	24.023	Lviv|Львов
        Бахмут	Донецька обл.	48.594	37.999	Артемівськ|Bakhmut
        Кам'янець-Подільський	Хмельницька обл.	48.681	26.580
        Новий Розділ	Львівська обл.	49.470	24.130
        Львівське	Херсонська обл.	46.800	33.500
        Розділ	Львівська обл.	49.460	24.060
        """.trimIndent().lineSequence().map { if (it.count { c -> c == '\t' } == 3) "$it\t" else it },
    )

    private fun names(query: String) = gazetteer.search(query).map { it.name }

    @Test
    fun `exact match comes before longer names`() {
        assertEquals(listOf("Львів", "Львівське"), names("львів"))
        assertEquals(listOf("Розділ", "Новий Розділ"), names("Розділ"))
    }

    @Test
    fun `old and Latin names lead to the current one`() {
        assertEquals(listOf("Бахмут"), names("Артемівськ"))
        assertEquals("Львів", names("lviv").first())
    }

    @Test
    fun `apostrophes, hyphens and spaces do not matter`() {
        listOf("кам’янець подільський", "Камянець-Под", "кам'янець  п", "подільський").forEach {
            assertEquals(listOf("Кам'янець-Подільський"), names(it), it)
        }
    }

    @Test
    fun `blank and unknown queries find nothing`() {
        assertTrue(names("  ").isEmpty())
        assertTrue(names("'").isEmpty())
        assertTrue(names("Атлантида").isEmpty())
    }

    @Test
    fun `nearest settlement is limited by distance`() {
        assertEquals("Львів", gazetteer.nearest(GeoPoint(49.85, 24.05))?.name)
        assertNull(gazetteer.nearest(GeoPoint(47.0, 30.0)))
    }
}
