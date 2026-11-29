package com.example.proyectobelmonte1.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.SelectorDropdown
import com.example.proyectobelmonte1.view.components.SelectorFechaHoraRow
import com.example.proyectobelmonte1.view.components.SesionesActivasDialog
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import java.time.LocalDate
import java.time.LocalTime

private enum class ModoAccionAdmin {
    NINGUNO,
    REASIGNAR,
    EDITAR_RUTA,
    CANCELAR
}

@Composable
fun AdministradorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    var mostrarDialogoNuevoVehiculo by rememberSaveable { mutableStateOf(false) }
    var mostrarSesiones by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
        viajeViewModel.cargarComunas()
        viajeViewModel.cargarCatalogosVehiculos()
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
        }
    }

    val conductoresActivos = remember(viajeViewModel.conductoresActivos) {
        FormHelpers.filtrarConductoresActivos(viajeViewModel.conductoresActivos)
    }
    val vehiculosActivos = remember(viajeViewModel.vehiculos) {
        FormHelpers.filtrarVehiculosActivos(viajeViewModel.vehiculos)
    }

    val pendientes = viajeViewModel.traslados.filter { it.estadoSeguro == "PENDIENTE" }
    val enGestion = viajeViewModel.traslados.filter { it.estadoSeguro != "PENDIENTE" }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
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
            val esError = viajeViewModel.mensaje.startsWith("Error", ignoreCase = true) ||
                viajeViewModel.mensaje.contains("ORA-", ignoreCase = true) ||
                viajeViewModel.mensaje.contains("Sin conexión", ignoreCase = true) ||
                viajeViewModel.mensaje.contains("requiere conexión", ignoreCase = true)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (esError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                )
            ) {
                Text(
                    text = viajeViewModel.mensaje,
                    color = if (esError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // --- GESTIÓN DE VEHÍCULOS DE LA FLOTA (activos e inactivos) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Flota de Vehículos (${viajeViewModel.vehiculos.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = {
                    if (viajeViewModel.tiposVehiculo.isEmpty() ||
                        viajeViewModel.marcasVehiculo.isEmpty() ||
                        viajeViewModel.modelosVehiculo.isEmpty()
                    ) {
                        viajeViewModel.cargarCatalogosVehiculos()
                    }
                    mostrarDialogoNuevoVehiculo = true
                },
                enabled = !viajeViewModel.cargando
            ) {
                Text("+ Nuevo vehículo")
            }
        }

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

        if (conductoresActivos.isNotEmpty()) {
            Text(
                text = "Conductores activos (${conductoresActivos.size}): ${
                    conductoresActivos.joinToString { FormHelpers.etiquetaConductor(it) }
                }",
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
            pendientes.forEach { t ->
                TarjetaAsignacionAdmin(
                    traslado = t,
                    conductoresActivos = conductoresActivos,
                    vehiculosActivos = vehiculosActivos,
                    comunas = viajeViewModel.comunas,
                    cargando = viajeViewModel.cargando,
                    onAsignar = { conductorId, vehiculoId, motivo, onSuccess ->
                        viajeViewModel.asignarConductor(
                            trasladoId = t.id,
                            conductorId = conductorId,
                            vehiculoId = vehiculoId,
                            motivo = motivo,
                            onSuccess = onSuccess
                        )
                    },
                    onEditarRuta = { cOrigen, nuevoOrigen, cDestino, nuevoDestino, nuevaFechaInicio, nuevaFechaTermino, nuevoVuelo, motivo, onSuccess ->
                        viajeViewModel.editarRuta(
                            trasladoId = t.id,
                            origen = UbicacionRequestDto(comunaId = cOrigen, direccion = nuevoOrigen),
                            destino = UbicacionRequestDto(comunaId = cDestino, direccion = nuevoDestino),
                            fechaHoraViaje = nuevaFechaInicio,
                            fechaHoraTerminoEstimado = nuevaFechaTermino,
                            numeroVuelo = nuevoVuelo,
                            motivo = motivo,
                            onSuccess = onSuccess
                        )
                    },
                    onCancelar = { motivo, onSuccess ->
                        viajeViewModel.cancelarTraslado(
                            trasladoId = t.id,
                            motivo = motivo,
                            incluirFlotaInactiva = true,
                            cargarConductores = true,
                            onSuccess = onSuccess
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
            text = "Traslados en Gestión (${enGestion.size})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (enGestion.isEmpty()) {
            Text("No hay traslados activos asignados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            enGestion.forEach { t ->
                TarjetaGestionAdmin(
                    traslado = t,
                    descripcionConductor = viajeViewModel.descripcionConductor(t.conductorId),
                    descripcionVehiculo = viajeViewModel.descripcionVehiculo(t.vehiculoId),
                    conductoresActivos = conductoresActivos,
                    vehiculosActivos = vehiculosActivos,
                    comunas = viajeViewModel.comunas,
                    cargando = viajeViewModel.cargando,
                    onReasignar = { conductorId, vehiculoId, motivo, onSuccess ->
                        viajeViewModel.asignarConductor(
                            trasladoId = t.id,
                            conductorId = conductorId,
                            vehiculoId = vehiculoId,
                            motivo = motivo,
                            onSuccess = onSuccess
                        )
                    },
                    onEditarRuta = { cOrigen, nuevoOrigen, cDestino, nuevoDestino, nuevaFechaInicio, nuevaFechaTermino, nuevoVuelo, motivo, onSuccess ->
                        viajeViewModel.editarRuta(
                            trasladoId = t.id,
                            origen = UbicacionRequestDto(comunaId = cOrigen, direccion = nuevoOrigen),
                            destino = UbicacionRequestDto(comunaId = cDestino, direccion = nuevoDestino),
                            fechaHoraViaje = nuevaFechaInicio,
                            fechaHoraTerminoEstimado = nuevaFechaTermino,
                            numeroVuelo = nuevoVuelo,
                            motivo = motivo,
                            onSuccess = onSuccess
                        )
                    },
                    onCancelar = { motivo, onSuccess ->
                        viajeViewModel.cancelarTraslado(
                            trasladoId = t.id,
                            motivo = motivo,
                            incluirFlotaInactiva = true,
                            cargarConductores = true,
                            onSuccess = onSuccess
                        )
                    },
                    onVerDetalle = {
                        navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}")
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

    if (mostrarDialogoNuevoVehiculo) {
        DialogoAltaVehiculo(
            tipos = viajeViewModel.tiposVehiculo,
            marcas = viajeViewModel.marcasVehiculo,
            modelos = viajeViewModel.modelosVehiculo,
            cargando = viajeViewModel.cargando,
            onDismiss = { mostrarDialogoNuevoVehiculo = false },
            onCrear = { tipoId, modeloId, patente, anio, color, capacidad, activo, onError ->
                viajeViewModel.crearVehiculo(
                    tipoId = tipoId,
                    modeloId = modeloId,
                    patente = patente,
                    anio = anio,
                    color = color,
                    capacidadPasajeros = capacidad,
                    activo = activo,
                    onSuccess = { mostrarDialogoNuevoVehiculo = false },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun TarjetaAsignacionAdmin(
    traslado: TrasladoResponse,
    conductoresActivos: List<UsuarioAuthDto>,
    vehiculosActivos: List<VehiculoResponse>,
    comunas: List<ComunaDto>,
    cargando: Boolean,
    onAsignar: (Long, Long, String?, () -> Unit) -> Unit,
    onEditarRuta: (Long, String, Long, String, String, String, String?, String?, () -> Unit) -> Unit,
    onCancelar: (String, () -> Unit) -> Unit,
    onVerDetalle: () -> Unit
) {
    var conductorSeleccionadoId by rememberSaveable(traslado.id) { mutableStateOf<Long?>(null) }
    var vehiculoSeleccionadoId by rememberSaveable(traslado.id) { mutableStateOf<Long?>(null) }
    var motivoInput by rememberSaveable(traslado.id) { mutableStateOf("") }
    var modoActivo by rememberSaveable(traslado.id) { mutableStateOf(ModoAccionAdmin.NINGUNO) }
    var errorValidacion by rememberSaveable(traslado.id) { mutableStateOf("") }

    // Sincronización reactiva cuando los catálogos llegan después de los traslados.
    LaunchedEffect(conductoresActivos) {
        conductorSeleccionadoId = FormHelpers.resolverIdSeleccionado(
            actual = conductorSeleccionadoId,
            idsDisponibles = conductoresActivos.map { it.idUsuario },
            preferido = traslado.conductorId
        )
    }
    LaunchedEffect(vehiculosActivos) {
        vehiculoSeleccionadoId = FormHelpers.resolverIdSeleccionado(
            actual = vehiculoSeleccionadoId,
            idsDisponibles = vehiculosActivos.map { it.id },
            preferido = traslado.vehiculoId
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val origenLabel = comunas.find { it.idComuna == traslado.origen?.comunaId }?.nombreComuna
            val destinoLabel = comunas.find { it.idComuna == traslado.destino?.comunaId }?.nombreComuna
            val dirOrigen = traslado.origen?.direccionSegura ?: "Origen"
            val dirDestino = traslado.destino?.direccionSegura ?: "Destino"
            val origenTxt = if (!origenLabel.isNullOrBlank() && !dirOrigen.contains(origenLabel, ignoreCase = true)) {
                "$dirOrigen ($origenLabel)"
            } else dirOrigen
            val destinoTxt = if (!destinoLabel.isNullOrBlank() && !dirDestino.contains(destinoLabel, ignoreCase = true)) {
                "$dirDestino ($destinoLabel)"
            } else dirDestino

            Text(
                text = "#${traslado.id} · $origenTxt → $destinoTxt",
                fontWeight = FontWeight.Bold
            )
            Text(text = "Pasajeros: ${traslado.resumenPasajeros}")
            Text(text = "Inicio: ${FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraViaje)}")
            if (!traslado.fechaHoraTerminoEstimado.isNullOrBlank()) {
                Text(text = "Término est.: ${FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraTerminoEstimado)}")
            }
            if (!traslado.numeroVuelo.isNullOrBlank()) {
                Text(text = "Vuelo: ${traslado.numeroVuelo}")
            }

            if (errorValidacion.isNotBlank()) {
                Text(
                    text = errorValidacion,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            when (modoActivo) {
                ModoAccionAdmin.NINGUNO, ModoAccionAdmin.REASIGNAR -> {
                    SelectorDropdown(
                        label = "Conductor activo",
                        items = conductoresActivos,
                        selectedItem = conductoresActivos.find { it.idUsuario == conductorSeleccionadoId },
                        itemLabel = { FormHelpers.etiquetaConductor(it) },
                        onSelect = {
                            conductorSeleccionadoId = it.idUsuario
                            errorValidacion = ""
                        },
                        emptyText = "No hay conductores activos disponibles",
                        enabled = !cargando
                    )

                    SelectorDropdown(
                        label = "Vehículo activo",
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

                    OutlinedTextField(
                        value = motivoInput,
                        onValueChange = { motivoInput = it },
                        label = { Text("Motivo de asignación (opcional)") },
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
                                    onAsignar(cId, vId, motivoInput.trim().ifBlank { null }) {
                                        motivoInput = ""
                                    }
                                }
                            },
                            enabled = !cargando && conductoresActivos.isNotEmpty() && vehiculosActivos.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Asignar")
                        }

                        OutlinedButton(
                            onClick = {
                                errorValidacion = ""
                                modoActivo = ModoAccionAdmin.EDITAR_RUTA
                            },
                            enabled = !cargando,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Editar Ruta")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            errorValidacion = ""
                            modoActivo = ModoAccionAdmin.CANCELAR
                        },
                        enabled = !cargando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar Traslado")
                    }
                }

                ModoAccionAdmin.EDITAR_RUTA -> {
                    FormularioEditarRutaAdmin(
                        traslado = traslado,
                        comunas = comunas,
                        cargando = cargando,
                        onGuardar = { cOrig, dirOrig, cDest, dirDest, iniIso, finIso, vuelo, motivo ->
                            onEditarRuta(cOrig, dirOrig, cDest, dirDest, iniIso, finIso, vuelo, motivo) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }

                ModoAccionAdmin.CANCELAR -> {
                    FormularioCancelarAdmin(
                        trasladoId = traslado.id,
                        cargando = cargando,
                        onConfirmar = { motivo ->
                            onCancelar(motivo) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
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

@Composable
private fun TarjetaGestionAdmin(
    traslado: TrasladoResponse,
    descripcionConductor: String,
    descripcionVehiculo: String,
    conductoresActivos: List<UsuarioAuthDto>,
    vehiculosActivos: List<VehiculoResponse>,
    comunas: List<ComunaDto>,
    cargando: Boolean,
    onReasignar: (Long, Long, String?, () -> Unit) -> Unit,
    onEditarRuta: (Long, String, Long, String, String, String, String?, String?, () -> Unit) -> Unit,
    onCancelar: (String, () -> Unit) -> Unit,
    onVerDetalle: () -> Unit
) {
    var modoActivo by rememberSaveable(traslado.id) { mutableStateOf(ModoAccionAdmin.NINGUNO) }
    var conductorSeleccionadoId by rememberSaveable(traslado.id) { mutableStateOf(traslado.conductorId) }
    var vehiculoSeleccionadoId by rememberSaveable(traslado.id) { mutableStateOf(traslado.vehiculoId) }
    var motivoReasignacion by rememberSaveable(traslado.id) { mutableStateOf("") }
    var errorReasignacion by rememberSaveable(traslado.id) { mutableStateOf("") }

    val esAsignado = traslado.estadoSeguro == "ASIGNADO"
    val puedeCancelar = traslado.estadoSeguro == "ASIGNADO" || traslado.estadoSeguro == "EN_CURSO"

    LaunchedEffect(conductoresActivos, traslado.conductorId) {
        conductorSeleccionadoId = FormHelpers.resolverIdSeleccionado(
            actual = conductorSeleccionadoId,
            idsDisponibles = conductoresActivos.map { it.idUsuario },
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val origenLabel = comunas.find { it.idComuna == traslado.origen?.comunaId }?.nombreComuna
            val destinoLabel = comunas.find { it.idComuna == traslado.destino?.comunaId }?.nombreComuna
            val dirOrigen = traslado.origen?.direccionSegura ?: "Origen"
            val dirDestino = traslado.destino?.direccionSegura ?: "Destino"
            val origenTxt = if (!origenLabel.isNullOrBlank() && !dirOrigen.contains(origenLabel, ignoreCase = true)) {
                "$dirOrigen ($origenLabel)"
            } else dirOrigen
            val destinoTxt = if (!destinoLabel.isNullOrBlank() && !dirDestino.contains(destinoLabel, ignoreCase = true)) {
                "$dirDestino ($destinoLabel)"
            } else dirDestino

            Text(
                text = "#${traslado.id} · $origenTxt → $destinoTxt",
                fontWeight = FontWeight.Bold
            )
            Text(text = "Pasajeros: ${traslado.resumenPasajeros}")
            if (!traslado.fechaHoraViaje.isNullOrBlank()) {
                Text(text = "Inicio: ${FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraViaje)}")
            }
            Text(text = "Conductor: $descripcionConductor")
            Text(text = "Vehículo: $descripcionVehiculo")
            if (!traslado.numeroVuelo.isNullOrBlank()) {
                Text(text = "Vuelo: ${traslado.numeroVuelo}")
            }
            Text(
                text = "Estado: ${traslado.estadoSeguro}",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            when (modoActivo) {
                ModoAccionAdmin.NINGUNO -> {
                    if (esAsignado) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    errorReasignacion = ""
                                    modoActivo = ModoAccionAdmin.REASIGNAR
                                },
                                enabled = !cargando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reasignar")
                            }
                            OutlinedButton(
                                onClick = { modoActivo = ModoAccionAdmin.EDITAR_RUTA },
                                enabled = !cargando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Editar Ruta")
                            }
                        }
                    }

                    if (puedeCancelar) {
                        OutlinedButton(
                            onClick = { modoActivo = ModoAccionAdmin.CANCELAR },
                            enabled = !cargando,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancelar Traslado")
                        }
                    }
                }

                ModoAccionAdmin.REASIGNAR -> {
                    Text(text = "Reasignar Conductor / Vehículo", fontWeight = FontWeight.Bold)
                    if (errorReasignacion.isNotBlank()) {
                        Text(
                            text = errorReasignacion,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    SelectorDropdown(
                        label = "Nuevo conductor activo",
                        items = conductoresActivos,
                        selectedItem = conductoresActivos.find { it.idUsuario == conductorSeleccionadoId },
                        itemLabel = { FormHelpers.etiquetaConductor(it) },
                        onSelect = {
                            conductorSeleccionadoId = it.idUsuario
                            errorReasignacion = ""
                        },
                        emptyText = "No hay conductores activos disponibles",
                        enabled = !cargando
                    )

                    SelectorDropdown(
                        label = "Nuevo vehículo activo",
                        items = vehiculosActivos,
                        selectedItem = vehiculosActivos.find { it.id == vehiculoSeleccionadoId },
                        itemLabel = { FormHelpers.etiquetaVehiculo(it) },
                        onSelect = {
                            vehiculoSeleccionadoId = it.id
                            errorReasignacion = ""
                        },
                        emptyText = "No hay vehículos activos disponibles",
                        enabled = !cargando
                    )

                    OutlinedTextField(
                        value = motivoReasignacion,
                        onValueChange = { motivoReasignacion = it },
                        label = { Text("Motivo de reasignación (opcional)") },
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
                                    errorReasignacion = "Selecciona conductor y vehículo activos."
                                } else {
                                    errorReasignacion = ""
                                    onReasignar(cId, vId, motivoReasignacion.trim().ifBlank { null }) {
                                        motivoReasignacion = ""
                                        modoActivo = ModoAccionAdmin.NINGUNO
                                    }
                                }
                            },
                            enabled = !cargando && conductoresActivos.isNotEmpty() && vehiculosActivos.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Guardar")
                        }
                        OutlinedButton(
                            onClick = { modoActivo = ModoAccionAdmin.NINGUNO },
                            enabled = !cargando,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Volver")
                        }
                    }
                }

                ModoAccionAdmin.EDITAR_RUTA -> {
                    FormularioEditarRutaAdmin(
                        traslado = traslado,
                        comunas = comunas,
                        cargando = cargando,
                        onGuardar = { cOrig, dirOrig, cDest, dirDest, iniIso, finIso, vuelo, motivo ->
                            onEditarRuta(cOrig, dirOrig, cDest, dirDest, iniIso, finIso, vuelo, motivo) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }

                ModoAccionAdmin.CANCELAR -> {
                    FormularioCancelarAdmin(
                        trasladoId = traslado.id,
                        cargando = cargando,
                        onConfirmar = { motivo ->
                            onCancelar(motivo) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }
            }

            OutlinedButton(
                onClick = onVerDetalle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver Timeline e Historial")
            }
        }
    }
}

@Composable
private fun FormularioEditarRutaAdmin(
    traslado: TrasladoResponse,
    comunas: List<ComunaDto>,
    cargando: Boolean,
    onGuardar: (Long, String, Long, String, String, String, String?, String?) -> Unit,
    onVolver: () -> Unit
) {
    val parsedInicial = remember(traslado.id, traslado.fechaHoraViaje) {
        FormHelpers.parsearFechaHoraLocal(traslado.fechaHoraViaje)
    }
    val duracionInicial = remember(traslado.id, traslado.fechaHoraViaje, traslado.fechaHoraTerminoEstimado) {
        FormHelpers.calcularDuracionMinutos(traslado.fechaHoraViaje, traslado.fechaHoraTerminoEstimado, 60L)
    }

    var comunaOrigenId by rememberSaveable(traslado.id) { mutableStateOf(traslado.origen?.comunaId) }
    var nuevoOrigen by rememberSaveable(traslado.id) { mutableStateOf(traslado.origen?.direccionSegura.orEmpty()) }
    var comunaDestinoId by rememberSaveable(traslado.id) { mutableStateOf(traslado.destino?.comunaId) }
    var nuevoDestino by rememberSaveable(traslado.id) { mutableStateOf(traslado.destino?.direccionSegura.orEmpty()) }
    var fechaSeleccionada by remember(traslado.id) { mutableStateOf(parsedInicial?.first ?: LocalDate.now()) }
    var horaSeleccionada by remember(traslado.id) { mutableStateOf(parsedInicial?.second ?: LocalTime.of(9, 0)) }
    var duracionMinutos by rememberSaveable(traslado.id) { mutableStateOf(duracionInicial.toString()) }
    var numeroVuelo by rememberSaveable(traslado.id) { mutableStateOf(traslado.numeroVuelo.orEmpty()) }
    var motivoEdicion by rememberSaveable(traslado.id) { mutableStateOf("") }
    var errorLocal by rememberSaveable(traslado.id) { mutableStateOf("") }

    LaunchedEffect(comunas) {
        val ids = comunas.map { it.idComuna }
        comunaOrigenId = FormHelpers.resolverIdSeleccionado(comunaOrigenId, ids, traslado.origen?.comunaId)
        comunaDestinoId = FormHelpers.resolverIdSeleccionado(comunaDestinoId, ids, traslado.destino?.comunaId)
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

        SelectorDropdown(
            label = "Comuna Origen",
            items = comunas,
            selectedItem = comunas.find { it.idComuna == comunaOrigenId },
            itemLabel = { FormHelpers.etiquetaComuna(it) },
            onSelect = { comunaOrigenId = it.idComuna },
            emptyText = "Cargando comunas...",
            enabled = !cargando
        )

        OutlinedTextField(
            value = nuevoOrigen,
            onValueChange = { nuevoOrigen = it },
            label = { Text("Dirección Origen") },
            modifier = Modifier.fillMaxWidth()
        )

        SelectorDropdown(
            label = "Comuna Destino",
            items = comunas,
            selectedItem = comunas.find { it.idComuna == comunaDestinoId },
            itemLabel = { FormHelpers.etiquetaComuna(it) },
            onSelect = { comunaDestinoId = it.idComuna },
            emptyText = "Cargando comunas...",
            enabled = !cargando
        )

        OutlinedTextField(
            value = nuevoDestino,
            onValueChange = { nuevoDestino = it },
            label = { Text("Dirección Destino") },
            modifier = Modifier.fillMaxWidth()
        )

        SelectorFechaHoraRow(
            fechaSeleccionada = fechaSeleccionada,
            horaSeleccionada = horaSeleccionada,
            onFechaChange = { fechaSeleccionada = it },
            onHoraChange = { horaSeleccionada = it },
            enabled = !cargando
        )

        OutlinedTextField(
            value = duracionMinutos,
            onValueChange = { duracionMinutos = it.filter { ch -> ch.isDigit() } },
            label = { Text("Duración estimada (minutos)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = numeroVuelo,
            onValueChange = { numeroVuelo = it.take(FormHelpers.MAX_NUMERO_VUELO_LENGTH) },
            label = { Text("Número de vuelo (opcional)") },
            supportingText = {
                Text("Se envía sanitizado según contrato; viajes-service actualmente conserva el vuelo original en BD.")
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
                    val cOrig = comunaOrigenId
                    val cDest = comunaDestinoId
                    val minutos = duracionMinutos.trim().toLongOrNull() ?: 0L
                    val rangoIso = FormHelpers.construirRangoIsoConOffset(
                        fecha = fechaSeleccionada,
                        hora = horaSeleccionada,
                        duracionMinutos = minutos
                    )
                    when {
                        cOrig == null || cDest == null ->
                            errorLocal = "Selecciona las comunas de origen y destino."
                        nuevoOrigen.isBlank() || nuevoDestino.isBlank() ->
                            errorLocal = "Completa las direcciones de origen y destino."
                        rangoIso == null ->
                            errorLocal = "La duración debe ser mayor a 0 minutos."
                        else -> {
                            errorLocal = ""
                            onGuardar(
                                cOrig,
                                nuevoOrigen.trim(),
                                cDest,
                                nuevoDestino.trim(),
                                rangoIso.first,
                                rangoIso.second,
                                FormHelpers.sanitizarNumeroVuelo(numeroVuelo),
                                motivoEdicion.trim().ifBlank { null }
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
private fun FormularioCancelarAdmin(
    trasladoId: Long,
    cargando: Boolean,
    onConfirmar: (String) -> Unit,
    onVolver: () -> Unit
) {
    var motivo by rememberSaveable(trasladoId) { mutableStateOf("") }
    var errorLocal by rememberSaveable(trasladoId) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Cancelar Traslado", fontWeight = FontWeight.Bold)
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
                        onConfirmar(limpio)
                    }
                },
                enabled = !cargando && motivo.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Confirmar")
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
private fun DialogoAltaVehiculo(
    tipos: List<TipoVehiculoDto>,
    marcas: List<MarcaVehiculoDto>,
    modelos: List<ModeloVehiculoDto>,
    cargando: Boolean,
    onDismiss: () -> Unit,
    onCrear: (
        tipoId: Long,
        modeloId: Long,
        patente: String,
        anio: Int,
        color: String?,
        capacidadPasajeros: Int,
        activo: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    var tipoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var marcaId by rememberSaveable { mutableStateOf<Long?>(null) }
    var modeloId by rememberSaveable { mutableStateOf<Long?>(null) }
    var patente by rememberSaveable { mutableStateOf("") }
    var anio by rememberSaveable { mutableStateOf(LocalDate.now().year.toString()) }
    var color by rememberSaveable { mutableStateOf("") }
    var capacidad by rememberSaveable { mutableStateOf("4") }
    var activo by rememberSaveable { mutableStateOf(true) }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    val modelosFiltrados = remember(modelos, marcaId) {
        FormHelpers.filtrarModelosPorMarca(modelos, marcaId)
    }

    LaunchedEffect(tipos) {
        tipoId = FormHelpers.resolverIdSeleccionado(tipoId, tipos.map { it.id })
    }
    LaunchedEffect(marcas) {
        marcaId = FormHelpers.resolverIdSeleccionado(marcaId, marcas.map { it.id })
    }
    LaunchedEffect(modelosFiltrados) {
        modeloId = FormHelpers.resolverIdSeleccionado(modeloId, modelosFiltrados.map { it.id })
    }

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text("Registrar nuevo vehículo") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SelectorDropdown(
                    label = "Tipo de vehículo",
                    items = tipos,
                    selectedItem = tipos.find { it.id == tipoId },
                    itemLabel = { t ->
                        listOfNotNull(t.codigo, t.descripcion).joinToString(" · ").ifBlank { "Tipo #${t.id}" }
                    },
                    onSelect = { tipoId = it.id },
                    emptyText = "Cargando tipos...",
                    enabled = !cargando
                )

                SelectorDropdown(
                    label = "Marca",
                    items = marcas,
                    selectedItem = marcas.find { it.id == marcaId },
                    itemLabel = { it.nombre ?: "Marca #${it.id}" },
                    onSelect = { marcaId = it.id },
                    emptyText = "Cargando marcas...",
                    enabled = !cargando
                )

                SelectorDropdown(
                    label = "Modelo",
                    items = modelosFiltrados,
                    selectedItem = modelosFiltrados.find { it.id == modeloId },
                    itemLabel = { it.nombre ?: "Modelo #${it.id}" },
                    onSelect = { modeloId = it.id },
                    emptyText = if (marcaId == null) "Selecciona una marca primero" else "Sin modelos para esta marca",
                    enabled = !cargando
                )

                OutlinedTextField(
                    value = patente,
                    onValueChange = { patente = it.uppercase().take(10) },
                    label = { Text("Patente (ej.: ABCD12)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = anio,
                        onValueChange = { anio = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Año") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = capacidad,
                        onValueChange = { capacidad = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Capacidad") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = color,
                    onValueChange = { color = it.take(30) },
                    label = { Text("Color (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Vehículo activo")
                    Switch(
                        checked = activo,
                        onCheckedChange = { activo = it },
                        enabled = !cargando
                    )
                }

                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tId = tipoId
                    val mId = modeloId
                    val pat = patente.trim().uppercase()
                    val anioInt = anio.trim().toIntOrNull()
                    val capInt = capacidad.trim().toIntOrNull()
                    when {
                        tId == null -> errorLocal = "Selecciona un tipo de vehículo."
                        mId == null -> errorLocal = "Selecciona un modelo de vehículo."
                        pat.isBlank() -> errorLocal = "Ingresa la patente."
                        anioInt == null || anioInt < 1990 || anioInt > 2100 ->
                            errorLocal = "Ingresa un año válido (1990-2100)."
                        capInt == null || capInt <= 0 ->
                            errorLocal = "La capacidad de pasajeros debe ser mayor a 0."
                        else -> {
                            errorLocal = ""
                            onCrear(
                                tId,
                                mId,
                                pat,
                                anioInt,
                                color.trim().ifBlank { null },
                                capInt,
                                activo
                            ) { err ->
                                errorLocal = err
                            }
                        }
                    }
                },
                enabled = !cargando
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !cargando
            ) {
                Text("Cancelar")
            }
        }
    )
}
