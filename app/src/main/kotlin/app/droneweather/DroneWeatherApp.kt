package app.droneweather

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.work.Configuration
import app.droneweather.data.AppDatabase
import app.droneweather.data.GazetteerSource
import app.droneweather.data.ForecastRepository
import app.droneweather.data.PlaceRepository
import app.droneweather.data.ProfileRepository
import app.droneweather.data.SettingsRepository
import app.droneweather.data.createHttpClient
import app.droneweather.location.GnssSource
import app.droneweather.work.RefreshScheduler
import io.ktor.client.engine.okhttp.OkHttp
import java.time.Clock
import kotlinx.coroutines.Dispatchers

class DroneWeatherApp : Application(), Configuration.Provider {
    val container by lazy { AppContainer(this) }

    // WorkManager запускається лише тоді, коли потрібне фонове оновлення.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()
}

class AppContainer(context: Context) {
    val clock: Clock = Clock.systemUTC()
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "app.db").build()

    val forecasts = ForecastRepository(
        createHttpClient(OkHttp.create()),
        database.cacheDao(),
        clock,
        Dispatchers.IO,
    )
    val places = PlaceRepository(database.placeDao(), forecasts)
    val profiles = ProfileRepository(database.profileDao(), context.getString(R.string.default_profile_name))
    val settings = SettingsRepository(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("settings") },
        ),
    )
    val gazetteer = GazetteerSource(context.assets, Dispatchers.IO)
    val gnss = GnssSource(context)
    val refreshScheduler = RefreshScheduler(context)
}
