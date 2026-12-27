package app.droneweather.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.GnssStatusCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import app.droneweather.core.CoarseLocation
import app.droneweather.core.GnssSummary
import app.droneweather.core.Satellite
import app.droneweather.core.summarize
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

sealed interface GnssState {
    data object NoPermission : GnssState
    data object NoReceiver : GnssState
    data object Disabled : GnssState
    data object Searching : GnssState
    data class Active(val summary: GnssSummary) : GnssState
}

/**
 * Лише GPS_PROVIDER: мережевий провайдер визначає місце через сервери Google, а план вимагає,
 * щоб точні координати не залишали телефон.
 */
class GnssSource(private val context: Context) {
    private val manager = ContextCompat.getSystemService(context, LocationManager::class.java)
    private val executor = ContextCompat.getMainExecutor(context)

    fun hasPermission() = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun unavailableState(): GnssState? = when {
        manager == null || LocationManager.GPS_PROVIDER !in manager.allProviders -> GnssState.NoReceiver
        !hasPermission() -> GnssState.NoPermission
        !manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> GnssState.Disabled
        else -> null
    }

    @SuppressLint("MissingPermission") // перевірено в unavailableState()
    fun satellites(): Flow<GnssState> = callbackFlow {
        val unavailable = unavailableState()
        if (unavailable == GnssState.NoReceiver || unavailable == GnssState.NoPermission) {
            trySend(unavailable)
            awaitClose()
            return@callbackFlow
        }
        val manager = checkNotNull(manager)
        trySend(unavailable ?: GnssState.Searching)

        val status = object : GnssStatusCompat.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatusCompat) {
                val satellites = List(status.satelliteCount) { i ->
                    Satellite(
                        constellationName(status.getConstellationType(i)),
                        status.getCn0DbHz(i).toDouble(),
                        status.usedInFix(i),
                    )
                }
                trySend(GnssState.Active(summarize(satellites)))
            }
        }
        // Без активного запиту місця приймач спить і статус супутників не надходить.
        val listener = object : LocationListenerCompat {
            override fun onLocationChanged(location: android.location.Location) = Unit
            override fun onProviderEnabled(provider: String) {
                trySend(GnssState.Searching)
            }
            override fun onProviderDisabled(provider: String) {
                trySend(GnssState.Disabled)
            }
        }
        LocationManagerCompat.registerGnssStatusCallback(manager, executor, status)
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, listener, Looper.getMainLooper())
        awaitClose {
            manager.removeUpdates(listener)
            LocationManagerCompat.unregisterGnssStatusCallback(manager, status)
        }
    }

    /** Повертає вже округлене місце або null, якщо GPS недоступний чи не встиг. */
    @SuppressLint("MissingPermission") // перевірено в unavailableState()
    suspend fun currentLocation(): CoarseLocation? {
        if (unavailableState() != null) return null
        val manager = checkNotNull(manager)
        return withTimeoutOrNull(90.seconds) {
            callbackFlow {
                val listener = LocationListenerCompat { location ->
                    CoarseLocation.of(location.latitude, location.longitude)?.let { trySend(it) }
                }
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 1000, 0f, listener, Looper.getMainLooper(),
                )
                awaitClose { manager.removeUpdates(listener) }
            }.first()
        }
    }

    private fun constellationName(type: Int) = when (type) {
        GnssStatusCompat.CONSTELLATION_GPS -> "GPS"
        GnssStatusCompat.CONSTELLATION_GALILEO -> "Galileo"
        GnssStatusCompat.CONSTELLATION_GLONASS -> "GLONASS"
        GnssStatusCompat.CONSTELLATION_BEIDOU -> "BeiDou"
        GnssStatusCompat.CONSTELLATION_QZSS -> "QZSS"
        GnssStatusCompat.CONSTELLATION_SBAS -> "SBAS"
        GnssStatusCompat.CONSTELLATION_IRNSS -> "NavIC"
        else -> "?"
    }
}
