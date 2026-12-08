package com.example.aforocam.data.network

import android.util.Log
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface SocketEvent {
    data class Connected(val url: String) : SocketEvent
    data class AforoUpdate(val count: Int) : SocketEvent
    data class Disconnected(val reason: String) : SocketEvent
    data class Error(val throwable: Throwable) : SocketEvent
}

class AforoWebSocketManager {

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null

    // Identifica la conexión vigente: los eventos de sockets ya reemplazados se ignoran
    @Volatile
    private var conexionActual = 0

    private val _events = MutableSharedFlow<SocketEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<SocketEvent> = _events.asSharedFlow()

    fun connect(serverAddress: String) {
        disconnect()
        val conexion = conexionActual

        var cleanHost = serverAddress.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("ws://")
            .removePrefix("wss://")
            .trimEnd('/')

        if (cleanHost.contains("/")) {
            cleanHost = cleanHost.substringBefore("/")
        }

        val wsUrl = "ws://$cleanHost/ws/aforo"
        Log.d("AforoWebSocket", "Conectando a: $wsUrl")

        val request = try {
            Request.Builder()
                .url(wsUrl)
                .build()
        } catch (e: IllegalArgumentException) {
            _events.tryEmit(SocketEvent.Error(e))
            return
        }

        fun emitir(event: SocketEvent) {
            if (conexion == conexionActual) _events.tryEmit(event)
        }

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("AforoWebSocket", "Conexión establecida con éxito")
                emitir(SocketEvent.Connected(wsUrl))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val count = if (text.trim().startsWith("{")) {
                        val json = JSONObject(text)
                        json.optInt("conteo", json.optInt("count", 0))
                    } else {
                        text.trim().toIntOrNull() ?: 0
                    }
                    emitir(SocketEvent.AforoUpdate(count))
                } catch (e: Exception) {
                    Log.e("AforoWebSocket", "Error parseando payload: $text", e)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                emitir(SocketEvent.Disconnected("Cerrando: $reason ($code)"))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                emitir(SocketEvent.Disconnected("Cerrado: $reason ($code)"))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("AforoWebSocket", "Fallo en WebSocket: ${t.message}")
                emitir(SocketEvent.Error(t))
            }
        })
    }

    fun disconnect() {
        conexionActual++
        try {
            webSocket?.close(1000, "Cierre voluntario")
        } catch (_: Exception) {}
        webSocket = null
    }
}
