package com.example.proyectobelmonte1.view

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun DetalleViajeScreen(
    viajeId: Long,
    viajeViewModel: ViajeViewModel = viewModel(),
    navController: NavController? = null,
    onVolver: () -> Unit = { navController?.popBackStack() }
) {
    val context = LocalContext.current
    var mensajePrecision by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viajeId) {
        viajeViewModel.cargarDetalle(viajeId)
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
        }
    }

    val traslado = viajeViewModel.trasladoDetalle?.takeIf { it.id == viajeId }
        ?: viajeViewModel.traslados.find { it.id == viajeId }
    val viajeLocal = viajeViewModel.viajesLocales.find { it.id == viajeId }

    val origenDireccionRaw = traslado?.origen?.direccionSegura ?: viajeLocal?.origen ?: "Origen desconocido"
    val destinoDireccionRaw = traslado?.destino?.direccionSegura ?: viajeLocal?.destino ?: "Destino desconocido"
    val origenDisplay = if (traslado != null) {
        viajeViewModel.direccionConComuna(traslado.origen?.direccionSegura, traslado.origen?.comunaId)
    } else {
        origenDireccionRaw
    }
    val destinoDisplay = if (traslado != null) {
        viajeViewModel.direccionConComuna(traslado.destino?.direccionSegura, traslado.destino?.comunaId)
    } else {
        destinoDireccionRaw
    }

    val latOrigen = traslado?.origen?.latitud ?: viajeLocal?.latitudOrigen
    val lngOrigen = traslado?.origen?.longitud ?: viajeLocal?.longitudOrigen
    val latDestino = traslado?.destino?.latitud ?: viajeLocal?.latitudDestino
    val lngDestino = traslado?.destino?.longitud ?: viajeLocal?.longitudDestino
    val pasajero = traslado?.let { viajeViewModel.descripcionPasajeros(it.pasajeroIds) }
        ?: viajeLocal?.pasajero
        ?: ""
    val fechaInicio = traslado?.fechaHoraViaje?.let { FormHelpers.formatearFechaHoraLocal(it) }
        ?: viajeLocal?.let { "${it.fecha} ${it.hora}".trim() }
        ?: ""
    val fechaTermino = traslado?.fechaHoraTerminoEstimado?.let { FormHelpers.formatearFechaHoraLocal(it) }
        ?: ""
    val estado = traslado?.estadoSeguro ?: viajeLocal?.estado?.name ?: "PENDIENTE"
    val conductor = traslado?.conductorId?.let { viajeViewModel.descripcionConductor(it) }
        ?: viajeLocal?.conductorId?.let { viajeViewModel.descripcionConductor(it) }
        ?: viajeLocal?.conductor
        ?: "Sin asignar"
    val vehiculo = traslado?.vehiculoId?.let { viajeViewModel.descripcionVehiculo(it) }
        ?: viajeLocal?.vehiculoId?.let { viajeViewModel.descripcionVehiculo(it) }
        ?: "Sin asignar"
    val vuelo = traslado?.numeroVuelo ?: viajeLocal?.numeroVuelo

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "BELMONTE",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Detalle del Traslado #$viajeId",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "Pasajeros: $pasajero", fontWeight = FontWeight.SemiBold)
                    Text(text = "Origen: $origenDisplay")
                    Text(text = "Destino: $destinoDisplay")
                    if (fechaInicio.isNotBlank()) Text(text = "Inicio: $fechaInicio")
                    if (fechaTermino.isNotBlank()) Text(text = "Término est.: $fechaTermino")
                    if (!vuelo.isNullOrBlank()) Text(text = "Vuelo: $vuelo")
                    Text(text = "Conductor: $conductor")
                    Text(text = "Vehículo: $vehiculo")
                    Text(
                        text = "Estado actual: $estado",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    if (mensajePrecision.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = mensajePrecision,
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                abrirNavegacion(context, origenDireccionRaw, latOrigen, lngOrigen) { msg ->
                                    mensajePrecision = msg
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ir a Origen")
                        }

                        Button(
                            onClick = {
                                abrirNavegacion(context, destinoDireccionRaw, latDestino, lngDestino) { msg ->
                                    mensajePrecision = msg
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ir a Destino")
                        }
                    }

                    if (navController != null) {
                        OutlinedButton(
                            onClick = {
                                navController.navigate("${Routes.CONDUCTOR_QR}/$viajeId")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Código QR del Viaje")
                        }
                    }
                }
            }

            Text(
                text = "Historial del Traslado",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (viajeViewModel.cargando) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else if (viajeViewModel.historial.isEmpty()) {
                Text(
                    text = "No se registraron cambios de historial aún.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                viajeViewModel.historial.forEach { h ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${h.tipo ?: "ESTADO"} · ${h.estado.orEmpty()}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!h.fechaHora.isNullOrBlank()) {
                                Text(
                                    text = "Fecha: ${FormHelpers.formatearFechaHoraLocal(h.fechaHora)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (h.usuarioId != null) {
                                Text(
                                    text = "Registrado por: ${viajeViewModel.descripcionUsuario(h.usuarioId)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (h.conductorAnteriorId != null || h.conductorNuevoId != null) {
                                val ant = h.conductorAnteriorId?.let { viajeViewModel.descripcionConductor(it) } ?: "-"
                                val nue = h.conductorNuevoId?.let { viajeViewModel.descripcionConductor(it) } ?: "-"
                                Text(
                                    text = "Conductor: $ant → $nue",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (h.vehiculoAnteriorId != null || h.vehiculoNuevoId != null) {
                                val ant = h.vehiculoAnteriorId?.let { viajeViewModel.descripcionVehiculo(it) } ?: "-"
                                val nue = h.vehiculoNuevoId?.let { viajeViewModel.descripcionVehiculo(it) } ?: "-"
                                Text(
                                    text = "Vehículo: $ant → $nue",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!h.motivo.isNullOrBlank()) {
                                Text(text = "Motivo: ${h.motivo}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onVolver,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver")
            }
        }
    }
}

private fun abrirNavegacion(
    context: Context,
    direccion: String,
    latitud: Double?,
    longitud: Double?,
    onAvisoPrecision: (String) -> Unit
) {
    val tieneCoordenadas = latitud != null && longitud != null

    if (!tieneCoordenadas) {
        onAvisoPrecision("Navegando por dirección, la ubicación exacta puede variar.")
    } else {
        onAvisoPrecision("")
    }

    val destinoQuery = if (tieneCoordenadas) {
        "$latitud,$longitud"
    } else {
        Uri.encode(direccion)
    }

    val uriWaze = Uri.parse("https://waze.com/ul?q=$destinoQuery&navigate=yes")
    val intentWaze = Intent(Intent.ACTION_VIEW, uriWaze).apply {
        setPackage("com.waze")
    }

    try {
        context.startActivity(intentWaze)
    } catch (_: ActivityNotFoundException) {
        try {
            val uriMaps = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destinoQuery&travelmode=driving")
            val intentMaps = Intent(Intent.ACTION_VIEW, uriMaps)
            context.startActivity(intentMaps)
        } catch (_: ActivityNotFoundException) {
            onAvisoPrecision("No se encontró ninguna aplicación de mapas instalada (Waze o Google Maps).")
        }
    }
}
