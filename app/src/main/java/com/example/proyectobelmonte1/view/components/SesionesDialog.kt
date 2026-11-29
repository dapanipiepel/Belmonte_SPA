package com.example.proyectobelmonte1.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.viewmodel.AuthViewModel

@Composable
fun SesionesActivasDialog(
    authViewModel: AuthViewModel,
    onDismiss: () -> Unit,
    onSesionActualRevocada: () -> Unit
) {
    LaunchedEffect(Unit) {
        authViewModel.limpiarMensajeSesiones()
        authViewModel.cargarSesionesActivas()
    }

    val sesiones = authViewModel.sesionesActivas
    val cargando = authViewModel.cargandoSesiones
    val mensaje = authViewModel.mensajeSesiones

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text("Sesiones activas (${sesiones.size})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mensaje.isNotBlank()) {
                    Text(
                        text = mensaje,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { authViewModel.renovarSesionActual() },
                        enabled = !cargando,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Renovar")
                    }
                    OutlinedButton(
                        onClick = { authViewModel.revocarOtrasSesiones() },
                        enabled = !cargando && sesiones.size > 1,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Revocar otras")
                    }
                }

                if (cargando && sesiones.isEmpty()) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else if (sesiones.isEmpty()) {
                    Text(
                        text = "No se encontraron sesiones activas.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sesiones.forEach { s ->
                        val esActual = s.actual || s.sesionId == authViewModel.sesionActualId
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (esActual) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (esActual) {
                                        "Sesión actual · ${s.sesionId.take(8)}..."
                                    } else {
                                        "Sesión · ${s.sesionId.take(8)}..."
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                                if (!s.fechaInicio.isNullOrBlank()) {
                                    Text(
                                        text = "Inicio: ${FormHelpers.formatearFechaHoraLocal(s.fechaInicio)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (!s.fechaExpiracion.isNullOrBlank()) {
                                    Text(
                                        text = "Expira: ${FormHelpers.formatearFechaHoraLocal(s.fechaExpiracion)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        authViewModel.revocarSesionPropia(
                                            sesionId = s.sesionId,
                                            onSesionActualRevocada = onSesionActualRevocada
                                        )
                                    },
                                    enabled = !cargando
                                ) {
                                    Text(if (esActual) "Cerrar esta sesión" else "Revocar sesión")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !cargando
            ) {
                Text("Cerrar")
            }
        }
    )
}
