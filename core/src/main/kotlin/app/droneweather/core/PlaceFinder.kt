package app.droneweather.core

/** Точка, яку можна зберегти: місце в ній уже округлене. */
data class PlaceCandidate(val name: String, val detail: String, val location: CoarseLocation)

sealed interface PlaceSearch {
    data object Empty : PlaceSearch
    data class Found(val candidates: List<PlaceCandidate>) : PlaceSearch
    data object NotFound : PlaceSearch
    data object InvalidMgrs : PlaceSearch
}

/** Одне поле для назви населеного пункту й MGRS. */
class PlaceFinder(private val gazetteer: Gazetteer) {
    fun search(query: String): PlaceSearch {
        val text = query.trim()
        if (text.isEmpty()) return PlaceSearch.Empty
        // Назви не починаються з цифри, а MGRS завжди починається з номера зони.
        if (text.first().isDigit()) {
            val candidate = Mgrs.parse(text)?.let(::around) ?: return PlaceSearch.InvalidMgrs
            return PlaceSearch.Found(listOf(candidate))
        }
        val candidates = gazetteer.search(text).mapNotNull { settlement ->
            CoarseLocation.of(settlement.point)?.let { PlaceCandidate(settlement.name, settlement.region, it) }
        }.distinct()
        return if (candidates.isEmpty()) PlaceSearch.NotFound else PlaceSearch.Found(candidates)
    }

    /** Точка за координатами: назва від найближчого населеного пункту, підпис — квадрат 10 × 10 км. */
    fun around(point: GeoPoint): PlaceCandidate? {
        val location = CoarseLocation.of(point) ?: return null
        val square = Mgrs.square10km(point) ?: location.toString()
        return PlaceCandidate(gazetteer.nearest(point)?.let { "${it.name}, околиці" } ?: square, square, location)
    }
}
