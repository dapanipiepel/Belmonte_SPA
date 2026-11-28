package com.example.proyectobelmonte1.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
<<<<<<< HEAD
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
=======
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
<<<<<<< HEAD
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Vehiculo
import com.example.proyectobelmonte1.model.Viaje
=======
import com.example.proyectobelmonte1.data.remote.dto.UbicacionDto
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.LoginViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun AdministradorScreen(
    viajeViewModel: ViajeViewModel = viewModel(),
    navController: NavController,
    loginViewModel: LoginViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val viajesOrdenados = viajeViewModel.ordenarCronologicamente(viajeViewModel.viajes)
    val solicitudesPendientes = viajesOrdenados.filter { it.estado == EstadoViaje.PENDIENTE }
    val viajesAsignados = viajesOrdenados.filter { it.estado == EstadoViaje.ASIGNADO }
    val viajesEnCurso = viajesOrdenados.filter { it.estado == EstadoViaje.EN_CURSO }
    val viajesFinalizados = viajesOrdenados.filter { it.estado == EstadoViaje.FINALIZADO }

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
                text = "Panel del administrador",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Gestiona las solicitudes y asigna conductores y vehículos.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    loginViewModel.cerrarSesion {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.ADMINISTRADOR) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
=======
    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos()
    }

    val pendientes = viajeViewModel.traslados.filter { it.estado == "PENDIENTE" }
    val asignados = viajeViewModel.traslados.filter { it.estado != "PENDIENTE" }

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
            text = "Panel del Administrador",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Button(
            onClick = {
                loginViewModel.cerrarSesion {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.ADMINISTRADOR) { inclusive = true }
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

        // --- GESTIÓN DE VEHÍCULOS DE LA FLOTA ---
        Text(
            text = "Flota de Vehículos (${viajeViewModel.vehiculos.size})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (viajeViewModel.vehiculos.isEmpty()) {
            Text("No se cargaron vehículos de la flota.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            viajeViewModel.vehiculos.forEach { vehiculo ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Patente: ${vehiculo.patente}", fontWeight = FontWeight.Bold)
                            Text(text = "${vehiculo.marca ?: ""} ${vehiculo.modelo ?: ""} (${vehiculo.tipo ?: "Auto"})")
                            Text(text = "Estado: ${if (vehiculo.activo) "Activo" else "Inactivo"}")
                        }

                        Switch(
                            checked = vehiculo.activo,
                            onCheckedChange = { nuevoEstado ->
                                viajeViewModel.cambiarEstadoVehiculo(vehiculo.id, nuevoEstado)
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- SOLICITUDES PENDIENTES ---
        Text(
            text = "Solicitudes pendientes (${pendientes.size})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (pendientes.isEmpty()) {
            Text("No hay solicitudes pendientes de asignación.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            pendientes.forEach { t ->
                TarjetaAsignacionAdmin(
                    trasladoId = t.id,
                    pasajero = t.pasajero,
                    origen = t.origen.direccion,
                    destino = t.destino.direccion,
                    fechaHora = t.fechaHoraViaje,
                    onAsignar = { conductorId, vehiculoId, motivo ->
                        viajeViewModel.asignarConductor(t.id, conductorId, vehiculoId, motivo)
                    },
                    onEditarRuta = { nuevoOrigen, nuevoDestino, nuevaFecha, motivo ->
                        viajeViewModel.editarRuta(
                            t.id,
                            origen = nuevoOrigen?.let { UbicacionDto(direccion = it) },
                            destino = nuevoDestino?.let { UbicacionDto(direccion = it) },
                            fechaHoraViaje = nuevaFecha,
                            motivo = motivo
                        )
                    },
                    onVerDetalle = {
                        navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}")
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cerrar sesión")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Solicitudes pendientes (${solicitudesPendientes.size})",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (solicitudesPendientes.isEmpty()) {
                Text(
                    text = "No hay solicitudes pendientes por asignar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                solicitudesPendientes.forEach { viaje ->
                    TarjetaSolicitud(
                        viaje = viaje,
                        conductores = viajeViewModel.conductoresDisponibles,
                        vehiculos = viajeViewModel.vehiculosDisponibles.filter { it.activo },
                        onAsignar = { conductor, vehiculo ->
                            viajeViewModel.asignarConductor(viaje, conductor, vehiculo)
                        }
                    )
                }
            }

            if (viajeViewModel.mensaje.isNotBlank()) {
                Text(
                    text = viajeViewModel.mensaje,
                    color = MaterialTheme.colorScheme.primary
                )
            }

<<<<<<< HEAD
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Viajes asignados (${viajesAsignados.size})",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (viajesAsignados.isEmpty()) {
                Text(
                    text = "Todavía no se han asignado viajes.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                viajesAsignados.forEach { viaje ->
                    TarjetaViajeAdmin(viaje = viaje, viajeViewModel = viajeViewModel)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Viajes en curso (${viajesEnCurso.size})",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (viajesEnCurso.isEmpty()) {
                Text(
                    text = "No hay viajes en curso actualmente.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                viajesEnCurso.forEach { viaje ->
                    TarjetaViajeAdmin(viaje = viaje, viajeViewModel = viajeViewModel)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Historial y viajes finalizados (${viajesFinalizados.size})",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (viajesFinalizados.isEmpty()) {
                Text(
                    text = "No hay registros de viajes finalizados.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                viajesFinalizados.forEach { viaje ->
                    TarjetaViajeAdmin(viaje = viaje, viajeViewModel = viajeViewModel)
=======
        Spacer(modifier = Modifier.height(8.dp))

        // --- TRASLADOS EN GESTIÓN / ASIGNADOS ---
        Text(
            text = "Traslados en Gestión (${asignados.size})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (asignados.isEmpty()) {
            Text("No hay traslados activos asignados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            asignados.forEach { t ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = "${t.origen.direccion} → ${t.destino.direccion}", fontWeight = FontWeight.Bold)
                        Text(text = "Pasajero: ${t.pasajero}")
                        Text(text = "Conductor: ${t.conductorNombre ?: "Sin Conductor"}")
                        Text(text = "Estado: ${t.estado}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                        OutlinedButton(
                            onClick = { navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Timeline e Historial")
                        }
                    }
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
                }
            }
        }
    }
}

@Composable
<<<<<<< HEAD
private fun TarjetaViajeAdmin(
    viaje: Viaje,
    viajeViewModel: ViajeViewModel
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${viaje.origen} → ${viaje.destino}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(text = "Pasajero: ${viaje.pasajero}")
            Text(text = "Fecha: ${viaje.fecha} · Hora: ${viaje.hora}")
            Text(text = "Conductor: ${viaje.conductor ?: "Sin asignar"}")
            Text(
                text = "Vehículo: ${
                    viajeViewModel.obtenerVehiculo(viaje.vehiculoId)?.descripcion
                        ?: "Sin asignar"
                }"
            )
            Text(
                text = "Estado: ${viaje.estado}",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TarjetaSolicitud(
    viaje: Viaje,
    conductores: List<String>,
    vehiculos: List<Vehiculo>,
    onAsignar: (String, Vehiculo) -> Unit
) {
    var conductorSeleccionado by rememberSaveable(viaje.id) { mutableStateOf("") }
    var vehiculoSeleccionadoId by rememberSaveable(viaje.id) { mutableStateOf<Long?>(null) }
    var menuConductoresAbierto by remember { mutableStateOf(false) }
    var menuVehiculosAbierto by remember { mutableStateOf(false) }
    val vehiculoSeleccionado = vehiculos.find { it.id == vehiculoSeleccionadoId }
    val capacidadInsuficiente =
        vehiculoSeleccionado != null &&
                vehiculoSeleccionado.capacidadPasajeros < viaje.cantidadPasajeros
=======
private fun TarjetaAsignacionAdmin(
    trasladoId: Long,
    pasajero: String,
    origen: String,
    destino: String,
    fechaHora: String,
    onAsignar: (Long, Long?, String?) -> Unit,
    onEditarRuta: (String?, String?, String?, String?) -> Unit,
    onVerDetalle: () -> Unit
) {
    var conductorIdInput by rememberSaveable { mutableStateOf("101") }
    var vehiculoIdInput by rememberSaveable { mutableStateOf("1") }
    var motivoInput by rememberSaveable { mutableStateOf("") }
    var mostrandoEdicion by rememberSaveable { mutableStateOf(false) }

    var nuevoOrigen by rememberSaveable { mutableStateOf(origen) }
    var nuevoDestino by rememberSaveable { mutableStateOf(destino) }
    var nuevaFecha by rememberSaveable { mutableStateOf(fechaHora) }
    var motivoEdicion by rememberSaveable { mutableStateOf("") }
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
            Text(text = "Fecha/Hora: $fechaHora")

<<<<<<< HEAD
            Text(text = "Pasajero: ${viaje.pasajero}")
            Text(text = "Cantidad de pasajeros: ${viaje.cantidadPasajeros}")
            Text(text = "Fecha: ${viaje.fecha}")
            Text(text = "Hora: ${viaje.hora}")
=======
            if (!mostrandoEdicion) {
                OutlinedTextField(
                    value = conductorIdInput,
                    onValueChange = { conductorIdInput = it },
                    label = { Text("ID del Conductor") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)

                OutlinedTextField(
                    value = vehiculoIdInput,
                    onValueChange = { vehiculoIdInput = it },
                    label = { Text("ID del Vehículo (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = motivoInput,
                    onValueChange = { motivoInput = it },
                    label = { Text("Motivo de asignación/reasignación (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cId = conductorIdInput.toLongOrNull() ?: 101L
                            val vId = vehiculoIdInput.toLongOrNull()
                            onAsignar(cId, vId, motivoInput.ifBlank { null })
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Asignar")
                    }

                    OutlinedButton(
                        onClick = { mostrandoEdicion = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Editar Ruta")
                    }
                }
            } else {
                Text(text = "Editar Ruta / Horario", fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = nuevoOrigen,
                    onValueChange = { nuevoOrigen = it },
                    label = { Text("Origen") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nuevoDestino,
                    onValueChange = { nuevoDestino = it },
                    label = { Text("Destino") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nuevaFecha,
                    onValueChange = { nuevaFecha = it },
                    label = { Text("Fecha/Hora ISO") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = motivoEdicion,
                    onValueChange = { motivoEdicion = it },
                    label = { Text("Motivo de edición") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onEditarRuta(nuevoOrigen, nuevoDestino, nuevaFecha, motivoEdicion.ifBlank { null })
                            mostrandoEdicion = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar Ruta")
                    }

                    OutlinedButton(
                        onClick = { mostrandoEdicion = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                }
            }

<<<<<<< HEAD
            Text(
                text = "Estado: ${viaje.estado}",
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Asignar conductor y vehículo",
                fontWeight = FontWeight.SemiBold
            )

            Box {
                OutlinedButton(
                    onClick = { menuConductoresAbierto = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = conductorSeleccionado.ifBlank { "Seleccionar conductor" },
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                DropdownMenu(
                    expanded = menuConductoresAbierto,
                    onDismissRequest = { menuConductoresAbierto = false }
                ) {
                    conductores.forEach { conductor ->
                        DropdownMenuItem(
                            text = { Text(conductor) },
                            onClick = {
                                conductorSeleccionado = conductor
                                menuConductoresAbierto = false
                            }
                        )
                    }
                }
            }

            Box {
                OutlinedButton(
                    onClick = { menuVehiculosAbierto = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = vehiculoSeleccionado?.let {
                            "${it.descripcion} · ${it.capacidadPasajeros} pasajeros"
                        } ?: "Seleccionar vehículo",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                DropdownMenu(
                    expanded = menuVehiculosAbierto,
                    onDismissRequest = { menuVehiculosAbierto = false }
                ) {
                    vehiculos.forEach { vehiculo ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${vehiculo.descripcion} · " +
                                            "${vehiculo.capacidadPasajeros} pasajeros"
                                )
                            },
                            onClick = {
                                vehiculoSeleccionadoId = vehiculo.id
                                menuVehiculosAbierto = false
                            }
                        )
                    }
                }
            }

            if (capacidadInsuficiente) {
                Text(
                    text = "El vehículo no tiene capacidad suficiente para este grupo.",
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val conductor = conductorSeleccionado
                    val vehiculo = vehiculoSeleccionado
                    if (conductor.isNotBlank() && vehiculo != null) {
                        onAsignar(conductor, vehiculo)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = conductorSeleccionado.isNotBlank() &&
                        vehiculoSeleccionado != null &&
                        !capacidadInsuficiente
            ) {
                Text("Confirmar asignación")
=======
            OutlinedButton(
                onClick = onVerDetalle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver Historial Completo")
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
            }
        }
    }
}