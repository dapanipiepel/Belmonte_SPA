package com.example.proyectobelmonte1.view.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TripOrigin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.data.ruta.RutaTarifaCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import kotlin.time.Duration.Companion.milliseconds

private data class ColoresEstadoBadge(
    val fondo: Color,
    val texto: Color
)

private fun coloresParaEstado(estado: String?): ColoresEstadoBadge =
    when (TrasladoUiRules.normalizarEstado(estado)) {
        "PENDIENTE" -> ColoresEstadoBadge(
            fondo = Color(0xFF3B2E13),
            texto = Color(0xFFFBBF24)
        )
        "ASIGNADO" -> ColoresEstadoBadge(
            fondo = Color(0xFF2E214F),
            texto = Color(0xFFC4B5FD)
        )
        "EN_CURSO" -> ColoresEstadoBadge(
            fondo = Color(0xFF123635),
            texto = Color(0xFF2DD4BF)
        )
        "FINALIZADO" -> ColoresEstadoBadge(
            fondo = Color(0xFF143527),
            texto = Color(0xFF4ADE80)
        )
        "CANCELADO" -> ColoresEstadoBadge(
            fondo = Color(0xFF3E1820),
            texto = Color(0xFFFCA5A5)
        )
        else -> ColoresEstadoBadge(
            fondo = Color(0xFF25283B),
            texto = Color(0xFFD1D5DB)
        )
    }

@Composable
fun EstadoTrasladoBadge(
    estado: String?,
    modifier: Modifier = Modifier
) {
    val colores = coloresParaEstado(estado)
    Surface(
        modifier = modifier,
        color = colores.fondo,
        contentColor = colores.texto,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = TrasladoUiRules.etiquetaEstado(estado),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun VueloBadge(
    numeroVuelo: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
        contentColor = MaterialTheme.colorScheme.secondary,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Flight,
                contentDescription = "Vuelo",
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Vuelo $numeroVuelo",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun BannerCacheOffline(
    visible: Boolean,
    modifier: Modifier = Modifier,
    texto: String = "Modo offline: mostrando últimos traslados guardados en caché local para tu cuenta.",
    cargando: Boolean = false,
    onReintentar: (() -> Unit)? = null
) {
    if (!visible) return
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF3B2E13)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Offline",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = texto,
                    color = Color(0xFFFDE68A),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onReintentar != null) {
                TextButton(
                    onClick = onReintentar,
                    enabled = !cargando
                ) {
                    Text(
                        text = if (cargando) "Reintentando..." else "Reintentar conexión",
                        color = Color(0xFFFBBF24),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun EstadoListaVaciaConAccion(
    titulo: String,
    descripcion: String,
    modifier: Modifier = Modifier,
    etiquetaAccion: String? = null,
    cargando: Boolean = false,
    onAccion: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = descripcion,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            if (!etiquetaAccion.isNullOrBlank() && onAccion != null) {
                OutlinedButton(
                    onClick = onAccion,
                    enabled = !cargando
                ) {
                    Text(if (cargando) "Actualizando..." else etiquetaAccion)
                }
            }
        }
    }
}

fun abrirNavegacionGpsExterna(
    context: Context,
    direccion: String,
    latitud: Double?,
    longitud: Double?,
    onAviso: (String) -> Unit
) {
    val tieneCoords = latitud != null && longitud != null
    if (!tieneCoords) {
        onAviso("Navegando por dirección, la ubicación exacta puede variar.")
    } else {
        onAviso("")
    }

    val query = if (tieneCoords) "$latitud,$longitud" else Uri.encode(direccion)
    val uriWaze = "https://waze.com/ul?q=$query&navigate=yes".toUri()
    val intentWaze = Intent(Intent.ACTION_VIEW, uriWaze).apply { setPackage("com.waze") }

    try {
        context.startActivity(intentWaze)
    } catch (_: ActivityNotFoundException) {
        try {
            val uriMaps = "https://www.google.com/maps/dir/?api=1&destination=$query&travelmode=driving".toUri()
            context.startActivity(Intent(Intent.ACTION_VIEW, uriMaps))
        } catch (_: ActivityNotFoundException) {
            onAviso("No se encontró ninguna aplicación de mapas instalada (Waze o Google Maps).")
        }
    }
}

fun abrirRutaCompletaMaps(
    context: Context,
    origenDireccion: String,
    latOrigen: Double?,
    lngOrigen: Double?,
    destinoDireccion: String,
    latDestino: Double?,
    lngDestino: Double?,
    onAviso: (String) -> Unit
) {
    val tieneCoordsOrigen = latOrigen != null && lngOrigen != null
    val tieneCoordsDestino = latDestino != null && lngDestino != null
    if (!tieneCoordsOrigen || !tieneCoordsDestino) {
        onAviso("Mostrando ruta origen-destino en mapa usando dirección textual donde falten coordenadas GPS.")
    } else {
        onAviso("")
    }
    val originParam = if (tieneCoordsOrigen) "$latOrigen,$lngOrigen" else Uri.encode(origenDireccion)
    val destParam = if (tieneCoordsDestino) "$latDestino,$lngDestino" else Uri.encode(destinoDireccion)
    val uriMaps = "https://www.google.com/maps/dir/?api=1&origin=$originParam&destination=$destParam&travelmode=driving".toUri()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uriMaps))
    } catch (_: ActivityNotFoundException) {
        abrirNavegacionGpsExterna(context, destinoDireccion, latDestino, lngDestino, onAviso)
    }
}

