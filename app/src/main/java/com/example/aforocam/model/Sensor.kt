package com.example.aforocam.model

enum class EstadoAforo(val etiqueta: String) {
    NORMAL("Normal"),
    POR_LLENARSE("Por llenarse"),
    LLENO("Lleno"),
    SIN_SENAL("Sin señal")
}

data class Sensor(
    val id: String,
    val nombre: String,
    val zona: String,
    val descripcion: String,
    val limite: Int,
    val conteo: Int = 0,
    val conectado: Boolean = true
) {
    // Personas que entraron por encima del límite
    val excedente: Int get() = (conteo - limite).coerceAtLeast(0)

    val estado: EstadoAforo
        get() = when {
            !conectado -> EstadoAforo.SIN_SENAL
            conteo >= limite -> EstadoAforo.LLENO
            conteo >= limite * UMBRAL_POR_LLENARSE -> EstadoAforo.POR_LLENARSE
            else -> EstadoAforo.NORMAL
        }

    companion object {
        const val UMBRAL_POR_LLENARSE = 0.8
    }
}

// Sensores instalados: cada uno corresponde a una cámara
val SENSORES_BASE = listOf(
    Sensor(
        id = "A",
        nombre = "Sensor A",
        zona = "Zona Pabellón 1",
        descripcion = "Entrada principal, cámara ESP32-CAM",
        limite = 20,
        conectado = false
    )
)
