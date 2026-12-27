package app.droneweather.core

data class Satellite(val constellation: String, val signalDbHz: Double, val usedInFix: Boolean)

data class GnssSummary(
    val visible: Int,
    val usedInFix: Int,
    /** Середній рівень чотирьох найсильніших сигналів: саме стільки треба для визначення місця. */
    val signalDbHz: Double?,
    val byConstellation: List<Pair<String, Int>>,
)

fun summarize(satellites: List<Satellite>): GnssSummary {
    // Нульовий рівень означає, що супутник відомий з альманаху, але сигналу немає.
    val heard = satellites.filter { it.signalDbHz > 0 }
    val strongest = heard.map { it.signalDbHz }.sortedDescending().take(4)
    return GnssSummary(
        visible = heard.size,
        usedInFix = heard.count { it.usedInFix },
        signalDbHz = strongest.takeIf { it.isNotEmpty() }?.average(),
        byConstellation = heard.groupingBy { it.constellation }.eachCount().toList().sortedByDescending { it.second },
    )
}
