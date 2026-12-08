package com.example.aforocam.ui.screens

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.aforocam.navigation.Screen
import com.example.aforocam.viewmodel.AforoViewModel
import com.example.aforocam.viewmodel.AuthViewModel

@Composable
fun MainContainerScreen(
    authViewModel: AuthViewModel,
    aforoViewModel: AforoViewModel,
    onLogout: () -> Unit
) {
    val bottomNavController = rememberNavController()
    val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomItems = listOf(
        Screen.Sensores,
        Screen.Profile
    )

    // El contador del Sensor A debe verse también en la lista, no solo en su detalle
    LaunchedEffect(Unit) {
        aforoViewModel.startListening()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                bottomItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route ||
                        (screen == Screen.Sensores && currentRoute == Screen.SensorDetalle.route)
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (currentRoute != screen.route) {
                                bottomNavController.navigate(screen.route) {
                                    popUpTo(bottomNavController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            screen.icon?.let { icon ->
                                Icon(imageVector = icon, contentDescription = screen.title)
                            }
                        },
                        label = { Text(screen.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = bottomNavController,
            startDestination = Screen.Sensores.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Sensores.route) {
                SensoresScreen(
                    viewModel = aforoViewModel,
                    onSensorClick = { sensorId ->
                        bottomNavController.navigate(Screen.SensorDetalle.createRoute(sensorId))
                    }
                )
            }
            composable(Screen.SensorDetalle.route) { backStackEntry ->
                SensorDetailScreen(
                    sensorId = backStackEntry.arguments?.getString(Screen.SensorDetalle.ARG_SENSOR_ID).orEmpty(),
                    viewModel = aforoViewModel,
                    onBack = { bottomNavController.popBackStack() }
                )
            }
            composable(Screen.Profile.route) {
                ProfileScreen(authViewModel = authViewModel, onLogout = onLogout)
            }
        }
    }
}
