package com.example.aforocam.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aforocam.data.SessionManager
import com.example.aforocam.data.network.AforoWebSocketManager
import com.example.aforocam.data.network.SocketEvent
import com.example.aforocam.model.AforoState
import com.example.aforocam.model.SENSORES_BASE
import com.example.aforocam.model.Sensor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AforoViewModel(
    private val sessionManager: SessionManager,
    private val socketManager: AforoWebSocketManager = AforoWebSocketManager()
) : ViewModel() {

    private companion object {
        const val ESPERA_RECONEXION_MS = 3000L
    }

    private val _aforoState = MutableStateFlow(AforoState())
    val aforoState: StateFlow<AforoState> = _aforoState.asStateFlow()

    val serverIp: StateFlow<String> = sessionManager.serverIpFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionManager.DEFAULT_SERVER_IP)

    val sensores: StateFlow<List<Sensor>> = combine(
        _aforoState,
        sessionManager.limitesFlow
    ) { aforo, limites ->
        SENSORES_BASE.map { base ->
            val limite = limites[base.id] ?: base.limite
            base.copy(limite = limite, conteo = aforo.conteo, conectado = aforo.isConnected)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SENSORES_BASE)

    private var listenJob: Job? = null
    private var retryJob: Job? = null

    init {
        observeSocketEvents()
    }

    fun startListening() {
        if (listenJob?.isActive == true) return
        listenJob = viewModelScope.launch {
            sessionManager.serverIpFlow.distinctUntilChanged().collect { ip ->
                if (ip.isNotBlank()) {
                    socketManager.connect(ip)
                }
            }
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        retryJob?.cancel()
        socketManager.disconnect()
        _aforoState.value = _aforoState.value.copy(isConnected = false, errorMessage = null)
    }

    fun retryConnection() {
        val ip = serverIp.value
        if (ip.isNotBlank()) {
            _aforoState.value = _aforoState.value.copy(errorMessage = null)
            socketManager.connect(ip)
        }
    }

    fun actualizarLimite(sensorId: String, limite: Int) {
        viewModelScope.launch {
            sessionManager.saveLimite(sensorId, limite)
        }
    }

    private fun programarReconexion() {
        if (listenJob?.isActive != true) return
        retryJob?.cancel()
        retryJob = viewModelScope.launch {
            delay(ESPERA_RECONEXION_MS)
            socketManager.connect(sessionManager.serverIpFlow.first())
        }
    }

    private fun observeSocketEvents() {
        viewModelScope.launch {
            socketManager.events.collect { event ->
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                when (event) {
                    is SocketEvent.Connected -> {
                        _aforoState.value = _aforoState.value.copy(
                            isConnected = true,
                            errorMessage = null,
                            lastUpdate = time
                        )
                    }
                    is SocketEvent.AforoUpdate -> {
                        _aforoState.value = _aforoState.value.copy(
                            conteo = event.count,
                            isConnected = true,
                            errorMessage = null,
                            lastUpdate = time
                        )
                    }
                    is SocketEvent.Disconnected -> {
                        _aforoState.value = _aforoState.value.copy(
                            isConnected = false,
                            lastUpdate = time
                        )
                        programarReconexion()
                    }
                    is SocketEvent.Error -> {
                        _aforoState.value = _aforoState.value.copy(
                            isConnected = false,
                            errorMessage = "Error de conexión: ${event.throwable.localizedMessage ?: "Servidor inaccesible"}",
                            lastUpdate = time
                        )
                        programarReconexion()
                    }
                }
            }
        }
    }

    fun getStreamUrl(): String {
        var cleanHost = serverIp.value.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("ws://")
            .removePrefix("wss://")
            .trimEnd('/')

        if (cleanHost.contains("/")) {
            cleanHost = cleanHost.substringBefore("/")
        }

        // Si el usuario ingresó directamente la IP de la ESP32 (puerto 81)
        return if (cleanHost.contains(":81")) {
            "http://$cleanHost/stream"
        } else {
            "http://$cleanHost/video_stream"
        }
    }

    override fun onCleared() {
        super.onCleared()
        socketManager.disconnect()
    }
}
