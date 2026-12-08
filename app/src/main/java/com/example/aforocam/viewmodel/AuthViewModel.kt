package com.example.aforocam.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aforocam.data.SessionManager
import com.example.aforocam.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LoginUiState(
    val pin: String = "",
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
)

class AuthViewModel(private val sessionManager: SessionManager) : ViewModel() {

    companion object {
        const val LONGITUD_PIN = 4

        // PIN de acceso
        private const val PIN_ACCESO = "1234"
    }

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    val currentUser: StateFlow<User> = sessionManager.userFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), User())

    val currentServerIp: StateFlow<String> = sessionManager.serverIpFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionManager.DEFAULT_SERVER_IP)

    fun onDigito(digito: Int) {
        val state = _uiState.value
        if (state.pin.length >= LONGITUD_PIN) return

        val pin = state.pin + digito
        _uiState.value = state.copy(pin = pin, errorMessage = null)
        if (pin.length == LONGITUD_PIN) validarPin(pin)
    }

    fun onBorrar() {
        val state = _uiState.value
        _uiState.value = state.copy(pin = state.pin.dropLast(1), errorMessage = null)
    }

    private fun validarPin(pin: String) {
        if (pin != PIN_ACCESO) {
            _uiState.value = LoginUiState(errorMessage = "PIN incorrecto, inténtalo de nuevo")
            return
        }

        viewModelScope.launch {
            sessionManager.saveSession(
                User(
                    id = "USR-001",
                    name = "Operador",
                    email = "operador@control.com",
                    role = "Administrador de Aforo"
                )
            )
            _uiState.value = _uiState.value.copy(isSuccess = true)
        }
    }

    fun guardarServidor(ip: String) {
        viewModelScope.launch {
            sessionManager.saveServerIp(ip)
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            sessionManager.clearSession()
            _uiState.value = LoginUiState()
            onLoggedOut()
        }
    }
}