@Composable
fun BarraBusquedaYFiltrosTraslados(
    consulta: String,
    onConsultaChange: (String) -> Unit,
    filtros: List<FiltroEstadoTraslado>,
    filtroSeleccionado: FiltroEstadoTraslado,
    onFiltroChange: (FiltroEstadoTraslado) -> Unit,
    conteos: Map<FiltroEstadoTraslado, Int>,
    modifier: Modifier = Modifier,
    placeholder: String = "Buscar pasajero, comuna, patente o vuelo"
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = consulta,
            onValueChange = onConsultaChange,
            placeholder = { Text(placeholder) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Buscar"
                )
            },
            trailingIcon = {
                if (consulta.isNotBlank()) {
                    IconButton(onClick = { onConsultaChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar búsqueda"
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filtros.forEach { filtro ->
                val count = conteos[filtro] ?: 0
                FilterChip(
                    selected = filtro == filtroSeleccionado,
                    onClick = { onFiltroChange(filtro) },
                    label = { Text("${filtro.etiqueta} ($count)") }
                )
            }
        }
    }
}

@Composable
fun EstadoListaVaciaFiltrada(
    mensaje: String,
    hayFiltrosActivos: Boolean,
    onLimpiarFiltros: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = mensaje,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            if (hayFiltrosActivos) {
                TextButton(onClick = onLimpiarFiltros) {
                    Text("Limpiar búsqueda y filtros")
                }
            }
        }
    }
}

@Composable
fun FilaDatoIcono(
    icono: ImageVector,
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icono,
            contentDescription = etiqueta,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valor,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EncabezadoTarjetaTraslado(
    trasladoId: Long,
    estado: String?,
    numeroVuelo: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Traslado #$trasladoId",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            EstadoTrasladoBadge(estado = estado)
        }
        val vueloLimpio = numeroVuelo?.trim()?.ifBlank { null }
        if (vueloLimpio != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VueloBadge(numeroVuelo = vueloLimpio)
            }
        }
    }
}

