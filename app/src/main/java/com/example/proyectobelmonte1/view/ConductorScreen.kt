package com.example.proyectobelmonte1.view

<<<<<<< HEAD
import android.content.Intent
import android.net.Uri
=======
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
<<<<<<< HEAD
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
=======
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.model.EstadoViaje
<<<<<<< HEAD
import com.example.proyectobelmonte1.model.Viaje
=======
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.LoginViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
<<<<<<< HEAD
fun ConductorScreen(
    viajeViewModel: ViajeViewModel = viewModel(),
    navController: NavController,
    onAbrirDetalle: (Long) -> Unit,
    loginViewModel: LoginViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val viajesOrdenados = viajeViewModel.ordenarCronologicamente(viajeViewModel.viajes)
    val viajesAsignados = viajesOrdenados.filter { it.estado == EstadoViaje.ASIGNADO }
    val viajesEnCurso = viajesOrdenados.filter { it.estado == EstadoViaje.EN_CURSO }
    val viajesFinalizados = viajesOrdenados.filter { it.estado == EstadoViaje.FINALIZADO }
=======
fun ConductorScreen(navController: NavController) {
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)

    ObservarNotificaciones(viajeViewModel, snackbarHostState)

<<<<<<< HEAD
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                text = "Panel del conductor",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Consulta y gestiona los viajes asignados.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = { navController.navigate(Routes.CONDUCTOR_QR) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mostrar Mi Código QR",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = {
                    loginViewModel.cerrarSesion {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.CONDUCTOR) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
=======
    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos()
    }

    // Filtrar viajes asignados al conductor (remotos o desde Room offline)
    val remotosAsignados = viajeViewModel.traslados.filter {
        it.estado == "ASIGNADO" || it.estado == "EN_CURSO" || it.estado == "FINALIZADO"
    }

    val localesAsignados = viajeViewModel.viajesLocales.filter {
        it.estado == EstadoViaje.ASIGNADO || it.estado == EstadoViaje.EN_CURSO || it.estado == EstadoViaje.FINALIZADO
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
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

        Button(
            onClick = {
                loginViewModel.cerrarSesion {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.CONDUCTOR) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cerrar sesión")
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
                    id = t.id,
                    pasajero = t.pasajero,
                    origen = t.origen.direccion,
                    latOrigen = t.origen.latitud,
                    lngOrigen = t.origen.longitud,
                    destino = t.destino.direccion,
                    latDestino = t.destino.latitud,
                    lngDestino = t.destino.longitud,
                    estado = t.estado,
                    numeroVuelo = t.numeroVuelo,
                    onCambiarEstado = { nuevoEstado, motivo ->
                        viajeViewModel.cambiarEstado(t.id, nuevoEstado, motivo)
                    },
                    onCancelar = { motivo ->
                        viajeViewModel.cancelarTraslado(t.id, motivo)
                    },
                    onVerDetalle = {
                        navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}")
                    },
                    onVerQR = {
                        navController.navigate("${Routes.CONDUCTOR_QR}/${t.id}")
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cerrar sesión")
            }
<<<<<<< HEAD

            Spacer(modifier = Modifier.height(8.dp))

            SeccionViajes(
                titulo = "Viajes asignados (${viajesAsignados.size})",
                mensajeVacio = "No hay viajes pendientes de iniciar.",
                viajes = viajesAsignados,
                viajeViewModel = viajeViewModel,
                onAbrirDetalle = onAbrirDetalle
            )

            SeccionViajes(
                titulo = "Viajes en curso (${viajesEnCurso.size})",
                mensajeVacio = "No tienes viajes en curso.",
                viajes = viajesEnCurso,
                viajeViewModel = viajeViewModel,
                onAbrirDetalle = onAbrirDetalle
            )

            SeccionViajes(
                titulo = "Viajes finalizados (${viajesFinalizados.size})",
                mensajeVacio = "Todavía no hay viajes finalizados.",
                viajes = viajesFinalizados,
                viajeViewModel = viajeViewModel,
                onAbrirDetalle = onAbrirDetalle
            )
        }
    }
}

