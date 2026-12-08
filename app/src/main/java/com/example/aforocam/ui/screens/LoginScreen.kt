package com.example.aforocam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aforocam.ui.theme.Dimens
import com.example.aforocam.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            onLoginSuccess()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(Dimens.xl)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.logo)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Sensors,
                    contentDescription = "Logo",
                    modifier = Modifier.size(Dimens.iconoGrande),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(Dimens.lg))

            Text(
                text = "CLAYCOUNTER",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = "Ingresa tu PIN de acceso",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Dimens.xl))

            PuntosPin(cantidad = uiState.pin.length)

            Spacer(modifier = Modifier.height(Dimens.md))

            // Espacio reservado para que el teclado no salte al aparecer el error
            Text(
                text = uiState.errorMessage ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(Dimens.md))

            TecladoPin(
                onDigito = viewModel::onDigito,
                onBorrar = viewModel::onBorrar
            )
        }
    }
}

@Composable
private fun PuntosPin(cantidad: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.lg),
        modifier = Modifier.semantics {
            contentDescription = "$cantidad de ${AuthViewModel.LONGITUD_PIN} dígitos ingresados"
        }
    ) {
        repeat(AuthViewModel.LONGITUD_PIN) { indice ->
            val lleno = indice < cantidad
            Box(
                modifier = Modifier
                    .size(Dimens.puntoPin)
                    .clip(CircleShape)
                    .background(if (lleno) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

@Composable
private fun TecladoPin(
    onDigito: (Int) -> Unit,
    onBorrar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
        listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.lg)) {
                fila.forEach { digito -> TeclaDigito(digito, onDigito) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.lg)) {
            Spacer(modifier = Modifier.size(Dimens.teclaPin))
            TeclaDigito(0, onDigito)
            IconButton(
                onClick = onBorrar,
                modifier = Modifier.size(Dimens.teclaPin)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Borrar dígito",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TeclaDigito(digito: Int, onDigito: (Int) -> Unit) {
    FilledTonalButton(
        onClick = { onDigito(digito) },
        modifier = Modifier.size(Dimens.teclaPin),
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(
            text = "$digito",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
