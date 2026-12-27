package app.droneweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.droneweather.ui.AppRoot
import app.droneweather.ui.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as DroneWeatherApp).container
        setContent {
            AppTheme { AppRoot(container) }
        }
    }
}
