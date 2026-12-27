package app.droneweather.core

import kotlin.math.roundToLong

/**
 * Координати, вже округлені до 0,1°. Точніші сюди не потрапляють, а мережевий код приймає лише
 * цей тип, тому точне місце не може випадково піти на сервер.
 */
class CoarseLocation private constructor(private val latTenths: Int, private val lonTenths: Int) {
    val latitude: Double get() = latTenths / 10.0
    val longitude: Double get() = lonTenths / 10.0

    override fun equals(other: Any?) =
        other is CoarseLocation && other.latTenths == latTenths && other.lonTenths == lonTenths

    override fun hashCode() = 31 * latTenths + lonTenths
    override fun toString() = "$latitude, $longitude"

    companion object {
        fun of(point: GeoPoint): CoarseLocation? = of(point.latitude, point.longitude)

        fun of(latitude: Double, longitude: Double): CoarseLocation? {
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
            return CoarseLocation(
                (latitude * 10).roundToLong().toInt(),
                (longitude * 10).roundToLong().toInt(),
            )
        }
    }
}
