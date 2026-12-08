package com.example.aforocam.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String = "", val icon: ImageVector? = null) {
    data object Login : Screen("login")
    data object MainContainer : Screen("main_container")

    // Pestañas del Bottom Navigation
    data object Sensores : Screen("sensores", "Sensores", Icons.Default.Sensors)
    data object Profile : Screen("profile", "Mi Perfil", Icons.Default.AccountCircle)

    // Detalle de un sensor (cámara y contador)
    data object SensorDetalle : Screen("sensor/{sensorId}") {
        const val ARG_SENSOR_ID = "sensorId"
        fun createRoute(sensorId: String) = "sensor/$sensorId"
    }
}
