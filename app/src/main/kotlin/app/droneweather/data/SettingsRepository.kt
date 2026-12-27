package app.droneweather.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class Settings(
    val placeId: Long?,
    val profileId: Long?,
    val altitudeM: Int,
    val wifiRefresh: Boolean,
)

class SettingsRepository(private val store: DataStore<Preferences>) {
    val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map {
            Settings(
                placeId = it[PLACE],
                profileId = it[PROFILE],
                altitudeM = it[ALTITUDE] ?: DEFAULT_ALTITUDE_M,
                wifiRefresh = it[WIFI] ?: false,
            )
        }

    suspend fun selectPlace(id: Long) = set(PLACE, id)
    suspend fun selectProfile(id: Long) = set(PROFILE, id)
    suspend fun setAltitude(metres: Int) = set(ALTITUDE, metres)
    suspend fun setWifiRefresh(enabled: Boolean) = set(WIFI, enabled)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    private companion object {
        const val DEFAULT_ALTITUDE_M = 100
        val PLACE = longPreferencesKey("place_id")
        val PROFILE = longPreferencesKey("profile_id")
        val ALTITUDE = intPreferencesKey("altitude_m")
        val WIFI = booleanPreferencesKey("wifi_refresh")
    }
}
