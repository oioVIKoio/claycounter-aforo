package com.example.aforocam.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import com.example.aforocam.model.Sensor
import com.example.aforocam.ui.components.AppTopBar
import com.example.aforocam.ui.components.AvisoCard
import com.example.aforocam.ui.components.EstadoAforoChip
import com.example.aforocam.ui.components.TrianguloAlerta
import com.example.aforocam.ui.theme.Dimens
import com.example.aforocam.ui.theme.VideoEtiquetaTexto
import com.example.aforocam.ui.theme.VideoFondo
import com.example.aforocam.ui.theme.colores
import com.example.aforocam.viewmodel.AforoViewModel

private const val LIMITE_MAXIMO = 9999

@Composable
fun SensorDetailScreen(
    sensorId: String,
    viewModel: AforoViewModel,
    onBack: () -> Unit
) {
    val sensores by viewModel.sensores.collectAsState()
    val aforoState by viewModel.aforoState.collectAsState()
    val serverIp by viewModel.serverIp.collectAsState()
    val streamUrl = remember(serverIp) { viewModel.getStreamUrl() }
    val sensor = sensores.find { it.id == sensorId } ?: return

    var editandoLimite by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                titulo = sensor.nombre,
                subtitulo = sensor.zona,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.retryConnection() }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reconectar")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = Dimens.lg)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            Spacer(modifier = Modifier.height(Dimens.xs))

            VideoCard(streamUrl = streamUrl)

            if (sensor.excedente > 0) {
                AvisoCard(
                    mensaje = if (sensor.excedente == 1) {
                        "Límite superado: entró 1 persona más de lo permitido"
                    } else {
                        "Límite superado: hay ${sensor.excedente} personas más de lo permitido"
                    }
                )
            }

            ContadorCard(sensor = sensor, lastUpdate = aforoState.lastUpdate)

            LimiteCard(limite = sensor.limite, onCambiar = { editandoLimite = true })

            aforoState.errorMessage?.let { AvisoCard(mensaje = it) }

            Spacer(modifier = Modifier.height(Dimens.lg))
        }
    }

    if (editandoLimite) {
        LimiteDialog(
            limiteActual = sensor.limite,
            onGuardar = { nuevo ->
                viewModel.actualizarLimite(sensor.id, nuevo)
                editandoLimite = false
            },
            onCancelar = { editandoLimite = false }
        )
    }
}

@Composable
private fun VideoCard(streamUrl: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.xs)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VideoFondo),
            contentAlignment = Alignment.Center
        ) {
            MjpegStreamViewer(streamUrl = streamUrl)
        }
    }
}

@Composable
private fun ContadorCard(sensor: Sensor, lastUpdate: String) {
    val colores = sensor.estado.colores()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = colores.contenedor,
            contentColor = colores.contenido
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Group, contentDescription = null)
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text(
                    text = "Aforo actual",
                    style = MaterialTheme.typography.titleMedium
                )
                if (sensor.excedente > 0) {
                    Spacer(modifier = Modifier.width(Dimens.sm))
                    TrianguloAlerta(excedente = sensor.excedente)
                }
            }

            AnimatedContent(
                targetState = sensor.conteo,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "counterAnim"
            ) { targetCount ->
                Text(
                    text = "$targetCount",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(
                text = "de ${sensor.limite} personas permitidas",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(Dimens.md))

            LinearProgressIndicator(
                progress = { (sensor.conteo.toFloat() / sensor.limite).coerceIn(0f, 1f) },
                color = colores.acento,
                trackColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(Dimens.md))

            EstadoAforoChip(estado = sensor.estado)

            Spacer(modifier = Modifier.height(Dimens.sm))
            Text(
                text = "Última sincronización: $lastUpdate",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun LimiteCard(limite: Int, onCambiar: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Límite de aforo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$limite personas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FilledTonalButton(onClick = onCambiar) {
                Text("Cambiar")
            }
        }
    }
}

@Composable
private fun LimiteDialog(
    limiteActual: Int,
    onGuardar: (Int) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember { mutableStateOf(limiteActual.toString()) }
    val valor = texto.toIntOrNull()
    val valido = valor != null && valor in 1..LIMITE_MAXIMO

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Cambiar límite") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { nuevo -> texto = nuevo.filter { it.isDigit() }.take(4) },
                label = { Text("Personas permitidas") },
                isError = !valido,
                supportingText = {
                    Text("Entre 1 y $LIMITE_MAXIMO. En amarillo desde el 80 % y en rojo al llegar al límite.")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { valor?.let(onGuardar) },
                enabled = valido
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text("Cancelar")
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MjpegStreamViewer(streamUrl: String) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.BLACK)
                settings.apply {
                    javaScriptEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    allowContentAccess = true
                }
                webViewClient = WebViewClient()
            }
        },
        update = { webView ->
            // Solo recargar si la URL del stream realmente cambió, evitando parpadeos al actualizar el aforo
            if (webView.tag != streamUrl) {
                webView.tag = streamUrl
                val htmlData = """
                    <html>
                    <head>
                        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                        <style>
                            body { margin: 0; padding: 0; background-color: #000000; display: flex; align-items: center; justify-content: center; height: 100vh; overflow: hidden; }
                            img { width: 100%; height: 100%; object-fit: contain; }
                        </style>
                    </head>
                    <body>
                        <img src="$streamUrl" alt="Cargando señal ESP32-CAM..." />
                    </body>
                    </html>
                """.trimIndent()

                webView.loadDataWithBaseURL(null, htmlData, "text/html", "utf-8", null)
            }
        },
        // Cerrar el stream al salir del sensor para no dejarlo abierto en segundo plano
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
        modifier = Modifier.fillMaxSize()
    )
}
