package app.droneweather.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoarseLocationTest {
    @Test
    fun `rounds to a tenth of a degree`() {
        val location = CoarseLocation.of(49.83968, 24.02972)!!
        assertEquals(49.8, location.latitude)
        assertEquals(24.0, location.longitude)
    }

    @Test
    fun `rejects impossible coordinates`() {
        assertNull(CoarseLocation.of(90.1, 0.0))
        assertNull(CoarseLocation.of(0.0, -180.1))
        assertNull(CoarseLocation.of(Double.NaN, 0.0))
    }

    @Test
    fun `request url carries only rounded coordinates`() {
        val url = OpenMeteo.url(CoarseLocation.of(-0.04, 24.06972)!!)
        assertTrue("latitude=0.0&longitude=24.1&" in url, url)
        assertFalse("24.06" in url)
    }
}
