package app.droneweather.data

import app.droneweather.core.DroneProfile
import app.droneweather.core.Limit
import app.droneweather.core.Metric
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class ProfileRepository(private val dao: ProfileDao, defaultName: String) {
    /** Існує лише в пам'яті, доки користувач не збереже зміни: id 0 тоді стане справжнім записом. */
    private val default = DroneProfile(0, defaultName, DroneProfile.DEFAULT_LIMITS)

    val all: Flow<List<DroneProfile>> = dao.observeAll().map { rows ->
        rows.map { row -> DroneProfile(row.id, row.name, decode(row.limitsJson)) }.ifEmpty { listOf(default) }
    }

    /** @return id збереженого профілю. */
    suspend fun save(profile: DroneProfile): Long {
        val inserted = dao.put(ProfileEntity(profile.id, profile.name, Json.encodeToString(profile.limits)))
        return if (profile.id == 0L) inserted else profile.id
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private fun decode(json: String): Map<Metric, Limit> =
        DroneProfile.DEFAULT_LIMITS + Json.decodeFromString<Map<Metric, Limit>>(json)
}
