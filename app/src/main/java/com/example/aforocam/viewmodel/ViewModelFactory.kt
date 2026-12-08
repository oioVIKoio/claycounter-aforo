package com.example.aforocam.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.aforocam.data.SessionManager

class ViewModelFactory(
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> {
                AuthViewModel(sessionManager) as T
            }
            modelClass.isAssignableFrom(AforoViewModel::class.java) -> {
                AforoViewModel(sessionManager) as T
            }
            else -> throw IllegalArgumentException("ViewModel Desconocido: ${modelClass.name}")
        }
    }
}
