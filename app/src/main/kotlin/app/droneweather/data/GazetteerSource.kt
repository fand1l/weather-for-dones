package app.droneweather.data

import android.content.res.AssetManager
import app.droneweather.core.Gazetteer
import app.droneweather.core.PlaceFinder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Читає вбудований список населених пунктів один раз, коли вперше знадобився пошук. */
class GazetteerSource(private val assets: AssetManager, private val dispatcher: CoroutineDispatcher) {
    private val mutex = Mutex()
    private var finder: PlaceFinder? = null

    suspend fun finder(): PlaceFinder = mutex.withLock {
        finder ?: withContext(dispatcher) {
            assets.open(FILE).bufferedReader().useLines { PlaceFinder(Gazetteer.parse(it)) }
        }.also { finder = it }
    }

    private companion object {
        const val FILE = "settlements-ua.tsv"
    }
}
