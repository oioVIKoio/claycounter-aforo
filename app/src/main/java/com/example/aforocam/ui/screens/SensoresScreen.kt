package com.example.aforocam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.aforocam.model.Sensor
import com.example.aforocam.ui.components.AppTopBar
import com.example.aforocam.ui.components.EstadoAforoChip
import com.example.aforocam.ui.components.TrianguloAlerta
import com.example.aforocam.ui.theme.Dimens
import com.example.aforocam.ui.theme.colores
import com.example.aforocam.viewmodel.AforoViewModel

@Composable
fun SensoresScreen(
    viewModel: AforoViewModel,
    onSensorClick: (String) -> Unit
) {
    val sensores by viewModel.sensores.collectAsState()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                titulo = "Sensores",
                subtitulo = "Toca un bloque para ver su cámara y contador"
            )
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(Dimens.lg),
            horizontalArrangement = Arrangement.spacedBy(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            items(sensores, key = { it.id }) { sensor ->
                SensorBloque(sensor = sensor, onClick = { onSensorClick(sensor.id) })
            }
        }
    }
}

@Composable
private fun SensorBloque(
    sensor: Sensor,
    onClick: () -> Unit
) {
    val colores = sensor.estado.colores()

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = colores.contenedor,
            contentColor = colores.contenido
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Dimens.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(Dimens.avatarSensor)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sensor.id,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colores.acento
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (sensor.excedente > 0) {
                    TrianguloAlerta(excedente = sensor.excedente)
                }
            }

            Spacer(modifier = Modifier.height(Dimens.md))

            Text(
                text = sensor.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sensor.zona,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sensor.descripcion,
                style = MaterialTheme.typography.bodySmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(Dimens.md))

            Text(
                text = "${sensor.conteo} / ${sensor.limite}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (sensor.excedente > 0) "${sensor.excedente} sobre el límite" else "personas",
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(modifier = Modifier.height(Dimens.sm))

            EstadoAforoChip(estado = sensor.estado)
        }
    }
}