@Composable
private fun SeccionViajes(
    titulo: String,
    mensajeVacio: String,
    viajes: List<Viaje>,
    viajeViewModel: ViajeViewModel,
    onAbrirDetalle: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = titulo,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        if (viajes.isEmpty()) {
            Text(
                text = mensajeVacio,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            viajes.forEach { viaje ->
                TarjetaViajeConductor(
                    viaje = viaje,
                    vehiculo = viajeViewModel.obtenerVehiculo(viaje.vehiculoId)?.descripcion,
                    onClick = { onAbrirDetalle(viaje.id) }
=======
        } else {
            // Modo Offline: usando Room local
            localesAsignados.forEach { v ->
                TarjetaViajeConductor(
                    id = v.id,
                    pasajero = v.pasajero,
                    origen = v.origen,
                    latOrigen = v.latitudOrigen,
                    lngOrigen = v.longitudOrigen,
                    destino = v.destino,
                    latDestino = v.latitudDestino,
                    lngDestino = v.longitudDestino,
                    estado = v.estado.name,
                    numeroVuelo = v.numeroVuelo,
                    onCambiarEstado = { nuevoEstado, motivo ->
                        viajeViewModel.cambiarEstado(v.id, nuevoEstado, motivo)
                    },
                    onCancelar = { motivo ->
                        viajeViewModel.cancelarTraslado(v.id, motivo)
                    },
                    onVerDetalle = {
                        navController.navigate("${Routes.DETALLE_VIAJE}/${v.id}")
                    },
                    onVerQR = {
                        navController.navigate("${Routes.CONDUCTOR_QR}/${v.id}")
                    }
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
                )
            }
        }
    }
}

@Composable
private fun TarjetaViajeConductor(
<<<<<<< HEAD
    viaje: Viaje,
    vehiculo: String?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
=======
    id: Long,
    pasajero: String,
    origen: String,
    latOrigen: Double?,
    lngOrigen: Double?,
    destino: String,
    latDestino: Double?,
    lngDestino: Double?,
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
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "$origen → $destino", fontWeight = FontWeight.Bold)
            Text(text = "Pasajero: $pasajero")
            if (!numeroVuelo.isNullOrBlank()) Text(text = "Vuelo: $numeroVuelo")
            Text(text = "Estado: $estado", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

<<<<<<< HEAD
            Text(text = "Pasajero: ${viaje.pasajero}")
            Text(text = "Cantidad de pasajeros: ${viaje.cantidadPasajeros}")
            Text(text = "Fecha: ${viaje.fecha}")
            Text(text = "Hora: ${viaje.hora}")
            Text(text = "Conductor: ${viaje.conductor ?: "Sin asignar"}")
            Text(text = "Vehículo: ${vehiculo ?: "Sin asignar"}")

            if (!viaje.numeroVuelo.isNullOrBlank()) {
                Text(text = "Vuelo: ${viaje.numeroVuelo}")
            }

            Text(
                text = "Estado: ${viaje.estado}",
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (viaje.estado != EstadoViaje.FINALIZADO) {
                val esPuntoRecogida = viaje.estado == EstadoViaje.PENDIENTE || viaje.estado == EstadoViaje.ASIGNADO
                val coordenadasDestino = if (esPuntoRecogida) {
                    "${viaje.latitudOrigen},${viaje.longitudOrigen}"
                } else {
                    "${viaje.latitudDestino},${viaje.longitudDestino}"
                }

                val textoBotonNavegacion = if (esPuntoRecogida) {
                    "Navegar al punto de recogida"
                } else {
                    "Navegar al destino"
                }

                Button(
                    onClick = {
                        val rutaWaze = Uri.parse("https://waze.com/ul").buildUpon()
                            .appendQueryParameter("ll", coordenadasDestino)
                            .appendQueryParameter("navigate", "yes")
                            .build()

                        val intentWaze = Intent(Intent.ACTION_VIEW, rutaWaze).apply {
                            setPackage("com.waze")
                        }

                        try {
                            context.startActivity(intentWaze)
                        } catch (_: Exception) {
                            val rutaMaps = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
                                .appendQueryParameter("api", "1")
                                .appendQueryParameter("destination", coordenadasDestino)
                                .appendQueryParameter("travelmode", "driving")
                                .build()

                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, rutaMaps))
                            } catch (_: Exception) {
                                // Maps and Waze unavailable
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(textoBotonNavegacion)
                }
            }

            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver detalle del viaje")
            }
        }
    }
}
=======
            if (avisoPrecision.isNotBlank()) {
                Text(text = avisoPrecision, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }

            // --- NAVEGACIÓN MAPS / WAZE ---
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

            // --- ACCIONES DE ESTADO (Requieren conexión) ---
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
    } catch (e: ActivityNotFoundException) {
        val uriMaps = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$query&travelmode=driving")
        context.startActivity(Intent(Intent.ACTION_VIEW, uriMaps))
    }
}
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
