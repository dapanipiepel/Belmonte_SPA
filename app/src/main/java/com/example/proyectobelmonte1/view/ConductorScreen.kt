package com.example.proyectobelmonte1.view

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.SesionesActivasDialog
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun ConductorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    onAbrirDetalle: (Long) -> Unit = { id -> navController.navigate("${Routes.DETALLE_VIAJE}/$id") }
) {
    var mostrarSesiones by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos()
        viajeViewModel.cargarComunas()
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
        }
    }

    val remotosAsignados = viajeViewModel.traslados.filter {
        it.estadoSeguro == "ASIGNADO" || it.estadoSeguro == "EN_CURSO" || it.estadoSeguro == "FINALIZADO"
    }

    val localesAsignados = viajeViewModel.viajesLocales.filter {
        it.estado == EstadoViaje.ASIGNADO || it.estado == EstadoViaje.EN_CURSO || it.estado == EstadoViaje.FINALIZADO
    }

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
                text = "Panel del Conductor",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { mostrarSesiones = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sesiones")
                }

                Button(
                    onClick = {
                        viajeViewModel.limpiarEstado()
                        authViewModel.cerrarSesion {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cerrar sesión")
                }
            }

            if (viajeViewModel.mensaje.isNotBlank()) {
                Text(
                    text = viajeViewModel.mensaje,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Tus viajes asignados",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (remotosAsignados.isEmpty() && localesAsignados.isEmpty()) {
                Text(
                    text = "No tienes viajes asignados de momento.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (remotosAsignados.isNotEmpty()) {
                remotosAsignados.forEach { t ->
                    TarjetaViajeConductor(
                        pasajero = viajeViewModel.descripcionPasajeros(t.pasajeroIds),
                        origen = viajeViewModel.direccionConComuna(t.origen?.direccionSegura, t.origen?.comunaId),
                        latOrigen = t.origen?.latitud,
                        lngOrigen = t.origen?.longitud,
                        destino = viajeViewModel.direccionConComuna(t.destino?.direccionSegura, t.destino?.comunaId),
                        latDestino = t.destino?.latitud,
                        lngDestino = t.destino?.longitud,
                        fechaHora = FormHelpers.formatearFechaHoraLocal(t.fechaHoraViaje),
                        vehiculo = viajeViewModel.descripcionVehiculo(t.vehiculoId),
                        estado = t.estadoSeguro,
                        numeroVuelo = t.numeroVuelo,
                        onCambiarEstado = { nuevoEstado, motivo ->
                            viajeViewModel.cambiarEstado(t.id, nuevoEstado, motivo)
                        },
                        onCancelar = { motivo ->
                            viajeViewModel.cancelarTraslado(t.id, motivo)
                        },
                        onVerDetalle = {
                            onAbrirDetalle(t.id)
                        },
                        onVerQR = {
                            navController.navigate("${Routes.CONDUCTOR_QR}/${t.id}")
                        }
                    )
                }
            } else {
                localesAsignados.forEach { v ->
                    TarjetaViajeConductor(
                        pasajero = v.pasajero,
                        origen = v.origen,
                        latOrigen = v.latitudOrigen,
                        lngOrigen = v.longitudOrigen,
                        destino = v.destino,
                        latDestino = v.latitudDestino,
                        lngDestino = v.longitudDestino,
                        fechaHora = "${v.fecha} ${v.hora}".trim(),
                        vehiculo = viajeViewModel.descripcionVehiculo(v.vehiculoId),
                        estado = v.estado.name,
                        numeroVuelo = v.numeroVuelo,
                        onCambiarEstado = { nuevoEstado, motivo ->
                            viajeViewModel.cambiarEstado(v.id, nuevoEstado, motivo)
                        },
                        onCancelar = { motivo ->
                            viajeViewModel.cancelarTraslado(v.id, motivo)
                        },
                        onVerDetalle = {
                            onAbrirDetalle(v.id)
                        },
                        onVerQR = {
                            navController.navigate("${Routes.CONDUCTOR_QR}/${v.id}")
                        }
                    )
                }
            }
        }
    }

    if (mostrarSesiones) {
        SesionesActivasDialog(
            authViewModel = authViewModel,
            onDismiss = { mostrarSesiones = false },
            onSesionActualRevocada = {
                mostrarSesiones = false
                viajeViewModel.limpiarEstado()
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        )
    }
}

@Composable
private fun TarjetaViajeConductor(
    pasajero: String,
    origen: String,
    latOrigen: Double?,
    lngOrigen: Double?,
    destino: String,
    latDestino: Double?,
    lngDestino: Double?,
    fechaHora: String,
    vehiculo: String,
    estado: String,
    numeroVuelo: String?,
    onCambiarEstado: (EstadoViaje, String?) -> Unit,
    onCancelar: (String) -> Unit,
    onVerDetalle: () -> Unit,
    onVerQR: () -> Unit
) {
    val context = LocalContext.current
    var motivoCancelacion by rememberSaveable { mutableStateOf("") }
    var mostrandoCancelacion by rememberSaveable { mutableStateOf(false) }
    var avisoPrecision by rememberSaveable { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "$origen → $destino", fontWeight = FontWeight.Bold)
            Text(text = "Pasajeros: $pasajero")
            if (fechaHora.isNotBlank()) Text(text = "Inicio: $fechaHora")
            Text(text = "Vehículo: $vehiculo")
            if (!numeroVuelo.isNullOrBlank()) Text(text = "Vuelo: $numeroVuelo")
            Text(text = "Estado: $estado", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            if (avisoPrecision.isNotBlank()) {
                Text(text = avisoPrecision, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }

            val lat = if (estado == "ASIGNADO") latOrigen else latDestino
            val lng = if (estado == "ASIGNADO") lngOrigen else lngDestino
            val dir = if (estado == "ASIGNADO") origen else destino
            val labelNav = if (estado == "ASIGNADO") "Navegar al Recojo" else "Navegar al Destino"

            if (estado != "FINALIZADO" && estado != "CANCELADO") {
                Button(
                    onClick = {
                        abrirRutaNavegacion(context, dir, lat, lng) { aviso ->
                            avisoPrecision = aviso
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(labelNav)
                }
            }

            if (estado == "ASIGNADO") {
                Button(
                    onClick = { onCambiarEstado(EstadoViaje.EN_CURSO, null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Iniciar Viaje (EN_CURSO)")
                }
            } else if (estado == "EN_CURSO") {
                Button(
                    onClick = { onCambiarEstado(EstadoViaje.FINALIZADO, null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Finalizar Viaje (FINALIZADO)")
                }
            }

            if (estado != "FINALIZADO" && estado != "CANCELADO") {
                if (!mostrandoCancelacion) {
                    OutlinedButton(
                        onClick = { mostrandoCancelacion = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar Viaje (Motivo Obligatorio)")
                    }
                } else {
                    OutlinedTextField(
                        value = motivoCancelacion,
                        onValueChange = { motivoCancelacion = it },
                        label = { Text("Motivo obligatorio de cancelación") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (motivoCancelacion.isNotBlank()) {
                                    onCancelar(motivoCancelacion.trim())
                                    mostrandoCancelacion = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = motivoCancelacion.isNotBlank()
                        ) {
                            Text("Confirmar Cancelación")
                        }

                        OutlinedButton(
                            onClick = { mostrandoCancelacion = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Volver")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onVerDetalle,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Timeline")
                }

                OutlinedButton(
                    onClick = onVerQR,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Código QR")
                }
            }
        }
    }
}

private fun abrirRutaNavegacion(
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

    val uriWaze = Uri.parse("https://waze.com/ul?q=$query&navigate=yes")
    val intentWaze = Intent(Intent.ACTION_VIEW, uriWaze).apply { setPackage("com.waze") }

    try {
        context.startActivity(intentWaze)
    } catch (_: ActivityNotFoundException) {
        try {
            val uriMaps = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$query&travelmode=driving")
            context.startActivity(Intent(Intent.ACTION_VIEW, uriMaps))
        } catch (_: ActivityNotFoundException) {
            onAviso("No se encontró ninguna aplicación de mapas instalada (Waze o Google Maps).")
        }
    }
}
