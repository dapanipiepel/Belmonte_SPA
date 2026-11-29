package com.example.proyectobelmonte1.view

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun AdministradorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
        viajeViewModel.cargarComunas()
    }

    val pendientes = viajeViewModel.traslados.filter { it.estadoSeguro == "PENDIENTE" }
    val asignados = viajeViewModel.traslados.filter { it.estadoSeguro != "PENDIENTE" }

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
                viajeViewModel.limpiarEstado()
                authViewModel.cerrarSesion {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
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

        // --- GESTIÓN DE VEHÍCULOS DE LA FLOTA (activos e inactivos) ---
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
                            Text(
                                text = "#${vehiculo.id} · Patente: ${vehiculo.patente.orEmpty()}",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${vehiculo.marca.orEmpty()} ${vehiculo.modelo.orEmpty()} (${vehiculo.tipo ?: "Vehículo"}) · Cap: ${vehiculo.capacidadPasajeros ?: "-"}"
                            )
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

        if (viajeViewModel.conductoresActivos.isNotEmpty()) {
            Text(
                text = "Conductores activos: ${viajeViewModel.conductoresActivos.joinToString { "#${it.idUsuario} ${it.nombreCompleto.orEmpty()}" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            val defaultConductorId = viajeViewModel.conductoresActivos.firstOrNull()?.idUsuario?.toString().orEmpty()
            val defaultVehiculoId = viajeViewModel.vehiculos.firstOrNull { it.activo }?.id?.toString().orEmpty()
            pendientes.forEach { t ->
                TarjetaAsignacionAdmin(
                    pasajero = t.resumenPasajeros,
                    comunaOrigenIdInicial = t.origen?.comunaId ?: 1L,
                    origen = t.origen?.direccionSegura ?: "Origen",
                    comunaDestinoIdInicial = t.destino?.comunaId ?: 1L,
                    destino = t.destino?.direccionSegura ?: "Destino",
                    fechaHoraInicio = t.fechaHoraViaje.orEmpty(),
                    fechaHoraTermino = t.fechaHoraTerminoEstimado.orEmpty(),
                    numeroVueloInicial = t.numeroVuelo,
                    defaultConductorId = defaultConductorId,
                    defaultVehiculoId = defaultVehiculoId,
                    onAsignar = { conductorId, vehiculoId, motivo ->
                        viajeViewModel.asignarConductor(t.id, conductorId, vehiculoId, motivo)
                    },
                    onEditarRuta = { cOrigen, nuevoOrigen, cDestino, nuevoDestino, nuevaFechaInicio, nuevaFechaTermino, motivo ->
                        viajeViewModel.editarRuta(
                            trasladoId = t.id,
                            origen = UbicacionRequestDto(comunaId = cOrigen, direccion = nuevoOrigen),
                            destino = UbicacionRequestDto(comunaId = cDestino, direccion = nuevoDestino),
                            fechaHoraViaje = nuevaFechaInicio,
                            fechaHoraTerminoEstimado = nuevaFechaTermino,
                            numeroVuelo = t.numeroVuelo,
                            motivo = motivo
                        )
                    },
                    onVerDetalle = {
                        navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}")
                    }
                )
            }
        }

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
                        Text(
                            text = "${t.origen?.direccionSegura ?: "Origen"} → ${t.destino?.direccionSegura ?: "Destino"}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Pasajeros: ${t.resumenPasajeros}")
                        Text(text = "Conductor: ${viajeViewModel.descripcionConductor(t.conductorId)}")
                        Text(text = "Vehículo: ${viajeViewModel.descripcionVehiculo(t.vehiculoId)}")
                        Text(
                            text = "Estado: ${t.estadoSeguro}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedButton(
                            onClick = { navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Timeline e Historial")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaAsignacionAdmin(
    pasajero: String,
    comunaOrigenIdInicial: Long,
    origen: String,
    comunaDestinoIdInicial: Long,
    destino: String,
    fechaHoraInicio: String,
    fechaHoraTermino: String,
    numeroVueloInicial: String?,
    defaultConductorId: String,
    defaultVehiculoId: String,
    onAsignar: (Long, Long, String?) -> Unit,
    onEditarRuta: (Long, String, Long, String, String, String, String?) -> Unit,
    onVerDetalle: () -> Unit
) {
    var conductorIdInput by rememberSaveable { mutableStateOf(defaultConductorId) }
    var vehiculoIdInput by rememberSaveable { mutableStateOf(defaultVehiculoId) }
    var motivoInput by rememberSaveable { mutableStateOf("") }
    var mostrandoEdicion by rememberSaveable { mutableStateOf(false) }
    var errorValidacion by rememberSaveable { mutableStateOf("") }

    var comunaOrigenInput by rememberSaveable { mutableStateOf(comunaOrigenIdInicial.toString()) }
    var nuevoOrigen by rememberSaveable { mutableStateOf(origen) }
    var comunaDestinoInput by rememberSaveable { mutableStateOf(comunaDestinoIdInicial.toString()) }
    var nuevoDestino by rememberSaveable { mutableStateOf(destino) }
    var nuevaFechaInicio by rememberSaveable { mutableStateOf(fechaHoraInicio) }
    var nuevaFechaTermino by rememberSaveable { mutableStateOf(fechaHoraTermino) }
    var motivoEdicion by rememberSaveable { mutableStateOf("") }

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
            Text(text = "Inicio: $fechaHoraInicio")
            if (fechaHoraTermino.isNotBlank()) Text(text = "Término est.: $fechaHoraTermino")
            if (!numeroVueloInicial.isNullOrBlank()) Text(text = "Vuelo: $numeroVueloInicial")

            if (errorValidacion.isNotBlank()) {
                Text(text = errorValidacion, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (!mostrandoEdicion) {
                OutlinedTextField(
                    value = conductorIdInput,
                    onValueChange = { conductorIdInput = it },
                    label = { Text("ID del Conductor (obligatorio)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = vehiculoIdInput,
                    onValueChange = { vehiculoIdInput = it },
                    label = { Text("ID del Vehículo (obligatorio)") },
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
                            val cId = conductorIdInput.trim().toLongOrNull()
                            val vId = vehiculoIdInput.trim().toLongOrNull()
                            if (cId == null || cId <= 0 || vId == null || vId <= 0) {
                                errorValidacion = "Conductor y vehículo son obligatorios (IDs positivos)."
                            } else {
                                errorValidacion = ""
                                onAsignar(cId, vId, motivoInput.trim().ifBlank { null })
                            }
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
                    value = comunaOrigenInput,
                    onValueChange = { comunaOrigenInput = it },
                    label = { Text("ID Comuna Origen") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = nuevoOrigen,
                    onValueChange = { nuevoOrigen = it },
                    label = { Text("Dirección Origen") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = comunaDestinoInput,
                    onValueChange = { comunaDestinoInput = it },
                    label = { Text("ID Comuna Destino") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = nuevoDestino,
                    onValueChange = { nuevoDestino = it },
                    label = { Text("Dirección Destino") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nuevaFechaInicio,
                    onValueChange = { nuevaFechaInicio = it },
                    label = { Text("Inicio ISO-8601 con offset") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nuevaFechaTermino,
                    onValueChange = { nuevaFechaTermino = it },
                    label = { Text("Término estimado ISO-8601 con offset") },
                    modifier = Modifier.fillMaxWidth()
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
                            val cOrig = comunaOrigenInput.trim().toLongOrNull()
                            val cDest = comunaDestinoInput.trim().toLongOrNull()
                            if (cOrig == null || cOrig <= 0 || cDest == null || cDest <= 0 ||
                                nuevoOrigen.isBlank() || nuevoDestino.isBlank() ||
                                nuevaFechaInicio.isBlank() || nuevaFechaTermino.isBlank()
                            ) {
                                errorValidacion = "Completa comunas, direcciones e inicio/término ISO."
                            } else {
                                errorValidacion = ""
                                onEditarRuta(
                                    cOrig,
                                    nuevoOrigen.trim(),
                                    cDest,
                                    nuevoDestino.trim(),
                                    nuevaFechaInicio.trim(),
                                    nuevaFechaTermino.trim(),
                                    motivoEdicion.trim().ifBlank { null }
                                )
                                mostrandoEdicion = false
                            }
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

            OutlinedButton(
                onClick = onVerDetalle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver Historial Completo")
            }
        }
    }
}
