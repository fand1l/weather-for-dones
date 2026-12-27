package app.droneweather.work

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.droneweather.DroneWeatherApp
import app.droneweather.data.DataError
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as DroneWeatherApp).container
        val settings = container.settings.settings.first()
        if (!settings.wifiRefresh) return Result.success()
        val places = container.places.all.first()
        val place = places.find { it.id == settings.placeId } ?: places.firstOrNull() ?: return Result.success()
        val result = container.forecasts.refresh(place.location)
        return if (result.weather == DataError.Network && runAttemptCount < 3) Result.retry() else Result.success()
    }
}

class RefreshScheduler(private val context: Context) {
    fun setEnabled(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(NAME)
            return
        }
        val wifi = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            // Інакше з увімкненим VPN оновлення ніколи б не запускалося.
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(3, TimeUnit.HOURS)
            // UNMETERED діє лише на Android 8, де WorkManager не приймає NetworkRequest.
            .setConstraints(Constraints.Builder().setRequiredNetworkRequest(wifi, NetworkType.UNMETERED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private companion object {
        const val NAME = "wifi-refresh"
    }
}
