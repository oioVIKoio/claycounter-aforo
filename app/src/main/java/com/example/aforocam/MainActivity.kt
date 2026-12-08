package com.example.aforocam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.navigation.compose.rememberNavController
import com.example.aforocam.data.SessionManager
import com.example.aforocam.navigation.AppNavGraph
import com.example.aforocam.navigation.Screen
import com.example.aforocam.ui.theme.AforoCamTheme
import com.example.aforocam.viewmodel.AforoViewModel
import com.example.aforocam.viewmodel.AuthViewModel
import com.example.aforocam.viewmodel.ViewModelFactory

class MainActivity : ComponentActivity() {

    private lateinit var sessionManager: SessionManager

    private val authViewModel: AuthViewModel by viewModels {
        ViewModelFactory(sessionManager)
    }

    private val aforoViewModel: AforoViewModel by viewModels {
        ViewModelFactory(sessionManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(applicationContext)

        setContent {
            AforoCamTheme {
                val navController = rememberNavController()

                // El PIN se pide cada vez que se abre la app
                AppNavGraph(
                    navController = navController,
                    authViewModel = authViewModel,
                    aforoViewModel = aforoViewModel,
                    startDestination = Screen.Login.route
                )
            }
        }
    }
}
