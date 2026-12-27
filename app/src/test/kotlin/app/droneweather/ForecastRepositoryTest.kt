package app.droneweather

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.droneweather.core.CoarseLocation
import app.droneweather.core.PlaceCandidate
import app.droneweather.data.DataError
import app.droneweather.data.ForecastRepository
import app.droneweather.data.PlaceRepository
import app.droneweather.data.createHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForecastRepositoryTest {
    private val database = testDatabase()
    private val clock = MutableClock()
    private val requests = mutableListOf<String>()
    private var weather: MockRequestHandleScope.() -> HttpResponseData = { respond(weatherJson()) }
    private var kp: MockRequestHandleScope.() -> HttpResponseData = { respond(KP_JSON) }
    private val engine = MockEngine { request ->
        synchronized(requests) { requests += request.url.toString() }
        if (request.url.host == "api.open-meteo.com") weather() else kp()
    }
    private val repository = ForecastRepository(createHttpClient(engine), database.cacheDao(), clock, Dispatchers.IO)
    private val lviv = CoarseLocation.of(49.83968, 24.02972)!!

    @AfterTest
    fun close() = database.close()

    @Test
    fun `refresh stores the forecast with its time`() = runBlocking<Unit> {
        assertNull(repository.forecast(lviv).first())
        val result = repository.refresh(lviv)
        assertNull(result.weather)
        assertNull(result.kp)
        val cached = assertNotNull(repository.forecast(lviv).first())
        assertEquals(NOW, cached.fetchedAt)
        assertEquals(48, cached.value.hours.size)
        assertEquals(2.67, repository.kp.first()!!.value.at(NOW))
    }

    @Test
    fun `exact coordinates never leave the phone`() = runBlocking<Unit> {
        repository.refresh(lviv)
        assertEquals(2, requests.size)
        assertTrue(requests.any { "latitude=49.8&longitude=24.0&" in it })
        assertTrue(requests.none { "49.83" in it || "24.02" in it })
    }

    @Test
    fun `failed refresh keeps the cache and its age`() = runBlocking<Unit> {
        repository.refresh(lviv)
        clock.time = NOW + Duration.ofHours(5)
        val failures = listOf<Pair<DataError, MockRequestHandleScope.() -> HttpResponseData>>(
            DataError.Network to { throw IOException("offline") },
            DataError.Server(429) to { respondError(HttpStatusCode.TooManyRequests) },
            DataError.Format to { respond("<html>captive portal</html>") },
        )
        failures.forEach { (error, handler) ->
            weather = handler
            kp = handler
            val result = repository.refresh(lviv)
            assertEquals(error, result.weather)
            assertEquals(error, result.kp)
            assertEquals(NOW, repository.forecast(lviv).first()!!.fetchedAt)
            assertEquals(NOW, repository.kp.first()!!.fetchedAt)
        }
    }

    @Test
    fun `Kp failure does not block the weather`() = runBlocking<Unit> {
        kp = { respondError(HttpStatusCode.InternalServerError) }
        val result = repository.refresh(lviv)
        assertNull(result.weather)
        assertEquals(DataError.Server(500), result.kp)
        assertNotNull(repository.forecast(lviv).first())
        assertNull(repository.kp.first())
    }

    @Test
    fun `deleting the last place at a location removes its forecast`() = runBlocking<Unit> {
        val places = PlaceRepository(database.placeDao(), repository)
        places.add(PlaceCandidate("А", "", lviv))
        places.add(PlaceCandidate("Б", "", lviv))
        repository.refresh(lviv)
        places.delete(places.all.first().first())
        assertNotNull(repository.forecast(lviv).first())
        places.delete(places.all.first().single())
        assertNull(repository.forecast(lviv).first())
    }

    @Test
    fun `times are instants, not local strings`() = runBlocking<Unit> {
        repository.refresh(lviv)
        val first = repository.forecast(lviv).first()!!.value.hours.first().time
        assertEquals(Instant.parse("2026-12-26T22:00:00Z"), first)
    }
}
