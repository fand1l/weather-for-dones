package app.droneweather.data

import app.droneweather.core.CoarseLocation
import app.droneweather.core.Forecast
import app.droneweather.core.KpForecast
import app.droneweather.core.Noaa
import app.droneweather.core.OpenMeteo
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import java.io.IOException
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class Cached<T>(val value: T, val fetchedAt: Instant)

data class RefreshResult(val weather: DataError?, val kp: DataError?)

fun createHttpClient(engine: HttpClientEngine) = HttpClient(engine) {
    expectSuccess = true
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 30_000
        socketTimeoutMillis = 30_000
    }
}

class ForecastRepository(
    private val client: HttpClient,
    private val cache: CacheDao,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    val kp: Flow<Cached<KpForecast>?> = observe(KP_KEY, Noaa::parseKp)

    fun forecast(location: CoarseLocation): Flow<Cached<Forecast>?> =
        observe(weatherKey(location), OpenMeteo::parse)

    suspend fun refresh(location: CoarseLocation): RefreshResult = coroutineScope {
        val weather = async { fetch(weatherKey(location), OpenMeteo.url(location)) { OpenMeteo.parse(it) } }
        val kp = async { fetch(KP_KEY, Noaa.KP_URL) { Noaa.parseKp(it) } }
        RefreshResult(weather.await(), kp.await())
    }

    suspend fun forget(location: CoarseLocation) = cache.delete(weatherKey(location))

    private suspend fun fetch(key: String, url: String, validate: (String) -> Unit): DataError? =
        withContext(dispatcher) {
            try {
                val body = client.get(url).bodyAsText()
                // Перевіряємо до запису, щоб зіпсована відповідь не затерла придатний кеш.
                validate(body)
                cache.put(CachedResponseEntity(key, body, clock.instant().epochSecond))
                null
            } catch (e: ResponseException) {
                DataError.Server(e.response.status.value)
            } catch (_: IOException) {
                DataError.Network
            } catch (_: IllegalArgumentException) {
                DataError.Format
            }
        }

    private fun <T : Any> observe(key: String, parse: (String) -> T): Flow<Cached<T>?> =
        cache.observe(key).distinctUntilChanged().map { entity ->
            entity?.let {
                try {
                    Cached(parse(it.body), Instant.ofEpochSecond(it.fetchedAtEpochSecond))
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }.flowOn(dispatcher)

    private companion object {
        const val KP_KEY = "kp"
        fun weatherKey(location: CoarseLocation) = "weather:${location.latitude},${location.longitude}"
    }
}
