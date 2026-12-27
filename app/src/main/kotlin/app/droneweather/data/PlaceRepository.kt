package app.droneweather.data

import app.droneweather.core.CoarseLocation
import app.droneweather.core.GeoPoint
import app.droneweather.core.Mgrs
import app.droneweather.core.PlaceCandidate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Place(val id: Long, val name: String, val detail: String, val location: CoarseLocation)

class PlaceRepository(private val dao: PlaceDao, private val forecasts: ForecastRepository) {
    val all: Flow<List<Place>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            CoarseLocation.of(row.latitude, row.longitude)?.let { Place(row.id, row.name, row.detail.ifEmpty { squareOf(it) }, it) }
        }
    }

    suspend fun add(place: PlaceCandidate): Long =
        dao.put(PlaceEntity(0, place.name, place.location.latitude, place.location.longitude, place.detail))

    suspend fun rename(id: Long, name: String) = dao.rename(id, name)

    suspend fun delete(place: Place) {
        dao.delete(place.id)
        if (all.first().none { it.location == place.location }) forecasts.forget(place.location)
    }

    private fun squareOf(location: CoarseLocation): String =
        Mgrs.square10km(GeoPoint(location.latitude, location.longitude)) ?: location.toString()
}
