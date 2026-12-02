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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.ruta.RutaTarifaCalculator
import com.example.proyectobelmonte1.viewmodel.PagoWebpayPendiente
import java.math.BigDecimal

@Composable
fun BadgeEstadoPago(
    estadoPago: String?,
    numeroBoleta: String? = null,
    modifier: Modifier = Modifier
) {
    val norm = TrasladoUiRules.normalizarEstadoPago(estadoPago, numeroBoleta) ?: return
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
    modifier: Modifier = Modifier,
    montoCalculado: BigDecimal? = null,
    distanciaKm: Double? = null,
    duracionEstimadaMinutos: Int? = null,
    fuenteRuta: String? = null,
    calculandoRuta: Boolean = false,
    onRecalcularRuta: (() -> Unit)? = null
) {
    val estadoPagoNorm = TrasladoUiRules.normalizarEstadoPago(estadoPago, numeroBoleta)
    val estaAprobado = estadoPagoNorm == "APROBADO"
    val estaRechazado = estadoPagoNorm == "RECHAZADO"
    val estadoTrasladoNorm = TrasladoUiRules.normalizarEstado(estadoTraslado)
    val esCancelado = estadoTrasladoNorm == "CANCELADO"
    val esFinalizado = estadoTrasladoNorm == "FINALIZADO"
    val puedeIniciar = TrasladoUiRules.puedePagarWebpay(
        rol = if (esAdministrador) "ADMINISTRADOR" else "",
        estado = estadoTraslado,
        estadoPago = estadoPagoNorm,
        modoOffline = modoOffline
    )

    val montoEfectivo = montoPago ?: montoCalculado
    val montoParaCobro = montoCalculado ?: montoPago

    // Si no es administrador y no hay información de tarifa ni de pago, no mostramos la tarjeta
    if (!esAdministrador && estadoPagoNorm == null && montoEfectivo == null) return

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
                    text = if (esAdministrador) "Tarifa del Viaje y Pago Webpay" else "Tarifa y Estado de Cobro",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (estadoPagoNorm != null) {
                    BadgeEstadoPago(estadoPago = estadoPagoNorm)
                }
            }

            // Bloque informativo de ruta y monto calculado por el sistema (solo lectura, sin campo editable)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (calculandoRuta && montoEfectivo == null) {
                        Text(
                            text = "Calculando distancia, tiempo estimado y tarifa de la ruta...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val resumenRuta = buildList {
                            if (distanciaKm != null && distanciaKm > 0.0) {
                                add("Distancia: ${RutaTarifaCalculator.formatearDistanciaKm(distanciaKm)}")
                            }
                            if (duracionEstimadaMinutos != null && duracionEstimadaMinutos > 0) {
                                add("Tiempo est.: ${RutaTarifaCalculator.formatearDuracionMinutos(duracionEstimadaMinutos)}")
                            }
                        }.joinToString(" · ")

                        if (resumenRuta.isNotBlank()) {
                            Text(
                                text = resumenRuta,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (estaAprobado) "Monto cobrado" else "Monto calculado del viaje",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = TrasladoUiRules.formatearMontoClp(montoEfectivo),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "${RutaTarifaCalculator.etiquetaFuente(fuenteRuta)} · ${
                                TrasladoUiRules.estadoCobroViaje(estadoTraslado, estadoPagoNorm, numeroBoleta)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        if (montoEfectivo != null) {
                            Text(
                                text = "Monto: ${TrasladoUiRules.formatearMontoClp(montoEfectivo)}",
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
                                text = "Puedes reintentar el pago iniciando una nueva sesión en Webpay integración con la tarifa calculada del viaje.",
                                color = Color(0xFFFECACA),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else if (esFinalizado) {
                    Text(
                        text = "Viaje finalizado y listo para cobrar con la tarifa calculada por el sistema.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (modoOffline) {
                    Text(
                        text = "Sin conexión: iniciar o confirmar pagos con Webpay requiere internet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (montoParaCobro != null && montoParaCobro > BigDecimal.ZERO) {
                    val montoFmt = TrasladoUiRules.formatearMontoClp(montoParaCobro)
                    Button(
                        onClick = { onIniciarPago(montoParaCobro) },
                        enabled = puedeIniciar && !procesando && !calculandoRuta,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when {
                                procesando -> "Iniciando Webpay..."
                                calculandoRuta -> "Calculando tarifa..."
                                estaRechazado -> "Reintentar pago ($montoFmt) con Webpay"
                                else -> "Pagar $montoFmt con Webpay (Integración)"
                            }
                        )
                    }
                } else if (!calculandoRuta) {
                    Text(
                        text = "Aún no se dispone del monto calculado de la ruta para iniciar el cobro.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (onRecalcularRuta != null) {
                        OutlinedButton(
                            onClick = onRecalcularRuta,
                            enabled = !procesando,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Calcular tarifa desde ruta")
                        }
                    }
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
    val yaEvaluado = evaluado || (calificacionActual != null && calificacionActual in 1..5)
    val puedeEvaluar = TrasladoUiRules.puedeEvaluarTraslado(
        rol = rolUsuario,
        estado = estadoTraslado,
        evaluado = yaEvaluado,
        modoOffline = modoOffline
    )

    // Mostrar solo si el traslado ya fue evaluado o si está FINALIZADO
    if (!esFinalizado && !yaEvaluado) return

    var estrellasSeleccionadas by rememberSaveable(trasladoId) { mutableIntStateOf(0) }
    var comentarioInput by rememberSaveable(trasladoId) { mutableStateOf("") }
    var errorValidacionLocal by rememberSaveable(trasladoId) { mutableStateOf("") }
    var envioIniciado by rememberSaveable(trasladoId) { mutableStateOf(false) }

    LaunchedEffect(enviando, errorMensaje, yaEvaluado) {
        if (!enviando && (!errorMensaje.isNullOrBlank() || yaEvaluado)) {
            envioIniciado = false
        }
    }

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

            if (yaEvaluado) {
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
                            text = if (nota in 1..5) "Traslado evaluado · $nota / 5 estrellas" else "Traslado evaluado",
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
                        val notaUnica = if (TrasladoUiRules.normalizarRol(rolUsuario) == "SOLICITANTE") {
                            "Ya registraste tu calificación. Solo se permite una calificación por traslado."
                        } else {
                            "Calificación registrada por el pasajero."
                        }
                        Text(
                            text = notaUnica,
                            color = Color(0xFFBBF7D0),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            } else if (puedeEvaluar) {
                val bloqueadoEnvio = enviando || envioIniciado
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
                            enabled = !bloqueadoEnvio,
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
                    enabled = !bloqueadoEnvio,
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
                        if (bloqueadoEnvio) return@Button
                        val err = TrasladoUiRules.validarEvaluacion(estrellasSeleccionadas, comentarioInput)
                        if (err != null) {
                            errorValidacionLocal = err
                        } else {
                            errorValidacionLocal = ""
                            envioIniciado = true
                            onEnviarEvaluacion(
                                estrellasSeleccionadas,
                                comentarioInput.trim().ifBlank { null }
                            )
                        }
                    },
                    enabled = !bloqueadoEnvio && estrellasSeleccionadas in 1..5,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (bloqueadoEnvio) "Enviando calificación..." else "Enviar calificación")
                }
            } else {
                val rolNorm = TrasladoUiRules.normalizarRol(rolUsuario)
                val motivoBloqueo = when {
                    modoOffline -> "Sin conexión: necesitas internet para calificar este traslado."
                    rolNorm == "ADMINISTRADOR" ->
                        "Solo el pasajero puede calificar este traslado. Aún no registra evaluación."
                    rolNorm == "CONDUCTOR" ->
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
