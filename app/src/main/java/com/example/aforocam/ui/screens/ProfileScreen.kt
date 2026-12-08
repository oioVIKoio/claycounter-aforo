package com.example.aforocam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.aforocam.ui.components.AppTopBar
import com.example.aforocam.ui.theme.Dimens
import com.example.aforocam.viewmodel.AuthViewModel

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onLogout: () -> Unit
) {
    val user by authViewModel.currentUser.collectAsState()
    val serverIp by authViewModel.currentServerIp.collectAsState()
    var editandoServidor by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(titulo = "Perfil de Usuario")
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(Dimens.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(Dimens.lg))

            Box(
                modifier = Modifier
                    .size(Dimens.avatarPerfil)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Avatar",
                    modifier = Modifier.size(Dimens.iconoGrande),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(Dimens.lg))

            Text(
                text = user.name.ifEmpty { "Operador de Aforo" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = user.role,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Dimens.xxl))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(Dimens.lg)) {
                    ProfileItem(
                        icon = Icons.Default.Email,
                        label = "Correo Electrónico",
                        value = user.email.ifEmpty { "no-disponible@control.com" }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.md))
                    ProfileItem(
                        icon = Icons.Default.AdminPanelSettings,
                        label = "Identificador de Operador",
                        value = user.id.ifEmpty { "USR-001" }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.md))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileItem(
                            icon = Icons.Default.Dns,
                            label = "Servidor Asignado",
                            value = serverIp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { editandoServidor = true }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Cambiar servidor")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = { authViewModel.logout(onLogout) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.altoBoton),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(Dimens.sm))
                Text(
                    text = "Cerrar Sesión",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    if (editandoServidor) {
        ServidorDialog(
            servidorActual = serverIp,
            onGuardar = { nuevo ->
                authViewModel.guardarServidor(nuevo)
                editandoServidor = false
            },
            onCancelar = { editandoServidor = false }
        )
    }
}

@Composable
private fun ServidorDialog(
    servidorActual: String,
    onGuardar: (String) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember { mutableStateOf(servidorActual) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Servidor del Sensor A") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                label = { Text("IP y puerto") },
                placeholder = { Text("ej. 10.0.2.2:8000") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(texto) },
                enabled = texto.isNotBlank()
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

@Composable
fun ProfileItem(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Dimens.icono)
        )
        Spacer(modifier = Modifier.width(Dimens.lg))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
