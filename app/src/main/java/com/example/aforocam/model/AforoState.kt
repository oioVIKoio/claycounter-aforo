package com.example.aforocam.model

data class AforoState(
    val conteo: Int = 0,
    val isConnected: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdate: String = "--:--:--"
)
