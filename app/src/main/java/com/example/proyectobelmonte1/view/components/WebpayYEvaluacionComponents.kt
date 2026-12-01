package com.example.proyectobelmonte1.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.viewmodel.PagoWebpayPendiente
import java.math.BigDecimal

@Composable
fun BadgeEstadoPago(
    estadoPago: String?,
    numeroBoleta: String? = null,
    modifier: Modifier = Modifier
) {
    val norm = estadoPago?.trim()?.uppercase()?.ifBlank { null } ?: return
    val (fondo, texto, etiqueta) = when (norm) {
        "APROBADO" -> Triple(
            Color(0xFF143527),
            Color(0xFF4ADE80),
            if (!numeroBoleta.isNullOrBlank()) "Pagado · $numeroBoleta" else "Pago aprobado"
        )
        "RECHAZADO" -> Triple(
            Color(0xFF3E1820),
            Color(0xFFFCA5A5),
            "Pago rechazado"
        )
        else -> Triple(
            Color(0xFF3B2E13),
            Color(0xFFFBBF24),
            "Pago $norm"
        )
    }

    Surface(
        modifier = modifier,
        color = fondo,
        contentColor = texto,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (norm == "APROBADO") Icons.AutoMirrored.Filled.ReceiptLong else Icons.Default.Payment,
                contentDescription = etiqueta,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun BadgeReputacionConductor(
    promedio: Double?,
    totalEvaluaciones: Int?,
    modifier: Modifier = Modifier
) {
    val texto = TrasladoUiRules.formatearReputacionConductor(promedio, totalEvaluaciones) ?: return
    Surface(
        modifier = modifier,
        color = Color(0xFF3B2E13),
        contentColor = Color(0xFFFBBF24),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaPagoWebpay(
    trasladoId: Long,
    estadoTraslado: String,
    esAdministrador: Boolean,
    modoOffline: Boolean,
    estadoPago: String?,
    numeroBoleta: String?,
    fechaPago: String?,
    montoPago: BigDecimal?,
    metodoPago: String?,
    pagoPendiente: PagoWebpayPendiente?,
    procesando: Boolean,
    errorMensaje: String?,
    onIniciarPago: (BigDecimal) -> Unit,
    onAbrirWebpayNuevamente: (String) -> Unit,
    onConfirmarPago: (cancelado: Boolean) -> Unit,
    onDescartarPendiente: () -> Unit,
    onLimpiarError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoPagoNorm = estadoPago?.trim()?.uppercase()?.ifBlank { null }
    val estaAprobado = estadoPagoNorm == "APROBADO"
    val estaRechazado = estadoPagoNorm == "RECHAZADO"
    val esCancelado = TrasladoUiRules.normalizarEstado(estadoTraslado) == "CANCELADO"
    val puedeIniciar = TrasladoUiRules.puedePagarWebpay(
        rol = if (esAdministrador) "ADMINISTRADOR" else "",
        estado = estadoTraslado,
        estadoPago = estadoPagoNorm,
        modoOffline = modoOffline
    )

    // Si no es administrador y no hay información de pago, no mostramos la tarjeta
    if (!esAdministrador && estadoPagoNorm == null) return

    var montoInput by rememberSaveable(trasladoId, montoPago?.toPlainString()) {
        mutableStateOf(
            montoPago?.stripTrailingZeros()?.toPlainString().orEmpty()
        )
    }
    var errorValidacionLocal by rememberSaveable(trasladoId) { mutableStateOf("") }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pago Webpay y Boleta",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (estadoPagoNorm != null) {
                    BadgeEstadoPago(estadoPago = estadoPagoNorm)
                }
            }

            if (!errorMensaje.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Error pago",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMensaje,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onLimpiarError) {
                            Text("Cerrar")
                        }
                    }
                }
            }

            if (estaAprobado) {
                Surface(
                    color = Color(0xFF143527),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Pago aprobado",
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Pago APROBADO · ${metodoPago ?: "WEBPAY"}",
                                color = Color(0xFF4ADE80),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!numeroBoleta.isNullOrBlank()) {
                            Text(
                                text = "Boleta: $numeroBoleta",
                                color = Color(0xFFDCFCE7),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (montoPago != null) {
                            Text(
                                text = "Monto: ${TrasladoUiRules.formatearMontoClp(montoPago)}",
                                color = Color(0xFFDCFCE7),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!fechaPago.isNullOrBlank()) {
                            Text(
                                text = "Fecha de pago: ${FormHelpers.formatearFechaHoraLocal(fechaPago)}",
                                color = Color(0xFFDCFCE7),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else if (esCancelado) {
                Text(
                    text = "Los traslados cancelados no admiten pago con Webpay.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (pagoPendiente != null && pagoPendiente.trasladoId == trasladoId && esAdministrador) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Sesión Webpay en curso (${pagoPendiente.ambiente})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (pagoPendiente.buyOrder.isNotBlank()) {
                            Text(
                                text = "Orden de compra: ${pagoPendiente.buyOrder}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Monto: ${TrasladoUiRules.formatearMontoClp(pagoPendiente.monto)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Al regresar desde Webpay se confirmará el pago automáticamente, o puedes confirmarlo/cancelarlo aquí.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = { onConfirmarPago(false) },
                    enabled = !procesando && !modoOffline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (procesando) "Confirmando pago..." else "Confirmar pago Webpay")
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAbrirWebpayNuevamente(pagoPendiente.url) },
                        enabled = !procesando && pagoPendiente.url.isNotBlank()
                    ) {
                        Text("Abrir Webpay")
                    }
                    OutlinedButton(
                        onClick = { onConfirmarPago(true) },
                        enabled = !procesando && !modoOffline
                    ) {
                        Text("Informar cancelación")
                    }
                    TextButton(
                        onClick = onDescartarPendiente,
                        enabled = !procesando
                    ) {
                        Text("Cerrar intento")
                    }
                }
            } else if (esAdministrador) {
                if (estaRechazado) {
                    Surface(
                        color = Color(0xFF3E1820),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pago RECHAZADO (sin boleta emitida)",
                                color = Color(0xFFFCA5A5),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Puedes reintentar el pago iniciando una nueva sesión en Webpay integración.",
                                color = Color(0xFFFECACA),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (modoOffline) {
                    Text(
                        text = "Sin conexión: iniciar o confirmar pagos con Webpay requiere internet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (errorValidacionLocal.isNotBlank()) {
                    Text(
                        text = errorValidacionLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = montoInput,
                    onValueChange = { nuevo ->
                        montoInput = nuevo.filter { it.isDigit() || it == '.' || it == ',' }
                        if (errorValidacionLocal.isNotBlank()) errorValidacionLocal = ""
                    },
                    label = { Text("Monto a pagar (CLP)") },
                    placeholder = { Text("Ej: 25000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = puedeIniciar && !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val montoValido = TrasladoUiRules.validarMontoWebpay(montoInput)
                        if (montoValido == null) {
                            errorValidacionLocal = "Ingresa un monto válido mayor a 0."
                        } else {
                            errorValidacionLocal = ""
                            onIniciarPago(montoValido)
                        }
                    },
                    enabled = puedeIniciar && !procesando && montoInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            procesando -> "Iniciando Webpay..."
                            estaRechazado -> "Reintentar pago con Webpay"
                            else -> "Pagar con Webpay (Integración)"
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun TarjetaEvaluacionTraslado(
    trasladoId: Long,
    estadoTraslado: String,
    rolUsuario: String,
    modoOffline: Boolean,
    evaluado: Boolean,
    calificacionActual: Int?,
    comentarioActual: String?,
    fechaEvaluacion: String?,
    conductorNombre: String?,
    promedioConductor: Double?,
    totalEvaluacionesConductor: Int?,
    enviando: Boolean,
    errorMensaje: String?,
    onEnviarEvaluacion: (calificacion: Int, comentario: String?) -> Unit,
    onLimpiarError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val esFinalizado = TrasladoUiRules.normalizarEstado(estadoTraslado) == "FINALIZADO"
    val puedeEvaluar = TrasladoUiRules.puedeEvaluarTraslado(
        rol = rolUsuario,
        estado = estadoTraslado,
        evaluado = evaluado,
        modoOffline = modoOffline
    )

    // Mostrar solo si el traslado ya fue evaluado o si está FINALIZADO
    if (!esFinalizado && !evaluado) return

    var estrellasSeleccionadas by rememberSaveable(trasladoId) { mutableIntStateOf(0) }
    var comentarioInput by rememberSaveable(trasladoId) { mutableStateOf("") }
    var errorValidacionLocal by rememberSaveable(trasladoId) { mutableStateOf("") }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Evaluación del Servicio y Conductor",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                BadgeReputacionConductor(
                    promedio = promedioConductor,
                    totalEvaluaciones = totalEvaluacionesConductor
                )
            }

            if (!conductorNombre.isNullOrBlank() && conductorNombre != "Sin asignar") {
                Text(
                    text = "Conductor: $conductorNombre",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!errorMensaje.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMensaje,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onLimpiarError) {
                            Text("Cerrar")
                        }
                    }
                }
            }

            if (evaluado) {
                val nota = calificacionActual ?: 0
                Surface(
                    color = Color(0xFF143527),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (nota > 0) "Traslado evaluado · $nota / 5 estrellas" else "Traslado evaluado",
                            color = Color(0xFF4ADE80),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (nota in 1..5) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (i in 1..5) {
                                    Icon(
                                        imageVector = if (i <= nota) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        if (!comentarioActual.isNullOrBlank()) {
                            Text(
                                text = "\"$comentarioActual\"",
                                color = Color(0xFFDCFCE7),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!fechaEvaluacion.isNullOrBlank()) {
                            Text(
                                text = "Registrada el ${FormHelpers.formatearFechaHoraLocal(fechaEvaluacion)}",
                                color = Color(0xFFDCFCE7),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else if (puedeEvaluar) {
                Text(
                    text = "Selecciona una puntuación de 1 a 5 estrellas:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (estrella in 1..5) {
                        val seleccionada = estrella <= estrellasSeleccionadas
                        val etiqueta = if (estrella == 1) "1 estrella" else "$estrella estrellas"
                        IconButton(
                            onClick = {
                                estrellasSeleccionadas = estrella
                                if (errorValidacionLocal.isNotBlank()) errorValidacionLocal = ""
                            },
                            enabled = !enviando,
                            modifier = Modifier.semantics { contentDescription = etiqueta }
                        ) {
                            Icon(
                                imageVector = if (seleccionada) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = etiqueta,
                                tint = if (seleccionada) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                if (estrellasSeleccionadas in 1..5) {
                    Text(
                        text = "Puntuación seleccionada: $estrellasSeleccionadas / 5",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                OutlinedTextField(
                    value = comentarioInput,
                    onValueChange = { nuevo ->
                        comentarioInput = nuevo.take(ViajeRepository.MAX_COMENTARIO_EVALUACION_LENGTH)
                        if (errorValidacionLocal.isNotBlank()) errorValidacionLocal = ""
                    },
                    label = { Text("Comentario (opcional)") },
                    placeholder = { Text("¿Cómo fue el servicio y la atención del conductor?") },
                    supportingText = {
                        Text("${comentarioInput.length}/${ViajeRepository.MAX_COMENTARIO_EVALUACION_LENGTH}")
                    },
                    enabled = !enviando,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorValidacionLocal.isNotBlank()) {
                    Text(
                        text = errorValidacionLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                Button(
                    onClick = {
                        val err = TrasladoUiRules.validarEvaluacion(estrellasSeleccionadas, comentarioInput)
                        if (err != null) {
                            errorValidacionLocal = err
                        } else {
                            errorValidacionLocal = ""
                            onEnviarEvaluacion(
                                estrellasSeleccionadas,
                                comentarioInput.trim().ifBlank { null }
                            )
                        }
                    },
                    enabled = !enviando && estrellasSeleccionadas in 1..5,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (enviando) "Enviando calificación..." else "Enviar calificación")
                }
            } else {
                val motivoBloqueo = when {
                    modoOffline -> "Sin conexión: necesitas internet para calificar este traslado."
                    TrasladoUiRules.normalizarRol(rolUsuario) == "CONDUCTOR" ->
                        "Este traslado aún no ha recibido una calificación."
                    else -> "Este traslado no está disponible para calificación."
                }
                Text(
                    text = motivoBloqueo,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
