package com.example.aforocam.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.aforocam.ui.screens.LoginScreen
import com.example.aforocam.ui.screens.MainContainerScreen
import com.example.aforocam.viewmodel.AforoViewModel
import com.example.aforocam.viewmodel.AuthViewModel

@Composable
fun AppNavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel,
    aforoViewModel: AforoViewModel,
    startDestination: String
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Screen.MainContainer.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.MainContainer.route) {
            MainContainerScreen(
                authViewModel = authViewModel,
                aforoViewModel = aforoViewModel,
                onLogout = {
                    aforoViewModel.stopListening()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.MainContainer.route) { inclusive = true }
                    }
                }
            )
        }
    }
}
