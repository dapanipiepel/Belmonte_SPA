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
import com.example.proyectobelmonte1.data.remote.dto.UbicacionDto
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.LoginViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun AdministradorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    loginViewModel: LoginViewModel = viewModel()
) {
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
                }
            }
        }
    }
}

@Composable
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

            if (!mostrandoEdicion) {
                OutlinedTextField(
                    value = conductorIdInput,
                    onValueChange = { conductorIdInput = it },
                    label = { Text("ID del Conductor") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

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

            OutlinedButton(
                onClick = onVerDetalle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver Historial Completo")
            }
        }
    }
}
