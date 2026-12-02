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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.model.AvisoNotificacion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val FORMATO_AVISO_FECHA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun BandejaAvisosDialog(
    avisos: List<AvisoNotificacion>,
    noLeidos: Int,
    reconciliando: Boolean,
    onSincronizar: () -> Unit,
    onMarcarTodosLeidos: () -> Unit,
    onAbrirAviso: (AvisoNotificacion) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (noLeidos > 0) {
                    "Bandeja de avisos ($noLeidos sin leer)"
                } else {
                    "Bandeja de avisos (${avisos.size})"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSincronizar,
                        enabled = !reconciliando,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (reconciliando) "Sincronizando..." else "Sincronizar")
                    }
                    OutlinedButton(
                        onClick = onMarcarTodosLeidos,
                        enabled = noLeidos > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Marcar leídos")
                    }
                }

                if (avisos.isEmpty()) {
                    Text(
                        text = "No hay avisos registrados en este dispositivo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    avisos.forEach { aviso ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (!aviso.leido) {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = aviso.titulo,
                                        fontWeight = if (!aviso.leido) FontWeight.Bold else FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val etiquetaOrigen = if (aviso.origen == AvisoNotificacion.ORIGEN_RECONCILIACION) {
                                        "Reconciliado"
                                    } else {
                                        "Push"
                                    }
                                    Text(
                                        text = etiquetaOrigen,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (aviso.cuerpo.isNotBlank()) {
                                    Text(
                                        text = aviso.cuerpo,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                val fechaTexto = formatearTimestampAviso(aviso.recibidoEnEpochMillis)
                                val meta = buildList {
                                    FcmPayloadParser.etiquetaEstadoAviso(aviso.estado)?.let { add("Estado: $it") }
                                    if (fechaTexto.isNotBlank()) add(fechaTexto)
                                    if (!aviso.leido) add("Nuevo")
                                }.joinToString(" · ")

                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (aviso.trasladoId != null) {
                                    TextButton(onClick = { onAbrirAviso(aviso) }) {
                                        Text("Ver traslado #${aviso.trasladoId}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

private fun formatearTimestampAviso(epochMillis: Long): String {
    return runCatching {
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(FORMATO_AVISO_FECHA)
    }.getOrDefault("")
}
