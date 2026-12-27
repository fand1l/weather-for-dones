package app.droneweather.core

import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

/** Точне місце. Живе лише в пам'яті, доки шукаємо найближчий населений пункт. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/** MGRS на еліпсоїді WGS84 між 80° пд. ш. і 84° пн. ш. */
object Mgrs {
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWX"
    private const val COLUMNS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val ROWS = "ABCDEFGHJKLMNPQRSTUV"
    private const val SQUARE = 100_000.0
    private const val ROW_CYCLE = 2_000_000.0

    /** Однакові на вигляд літери з української розкладки. */
    private val lookalikes = "АВСЕНКМРТХ".zip("ABCEHKMPTX").toMap()
    private val pattern = Regex("""(\d{1,2})([A-Z])([A-Z])([A-Z])(\d{2,10})""")

    /** Центр квадрата або null, якщо це не MGRS чи квадрат більший за 10 км. */
    fun parse(text: String): GeoPoint? {
        val compact = text.uppercase().filterNot { it.isWhitespace() || it == '-' }
            .map { lookalikes[it] ?: it }.joinToString("")
        val (zoneText, bandText, columnText, rowText, digits) =
            pattern.matchEntire(compact)?.destructured ?: return null
        val zone = zoneText.toInt()
        val band = BANDS.indexOf(bandText)
        val column = COLUMNS.indexOf(columnText) - (zone - 1) % 3 * 8
        val row = ROWS.indexOf(rowText)
        if (zone !in 1..60 || band < 0 || column !in 0..7 || row < 0 || digits.length % 2 != 0) return null

        val half = digits.length / 2
        val size = SQUARE / Math.pow(10.0, half.toDouble())
        val easting = (column + 1) * SQUARE + digits.take(half).toInt() * size + size / 2
        val northingInCycle =
            (row - rowOffset(zone)).mod(ROWS.length) * SQUARE + digits.drop(half).toInt() * size + size / 2

        // Літери рядів повторюються кожні 2000 км; потрібний цикл визначає літера широтного поясу.
        val bandSouth = band * 8 - 80.0
        val bandNorth = if (band == BANDS.lastIndex) 84.0 else bandSouth + 8
        val south = bandSouth < 0
        return generateSequence(northingInCycle) { it + ROW_CYCLE }.take(5)
            .map { toGeo(zone, easting, if (south) it - 10_000_000 else it) }
            // Квадрат на межі поясу чи зони може трохи виходити за неї.
            .firstOrNull {
                it.latitude in bandSouth - 1..bandNorth + 1 &&
                    it.longitude in zone * 6 - 190.0..zone * 6 - 176.0
            }
    }

    /** Квадрат 10 × 10 км, наприклад «35U LR 1 6». Точнішого запису для показу не робимо. */
    fun square10km(point: GeoPoint): String? {
        val (latitude, longitude) = point
        if (latitude !in -80.0..84.0 || longitude !in -180.0..180.0) return null
        val zone = zoneOf(latitude, longitude)
        val band = BANDS[((latitude + 80) / 8).toInt().coerceAtMost(BANDS.lastIndex)]
        val (easting, signedNorthing) = toUtm(zone, point)
        val northing = if (signedNorthing < 0) signedNorthing + 10_000_000 else signedNorthing
        val column = COLUMNS[(zone - 1) % 3 * 8 + (easting / SQUARE).toInt() - 1]
        val row = ROWS[((northing / SQUARE).toInt() + rowOffset(zone)) % ROWS.length]
        fun digit(value: Double) = floor(value.mod(SQUARE) / 10_000).toInt()
        return "$zone$band $column$row ${digit(easting)} ${digit(northing)}"
    }

    private fun rowOffset(zone: Int) = if (zone % 2 == 0) 5 else 0

    private fun zoneOf(latitude: Double, longitude: Double): Int {
        val regular = (floor((longitude + 180) / 6).toInt() + 1).coerceAtMost(60)
        return when {
            // Південно-західна Норвегія та Шпіцберген мають нестандартні межі зон.
            latitude in 56.0..<64.0 && longitude in 3.0..<12.0 -> 32
            latitude >= 72 && longitude in 0.0..<42.0 -> when {
                longitude < 9 -> 31
                longitude < 21 -> 33
                longitude < 33 -> 35
                else -> 37
            }
            else -> regular
        }
    }

    // Поперечна проєкція Меркатора, ряди Крюгера за третьою сплюснутістю n (похибка менша за міліметр).
    private const val A = 6_378_137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private const val FALSE_EASTING = 500_000.0
    private const val N = F / (2 - F)
    private const val RADIUS = K0 * A / (1 + N) * (1 + N * N / 4 + N * N * N * N / 64)
    private val eccentricity = sqrt(F * (2 - F))
    private val alpha = doubleArrayOf(
        N / 2 - 2 * N * N / 3 + 5 * N * N * N / 16,
        13 * N * N / 48 - 3 * N * N * N / 5,
        61 * N * N * N / 240,
    )
    private val beta = doubleArrayOf(
        N / 2 - 2 * N * N / 3 + 37 * N * N * N / 96,
        N * N / 48 + N * N * N / 15,
        17 * N * N * N / 480,
    )

    private fun centralMeridian(zone: Int) = zone * 6 - 183.0

    private fun conformalTan(tanLatitude: Double): Double {
        val sine = tanLatitude / hypot(1.0, tanLatitude)
        val sigma = sinh(eccentricity * atanh(eccentricity * sine))
        return tanLatitude * hypot(1.0, sigma) - sigma * hypot(1.0, tanLatitude)
    }

    private fun toUtm(zone: Int, point: GeoPoint): Pair<Double, Double> {
        val lambda = Math.toRadians(point.longitude - centralMeridian(zone))
        val t = conformalTan(tan(Math.toRadians(point.latitude)))
        val xi0 = atan2(t, cos(lambda))
        val eta0 = asinh(sin(lambda) / hypot(t, cos(lambda)))
        var xi = xi0
        var eta = eta0
        alpha.forEachIndexed { i, a ->
            val k = 2.0 * (i + 1)
            xi += a * sin(k * xi0) * cosh(k * eta0)
            eta += a * cos(k * xi0) * sinh(k * eta0)
        }
        return FALSE_EASTING + RADIUS * eta to RADIUS * xi
    }

    private fun toGeo(zone: Int, easting: Double, northing: Double): GeoPoint {
        val xi = northing / RADIUS
        val eta = (easting - FALSE_EASTING) / RADIUS
        var xi0 = xi
        var eta0 = eta
        beta.forEachIndexed { i, b ->
            val k = 2.0 * (i + 1)
            xi0 -= b * sin(k * xi) * cosh(k * eta)
            eta0 -= b * cos(k * xi) * sinh(k * eta)
        }
        val target = sin(xi0) / hypot(sinh(eta0), cos(xi0))
        // Обернена до conformalTan функція, метод Ньютона.
        var t = target
        repeat(5) {
            val error = conformalTan(t) - target
            val e2 = eccentricity * eccentricity
            val slope = hypot(1.0, conformalTan(t)) * hypot(1.0, t) * (1 - e2) / (1 + (1 - e2) * t * t)
            t -= error / slope
        }
        return GeoPoint(
            Math.toDegrees(atan(t)),
            centralMeridian(zone) + Math.toDegrees(atan2(sinh(eta0), cos(xi0))),
        )
    }
}
