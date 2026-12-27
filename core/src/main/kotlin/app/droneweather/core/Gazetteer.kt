package app.droneweather.core

import kotlin.math.cos
import kotlin.math.hypot

data class Settlement(val name: String, val region: String, val point: GeoPoint)

/** Населені пункти для пошуку без інтернету, від більших до менших. */
class Gazetteer private constructor(private val entries: List<Entry>) {
    private class Entry(val settlement: Settlement, val keys: List<String>)

    fun search(query: String, limit: Int = 30): List<Settlement> {
        val key = normalize(query)
        if (key.isEmpty()) return emptyList()
        val ranked = Array(4) { mutableListOf<Settlement>() }
        for (entry in entries) {
            val rank = entry.keys.minOf { rank(it, key) }
            if (rank < ranked.size) ranked[rank] += entry.settlement
        }
        return ranked.asSequence().flatten().take(limit).toList()
    }

    /** Найближчий населений пункт не далі за [maxKm]. */
    fun nearest(point: GeoPoint, maxKm: Double = 15.0): Settlement? {
        val kmPerDegree = 111.2
        val longitudeScale = cos(Math.toRadians(point.latitude))
        fun distance(other: GeoPoint) = kmPerDegree * hypot(
            other.latitude - point.latitude,
            (other.longitude - point.longitude) * longitudeScale,
        )
        return entries.minByOrNull { distance(it.settlement.point) }
            ?.settlement?.takeIf { distance(it.point) <= maxKm }
    }

    companion object {
        /**
         * Рядок: назва, область і район, широта, довгота, інші назви через «|»; розділювач — табуляція.
         * Рядки з «#» пропускаються.
         */
        fun parse(lines: Sequence<String>): Gazetteer = Gazetteer(
            lines.filterNot { it.isEmpty() || it.startsWith("#") }.map { line ->
                val fields = line.split('\t')
                val point = GeoPoint(fields[2].toDouble(), fields[3].toDouble())
                val names = listOf(fields[0]) + fields[4].split('|').filter { it.isNotEmpty() }
                Entry(Settlement(fields[0], fields[1], point), names.map(::normalize).distinct())
            }.toList(),
        )

        /** 0 — точний збіг, 1 — початок назви, 2 — початок слова в назві, 3 — будь-де, 4 — немає. */
        private fun rank(name: String, query: String): Int = when {
            name == query -> 0
            name.startsWith(query) -> 1
            " $query" in name -> 2
            query.length >= 3 && query in name -> 3
            else -> 4
        }

        internal fun normalize(text: String): String = buildString {
            for (char in text.trim().lowercase()) {
                when {
                    char in "'’ʼ`´′" -> Unit
                    char == '-' || char.isWhitespace() -> if (isNotEmpty() && last() != ' ') append(' ')
                    else -> append(char)
                }
            }
        }
    }
}
