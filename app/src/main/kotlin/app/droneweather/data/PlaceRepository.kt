package app.droneweather.data

import app.droneweather.core.CoarseLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Place(val id: Long, val name: String, val location: CoarseLocation)

class PlaceRepository(private val dao: PlaceDao, private val forecasts: ForecastRepository) {
    val all: Flow<List<Place>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            CoarseLocation.of(row.latitude, row.longitude)?.let { Place(row.id, row.name, it) }
        }
    }

    suspend fun add(name: String, location: CoarseLocation): Long =
        dao.put(PlaceEntity(0, name, location.latitude, location.longitude))

    suspend fun delete(place: Place) {
        dao.delete(place.id)
        if (all.first().none { it.location == place.location }) forecasts.forget(place.location)
    }
}