@Composable
fun BloqueResumenRutaYTarifa(
    distanciaKm: Double?,
    duracionEstimadaMinutos: Int?,
    montoCalculado: BigDecimal?,
    modifier: Modifier = Modifier,
    estadoTraslado: String? = null,
    estadoPago: String? = null,
    numeroBoleta: String? = null,
    fuenteRuta: String? = null,
    calculandoRuta: Boolean = false,
    titulo: String = "Ruta y tarifa calculada",
    notaAdicional: String? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Route,
                        contentDescription = titulo,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = titulo,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (calculandoRuta) {
                    Text(
                        text = "Calculando...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Distancia",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = RutaTarifaCalculator.formatearDistanciaKm(distanciaKm),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tiempo est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = RutaTarifaCalculator.formatearDuracionMinutos(duracionEstimadaMinutos),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier.weight(1.2f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Monto viaje",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = TrasladoUiRules.formatearMontoClp(montoCalculado),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val estadoCobro = if (!estadoTraslado.isNullOrBlank()) {
                TrasladoUiRules.estadoCobroViaje(estadoTraslado, estadoPago, numeroBoleta)
            } else {
                null
            }
            val fuenteLabel = RutaTarifaCalculator.etiquetaFuente(fuenteRuta)
            val pieTexto = listOfNotNull(estadoCobro, fuenteLabel).joinToString(" · ")
            if (pieTexto.isNotBlank()) {
                Text(
                    text = pieTexto,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!notaAdicional.isNullOrBlank()) {
                Text(
                    text = notaAdicional,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun BloqueRutaResumen(
    origen: String,
    destino: String,
    fechaInicio: String,
    pasajeros: String,
    modifier: Modifier = Modifier,
    fechaTermino: String = "",
    conductor: String? = null,
    vehiculo: String? = null,
    distanciaKm: Double? = null,
    duracionEstimadaMinutos: Int? = null,
    montoCalculado: BigDecimal? = null,
    estadoTraslado: String? = null,
    estadoPago: String? = null,
    numeroBoleta: String? = null,
    fuenteRuta: String? = null,
    calculandoRuta: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilaDatoIcono(
            icono = Icons.Default.TripOrigin,
            etiqueta = "Origen",
            valor = origen,
            tint = MaterialTheme.colorScheme.secondary
        )
        FilaDatoIcono(
            icono = Icons.Default.Place,
            etiqueta = "Destino",
            valor = destino,
            tint = MaterialTheme.colorScheme.primary
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

        if (fechaInicio.isNotBlank()) {
            val horarioTexto = if (fechaTermino.isNotBlank()) {
                "$fechaInicio · Est. fin: $fechaTermino"
            } else {
                fechaInicio
            }
            FilaDatoIcono(
                icono = Icons.Default.Schedule,
                etiqueta = "Horario",
                valor = horarioTexto
            )
        }

        if (pasajeros.isNotBlank()) {
            FilaDatoIcono(
                icono = Icons.Default.Groups,
                etiqueta = "Pasajeros",
                valor = pasajeros
            )
        }

        if (!conductor.isNullOrBlank()) {
            FilaDatoIcono(
                icono = Icons.Default.Person,
                etiqueta = "Conductor",
                valor = conductor
            )
        }

        if (!vehiculo.isNullOrBlank()) {
            FilaDatoIcono(
                icono = Icons.Default.DirectionsCar,
                etiqueta = "Vehículo",
                valor = vehiculo
            )
        }

        if (distanciaKm != null || duracionEstimadaMinutos != null || montoCalculado != null || calculandoRuta) {
            BloqueResumenRutaYTarifa(
                distanciaKm = distanciaKm,
                duracionEstimadaMinutos = duracionEstimadaMinutos,
                montoCalculado = montoCalculado,
                estadoTraslado = estadoTraslado,
                estadoPago = estadoPago,
                numeroBoleta = numeroBoleta,
                fuenteRuta = fuenteRuta,
                calculandoRuta = calculandoRuta
            )
        }
    }
}

@Composable
fun FormularioCancelarTrasladoInline(
    trasladoId: Long,
    cargando: Boolean,
    onConfirmar: (String, () -> Unit) -> Unit,
    onVolver: () -> Unit,
    titulo: String = "Cancelar Traslado"
) {
    var motivo by rememberSaveable(trasladoId) { mutableStateOf("") }
    var errorLocal by rememberSaveable(trasladoId) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = titulo, fontWeight = FontWeight.Bold)
        if (errorLocal.isNotBlank()) {
            Text(
                text = errorLocal,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        OutlinedTextField(
            value = motivo,
            onValueChange = {
                motivo = it
                if (errorLocal.isNotBlank()) errorLocal = ""
            },
            label = { Text("Motivo obligatorio de cancelación") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val limpio = motivo.trim()
                    if (limpio.isBlank()) {
                        errorLocal = "El motivo de cancelación es obligatorio."
                    } else {
                        errorLocal = ""
                        onConfirmar(limpio) {
                            motivo = ""
                            errorLocal = ""
                        }
                    }
                },
                enabled = !cargando && motivo.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Confirmar")
            }
            OutlinedButton(
                onClick = {
                    errorLocal = ""
                    onVolver()
                },
                enabled = !cargando,
                modifier = Modifier.weight(1f)
            ) {
                Text("Volver")
            }
        }
    }
}

@Composable
fun FormularioAsignarConductorVehiculo(
    traslado: TrasladoResponse,
    conductoresActivos: List<ConductorDto>,
    vehiculosActivos: List<VehiculoResponse>,
    cargando: Boolean,
    esReasignacion: Boolean,
    estimacionParaVehiculo: ((Long?) -> EstimacionRuta?)? = null,
    calculandoRuta: Boolean = false,
    onGuardar: (Long, Long, String?, () -> Unit) -> Unit,
    onVolver: (() -> Unit)? = null
) {
    var conductorSeleccionadoId by rememberSaveable(traslado.id, traslado.conductorId) {
        mutableStateOf(traslado.conductorId)
    }
    var vehiculoSeleccionadoId by rememberSaveable(traslado.id, traslado.vehiculoId) {
        mutableStateOf(traslado.vehiculoId)
    }
    var motivoInput by rememberSaveable(traslado.id, esReasignacion) { mutableStateOf("") }
    var errorValidacion by rememberSaveable(traslado.id, esReasignacion) { mutableStateOf("") }

    LaunchedEffect(conductoresActivos, traslado.conductorId) {
        conductorSeleccionadoId = FormHelpers.resolverIdSeleccionado(
            actual = conductorSeleccionadoId,
            idsDisponibles = conductoresActivos.map { it.usuarioId },
            preferido = traslado.conductorId
        )
    }
    LaunchedEffect(vehiculosActivos, traslado.vehiculoId) {
        vehiculoSeleccionadoId = FormHelpers.resolverIdSeleccionado(
            actual = vehiculoSeleccionadoId,
            idsDisponibles = vehiculosActivos.map { it.id },
            preferido = traslado.vehiculoId
        )
    }

    val estimacionActual = estimacionParaVehiculo?.invoke(vehiculoSeleccionadoId)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (esReasignacion) {
            Text(text = "Reasignar Conductor / Vehículo", fontWeight = FontWeight.Bold)
        }
        if (errorValidacion.isNotBlank()) {
            Text(
                text = errorValidacion,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        SelectorDropdown(
            label = if (esReasignacion) "Nuevo conductor activo" else "Conductor activo",
            items = conductoresActivos,
            selectedItem = conductoresActivos.find { it.usuarioId == conductorSeleccionadoId },
            itemLabel = { FormHelpers.etiquetaConductor(it) },
            onSelect = {
                conductorSeleccionadoId = it.usuarioId
                errorValidacion = ""
            },
            emptyText = "No hay conductores activos disponibles",
            enabled = !cargando
        )

        SelectorDropdown(
            label = if (esReasignacion) "Nuevo vehículo activo" else "Vehículo activo",
            items = vehiculosActivos,
            selectedItem = vehiculosActivos.find { it.id == vehiculoSeleccionadoId },
            itemLabel = { FormHelpers.etiquetaVehiculo(it) },
            onSelect = {
                vehiculoSeleccionadoId = it.id
                errorValidacion = ""
            },
            emptyText = "No hay vehículos activos disponibles",
            enabled = !cargando
        )

        if (estimacionActual != null || calculandoRuta) {
            BloqueResumenRutaYTarifa(
                distanciaKm = estimacionActual?.distanciaKm ?: traslado.distanciaKm,
                duracionEstimadaMinutos = estimacionActual?.duracionMinutos ?: traslado.duracionEstimadaMinutos,
                montoCalculado = estimacionActual?.montoCalculado ?: traslado.montoVigente,
                fuenteRuta = estimacionActual?.fuente?.codigo ?: traslado.fuenteRuta,
                calculandoRuta = calculandoRuta,
                titulo = "Tarifa calculada por el sistema",
                notaAdicional = "Se calcula automáticamente según ruta y tipo de vehículo (sin monto manual)."
            )
        }

        OutlinedTextField(
            value = motivoInput,
            onValueChange = { motivoInput = it },
            label = {
                Text(
                    if (esReasignacion) "Motivo de reasignación (opcional)"
                    else "Motivo de asignación (opcional)"
                )
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val cId = conductorSeleccionadoId
                    val vId = vehiculoSeleccionadoId
                    if (cId == null || vId == null) {
                        errorValidacion = "Selecciona un conductor activo y un vehículo activo."
                    } else {
                        errorValidacion = ""
                        onGuardar(cId, vId, motivoInput.trim().ifBlank { null }) {
                            motivoInput = ""
                        }
                    }
                },
                enabled = !cargando && conductoresActivos.isNotEmpty() && vehiculosActivos.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (esReasignacion) "Guardar" else "Asignar")
            }

            if (onVolver != null) {
                OutlinedButton(
                    onClick = onVolver,
                    enabled = !cargando,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Volver")
                }
            }
        }
    }
}

@Composable
fun FormularioEditarRutaTraslado(
    traslado: TrasladoResponse,
    comunas: List<ComunaDto>,
    cargando: Boolean,
    cargandoComunas: Boolean = false,
    errorComunas: String? = null,
    onReintentarComunas: () -> Unit = {},
    onEstimarRuta: (suspend (
        origenDir: String,
        origenComuna: String?,
        latOrig: Double?,
        lngOrig: Double?,
        destinoDir: String,
        destinoComuna: String?,
        latDest: Double?,
        lngDest: Double?
    ) -> EstimacionRuta)? = null,
    onGuardar: (UbicacionRequestDto, UbicacionRequestDto, String, String, String?, String?, EstimacionRuta?) -> Unit,
    onVolver: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val claveEstado = remember(
        traslado.id,
        traslado.origen?.comunaId,
        traslado.origen?.direccion,
        traslado.destino?.comunaId,
        traslado.destino?.direccion,
        traslado.fechaHoraViaje,
        traslado.fechaHoraTerminoEstimado,
        traslado.numeroVuelo
    ) {
        listOf(
            traslado.id,
            traslado.origen?.comunaId,
            traslado.origen?.direccion,
            traslado.destino?.comunaId,
            traslado.destino?.direccion,
            traslado.fechaHoraViaje,
            traslado.fechaHoraTerminoEstimado,
            traslado.numeroVuelo
        ).joinToString("|")
    }

    val parsedInicial = remember(claveEstado) {
        FormHelpers.parsearFechaHoraLocal(traslado.fechaHoraViaje)
    }
    val duracionInicial = remember(claveEstado) {
        traslado.duracionEstimadaMinutos?.toLong()
            ?: FormHelpers.calcularDuracionMinutos(traslado.fechaHoraViaje, traslado.fechaHoraTerminoEstimado, 60L)
    }

    var comunaOrigenTexto by rememberSaveable(claveEstado) {
        mutableStateOf(
            comunas.find { it.idComuna == traslado.origen?.comunaId }?.nombreComuna.orEmpty()
        )
    }
    var comunaOrigenIdSeleccionada by rememberSaveable(claveEstado) {
        mutableStateOf(traslado.origen?.comunaId)
    }
    var comunaOrigenEditada by rememberSaveable(claveEstado) { mutableStateOf(false) }
    var nuevoOrigen by rememberSaveable(claveEstado) { mutableStateOf(traslado.origen?.direccionSegura.orEmpty()) }

    var comunaDestinoTexto by rememberSaveable(claveEstado) {
        mutableStateOf(
            comunas.find { it.idComuna == traslado.destino?.comunaId }?.nombreComuna.orEmpty()
        )
    }
    var comunaDestinoIdSeleccionada by rememberSaveable(claveEstado) {
        mutableStateOf(traslado.destino?.comunaId)
    }
    var comunaDestinoEditada by rememberSaveable(claveEstado) { mutableStateOf(false) }
    var nuevoDestino by rememberSaveable(claveEstado) { mutableStateOf(traslado.destino?.direccionSegura.orEmpty()) }

    var fechaSeleccionada by remember(claveEstado) { mutableStateOf(parsedInicial?.first ?: LocalDate.now()) }
    var horaSeleccionada by remember(claveEstado) { mutableStateOf(parsedInicial?.second ?: LocalTime.of(9, 0)) }
    var duracionMinutos by rememberSaveable(claveEstado) { mutableStateOf(duracionInicial.toString()) }
    var duracionEditadaManual by rememberSaveable(claveEstado) { mutableStateOf(false) }
    var numeroVuelo by rememberSaveable(claveEstado) { mutableStateOf(traslado.numeroVuelo.orEmpty()) }
    var motivoEdicion by rememberSaveable(claveEstado) { mutableStateOf("") }
    var errorLocal by rememberSaveable(claveEstado) { mutableStateOf("") }
    var estimacionEditada by remember(claveEstado) { mutableStateOf<EstimacionRuta?>(null) }
    var calculandoRuta by remember(claveEstado) { mutableStateOf(false) }

    LaunchedEffect(comunas, claveEstado) {
        if (!comunaOrigenEditada && comunaOrigenTexto.isBlank()) {
            comunas.find { it.idComuna == traslado.origen?.comunaId }?.let {
                comunaOrigenTexto = FormHelpers.normalizarTextoCatalogo(it.nombreComuna)
                comunaOrigenIdSeleccionada = it.idComuna
            }
        }
        if (!comunaDestinoEditada && comunaDestinoTexto.isBlank()) {
            comunas.find { it.idComuna == traslado.destino?.comunaId }?.let {
                comunaDestinoTexto = FormHelpers.normalizarTextoCatalogo(it.nombreComuna)
                comunaDestinoIdSeleccionada = it.idComuna
            }
        }
    }

    val origenCambio = nuevoOrigen.trim() != traslado.origen?.direccionSegura.orEmpty().trim() ||
        comunaOrigenEditada
    val destinoCambio = nuevoDestino.trim() != traslado.destino?.direccionSegura.orEmpty().trim() ||
        comunaDestinoEditada

    LaunchedEffect(
        nuevoOrigen,
        comunaOrigenTexto,
        nuevoDestino,
        comunaDestinoTexto,
        onEstimarRuta
    ) {
        if (onEstimarRuta == null) return@LaunchedEffect
        val origDir = nuevoOrigen.trim()
        val destDir = nuevoDestino.trim()
        if (origDir.length < 4 || destDir.length < 4) return@LaunchedEffect
        delay(650.milliseconds)
        calculandoRuta = true
        try {
            val origComuna = FormHelpers.normalizarTextoCatalogo(comunaOrigenTexto).ifBlank {
                comunas.find { it.idComuna == traslado.origen?.comunaId }?.nombreComuna
            }
            val destComuna = FormHelpers.normalizarTextoCatalogo(comunaDestinoTexto).ifBlank {
                comunas.find { it.idComuna == traslado.destino?.comunaId }?.nombreComuna
            }
            val res = onEstimarRuta(
                origDir,
                origComuna,
                if (origenCambio) null else traslado.origen?.latitud,
                if (origenCambio) null else traslado.origen?.longitud,
                destDir,
                destComuna,
                if (destinoCambio) null else traslado.destino?.latitud,
                if (destinoCambio) null else traslado.destino?.longitud
            )
            estimacionEditada = res
            if (!duracionEditadaManual) {
                duracionMinutos = res.duracionMinutos.toString()
            }
        } finally {
            calculandoRuta = false
        }
    }

    val sugerenciasOrigen = remember(comunas, comunaOrigenTexto) {
        FormHelpers.sugerenciasComunas(comunas, comunaOrigenTexto)
    }
    val sugerenciasDestino = remember(comunas, comunaDestinoTexto) {
        FormHelpers.sugerenciasComunas(comunas, comunaDestinoTexto)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Editar Ruta / Horario", fontWeight = FontWeight.Bold)

        if (errorLocal.isNotBlank()) {
            Text(
                text = errorLocal,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        EstadoSugerenciasComunas(
            comunasVacias = comunas.isEmpty(),
            cargandoComunas = cargandoComunas,
            errorComunas = errorComunas,
            habilitarReintento = !cargando,
            onReintentar = onReintentarComunas
        )

        CampoTextoConSugerencias(
            label = "Comuna Origen",
            value = comunaOrigenTexto,
            onValueChange = { nuevo ->
                comunaOrigenTexto = nuevo
                comunaOrigenEditada = true
                comunaOrigenIdSeleccionada = null
                duracionEditadaManual = false
            },
            suggestions = sugerenciasOrigen,
            suggestionLabel = { FormHelpers.etiquetaComuna(it) },
            onSelectSuggestion = { comuna ->
                comunaOrigenTexto = FormHelpers.normalizarTextoCatalogo(comuna.nombreComuna)
                comunaOrigenEditada = true
                comunaOrigenIdSeleccionada = comuna.idComuna
                duracionEditadaManual = false
            },
            placeholder = if (!comunaOrigenEditada && traslado.origen?.comunaId != null && comunaOrigenTexto.isBlank()) {
                "Comuna actual (#${traslado.origen.comunaId}) · escribe para cambiar"
            } else {
                "Ej.: Providencia, Las Condes"
            },
            maxLength = FormHelpers.MAX_COMUNA_LENGTH,
            enabled = !cargando
        )

        OutlinedTextField(
            value = nuevoOrigen,
            onValueChange = {
                nuevoOrigen = it
                duracionEditadaManual = false
            },
            label = { Text("Dirección Origen") },
            modifier = Modifier.fillMaxWidth()
        )

        CampoTextoConSugerencias(
            label = "Comuna Destino",
            value = comunaDestinoTexto,
            onValueChange = { nuevo ->
                comunaDestinoTexto = nuevo
                comunaDestinoEditada = true
                comunaDestinoIdSeleccionada = null
                duracionEditadaManual = false
            },
            suggestions = sugerenciasDestino,
            suggestionLabel = { FormHelpers.etiquetaComuna(it) },
            onSelectSuggestion = { comuna ->
                comunaDestinoTexto = FormHelpers.normalizarTextoCatalogo(comuna.nombreComuna)
                comunaDestinoEditada = true
                comunaDestinoIdSeleccionada = comuna.idComuna
                duracionEditadaManual = false
            },
            placeholder = if (!comunaDestinoEditada && traslado.destino?.comunaId != null && comunaDestinoTexto.isBlank()) {
                "Comuna actual (#${traslado.destino.comunaId}) · escribe para cambiar"
            } else {
                "Ej.: Pudahuel, Santiago"
            },
            maxLength = FormHelpers.MAX_COMUNA_LENGTH,
            enabled = !cargando
        )

        OutlinedTextField(
            value = nuevoDestino,
            onValueChange = {
                nuevoDestino = it
                duracionEditadaManual = false
            },
            label = { Text("Dirección Destino") },
            modifier = Modifier.fillMaxWidth()
        )

        if (onEstimarRuta != null) {
            BloqueResumenRutaYTarifa(
                distanciaKm = estimacionEditada?.distanciaKm ?: traslado.distanciaKm,
                duracionEstimadaMinutos = estimacionEditada?.duracionMinutos ?: traslado.duracionEstimadaMinutos,
                montoCalculado = estimacionEditada?.montoCalculado ?: traslado.montoVigente,
                fuenteRuta = estimacionEditada?.fuente?.codigo ?: traslado.fuenteRuta,
                calculandoRuta = calculandoRuta,
                titulo = "Nueva estimación de ruta y tarifa"
            )
            OutlinedButton(
                onClick = {
                    val origDir = nuevoOrigen.trim()
                    val destDir = nuevoDestino.trim()
                    if (origDir.isNotBlank() && destDir.isNotBlank()) {
                        scope.launch {
                            calculandoRuta = true
                            try {
                                val origComuna = FormHelpers.normalizarTextoCatalogo(comunaOrigenTexto).ifBlank {
                                    comunas.find { it.idComuna == traslado.origen?.comunaId }?.nombreComuna
                                }
                                val destComuna = FormHelpers.normalizarTextoCatalogo(comunaDestinoTexto).ifBlank {
                                    comunas.find { it.idComuna == traslado.destino?.comunaId }?.nombreComuna
                                }
                                val res = onEstimarRuta(
                                    origDir,
                                    origComuna,
                                    if (origenCambio) null else traslado.origen?.latitud,
                                    if (origenCambio) null else traslado.origen?.longitud,
                                    destDir,
                                    destComuna,
                                    if (destinoCambio) null else traslado.destino?.latitud,
                                    if (destinoCambio) null else traslado.destino?.longitud
                                )
                                estimacionEditada = res
                                duracionMinutos = res.duracionMinutos.toString()
                                duracionEditadaManual = false
                            } finally {
                                calculandoRuta = false
                            }
                        }
                    }
                },
                enabled = !cargando && !calculandoRuta && nuevoOrigen.isNotBlank() && nuevoDestino.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (calculandoRuta) "Calculando ruta..." else "Recalcular distancia, tiempo y tarifa")
            }
        }

        val fechaHoraSinCambios = remember(claveEstado, fechaSeleccionada, horaSeleccionada) {
            parsedInicial != null &&
                fechaSeleccionada == parsedInicial.first &&
                horaSeleccionada == parsedInicial.second
        }
        val errorFechaHora = if (fechaHoraSinCambios) null else FormHelpers.validarFechaHoraFutura(fechaSeleccionada, horaSeleccionada)

        SelectorFechaHoraRow(
            fechaSeleccionada = fechaSeleccionada,
            horaSeleccionada = horaSeleccionada,
            onFechaChange = { fechaSeleccionada = it },
            onHoraChange = { horaSeleccionada = it },
            enabled = !cargando,
            errorTexto = errorFechaHora,
            mostrarErrorAutomatico = !fechaHoraSinCambios
        )

        OutlinedTextField(
            value = duracionMinutos,
            onValueChange = {
                duracionMinutos = it.filter { ch -> ch.isDigit() }
                duracionEditadaManual = true
            },
            label = { Text("Duración estimada (minutos)") },
            supportingText = {
                Text("Se completa automáticamente al calcular la ruta; puedes ajustar holgura si aplica.")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = numeroVuelo,
            onValueChange = { numeroVuelo = it.take(FormHelpers.MAX_NUMERO_VUELO_LENGTH) },
            label = { Text("Número de vuelo (opcional)") },
            supportingText = {
                Text("Déjalo vacío para limpiar el número de vuelo.")
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = motivoEdicion,
            onValueChange = { motivoEdicion = it },
            label = { Text("Motivo de edición (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val comunaOrigNorm = FormHelpers.normalizarTextoCatalogo(comunaOrigenTexto)
                    val comunaDestNorm = FormHelpers.normalizarTextoCatalogo(comunaDestinoTexto)
                    val idOrigActual = traslado.origen?.comunaId
                    val idDestActual = traslado.destino?.comunaId
                    val mantenerOrigId = !comunaOrigenEditada && comunaOrigNorm.isBlank() && idOrigActual != null
                    val mantenerDestId = !comunaDestinoEditada && comunaDestNorm.isBlank() && idDestActual != null
                    val minutos = duracionMinutos.trim().toLongOrNull() ?: 0L
                    val errorFechaHoraGuardar = if (fechaHoraSinCambios) null else FormHelpers.validarFechaHoraFutura(fechaSeleccionada, horaSeleccionada)
                    val rangoIso = FormHelpers.construirRangoIsoConOffset(
                        fecha = fechaSeleccionada,
                        hora = horaSeleccionada,
                        duracionMinutos = minutos
                    )
                    when {
                        comunaOrigNorm.isBlank() && !mantenerOrigId ->
                            errorLocal = "Ingresa o selecciona la comuna de origen."
                        comunaOrigNorm.length > FormHelpers.MAX_COMUNA_LENGTH ->
                            errorLocal = "La comuna de origen no puede superar ${FormHelpers.MAX_COMUNA_LENGTH} caracteres."
                        comunaDestNorm.isBlank() && !mantenerDestId ->
                            errorLocal = "Ingresa o selecciona la comuna de destino."
                        comunaDestNorm.length > FormHelpers.MAX_COMUNA_LENGTH ->
                            errorLocal = "La comuna de destino no puede superar ${FormHelpers.MAX_COMUNA_LENGTH} caracteres."
                        nuevoOrigen.isBlank() || nuevoDestino.isBlank() ->
                            errorLocal = "Completa las direcciones de origen y destino."
                        errorFechaHoraGuardar != null ->
                            errorLocal = errorFechaHoraGuardar
                        rangoIso == null ->
                            errorLocal = "La duración debe ser mayor a 0 minutos."
                        else -> {
                            errorLocal = ""
                            val latOrig = estimacionEditada?.origenCoords?.latitud
                                ?: if (!origenCambio) traslado.origen?.latitud else null
                            val lngOrig = estimacionEditada?.origenCoords?.longitud
                                ?: if (!origenCambio) traslado.origen?.longitud else null
                            val latDest = estimacionEditada?.destinoCoords?.latitud
                                ?: if (!destinoCambio) traslado.destino?.latitud else null
                            val lngDest = estimacionEditada?.destinoCoords?.longitud
                                ?: if (!destinoCambio) traslado.destino?.longitud else null
                            val origenReq = if (mantenerOrigId) {
                                UbicacionRequestDto(
                                    comunaId = idOrigActual,
                                    direccion = nuevoOrigen.trim(),
                                    latitud = latOrig,
                                    longitud = lngOrig
                                )
                            } else {
                                FormHelpers.construirUbicacionRequest(
                                    comunaTexto = comunaOrigNorm,
                                    comunasDisponibles = comunas,
                                    direccion = nuevoOrigen.trim(),
                                    latitud = latOrig,
                                    longitud = lngOrig,
                                    comunaIdPreferida = comunaOrigenIdSeleccionada
                                )
                            }
                            val destinoReq = if (mantenerDestId) {
                                UbicacionRequestDto(
                                    comunaId = idDestActual,
                                    direccion = nuevoDestino.trim(),
                                    latitud = latDest,
                                    longitud = lngDest
                                )
                            } else {
                                FormHelpers.construirUbicacionRequest(
                                    comunaTexto = comunaDestNorm,
                                    comunasDisponibles = comunas,
                                    direccion = nuevoDestino.trim(),
                                    latitud = latDest,
                                    longitud = lngDest,
                                    comunaIdPreferida = comunaDestinoIdSeleccionada
                                )
                            }
                            onGuardar(
                                origenReq,
                                destinoReq,
                                rangoIso.first,
                                rangoIso.second,
                                FormHelpers.sanitizarNumeroVuelo(numeroVuelo),
                                motivoEdicion.trim().ifBlank { null },
                                estimacionEditada
                            )
                        }
                    }
                },
                enabled = !cargando,
                modifier = Modifier.weight(1f)
            ) {
                Text("Guardar Ruta")
            }

            OutlinedButton(
                onClick = onVolver,
                enabled = !cargando,
                modifier = Modifier.weight(1f)
            ) {
                Text("Volver")
            }
        }
    }
}

@Composable
fun ItemHistorialTimeline(
    item: HistorialTrasladoDto,
    esUltimo: Boolean,
    descripcionUsuario: (Long?) -> String,
    descripcionConductor: (Long?) -> String,
    descripcionVehiculo: (Long?) -> String,
    modifier: Modifier = Modifier
) {
    val colores = coloresParaEstado(item.estado)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colores.texto)
            )
            if (!esUltimo) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
                )
            }
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (esUltimo) 0.dp else 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = TrasladoUiRules.etiquetaTipoHistorial(item.tipo),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!item.estado.isNullOrBlank()) {
                        EstadoTrasladoBadge(estado = item.estado)
                    }
                }

                if (!item.fechaHora.isNullOrBlank()) {
                    Text(
                        text = FormHelpers.formatearFechaHoraLocal(item.fechaHora),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (item.usuarioId != null) {
                    Text(
                        text = "Registrado por: ${descripcionUsuario(item.usuarioId)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (item.conductorAnteriorId != null || item.conductorNuevoId != null) {
                    val ant = item.conductorAnteriorId?.let(descripcionConductor) ?: "Sin asignar"
                    val nue = item.conductorNuevoId?.let(descripcionConductor) ?: "Sin asignar"
                    Text(
                        text = "Conductor: $ant → $nue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (item.vehiculoAnteriorId != null || item.vehiculoNuevoId != null) {
                    val ant = item.vehiculoAnteriorId?.let(descripcionVehiculo) ?: "Sin asignar"
                    val nue = item.vehiculoNuevoId?.let(descripcionVehiculo) ?: "Sin asignar"
                    Text(
                        text = "Vehículo: $ant → $nue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!item.motivo.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Motivo: ${item.motivo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
