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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.FormularioAsignarConductorVehiculo
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import com.example.proyectobelmonte1.view.components.FormularioEditarRutaTraslado
import com.example.proyectobelmonte1.view.components.ItemHistorialTimeline
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.view.components.abrirNavegacionGpsExterna
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

private enum class ModoAccionDetalle {
    NINGUNO,
    ASIGNAR,
    REASIGNAR,
    EDITAR_RUTA,
    CANCELAR
}

@Composable
fun DetalleViajeScreen(
    viajeId: Long,
    viajeViewModel: ViajeViewModel = viewModel(),
    navController: NavController? = null,
    userRole: String = "",
    onVolver: () -> Unit = { navController?.popBackStack() }
) {
    val context = LocalContext.current
    var mensajePrecision by rememberSaveable(viajeId) { mutableStateOf("") }
    var modoAccion by rememberSaveable(viajeId) { mutableStateOf(ModoAccionDetalle.NINGUNO) }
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
    val historialActual = viajeViewModel.historialPara(viajeId)

    val rolEfectivo = userRole.ifBlank { viajeViewModel.rolUsuarioActual }

    val datos = remember(
        traslado,
        viajeLocal,
        viajeViewModel.comunas,
        viajeViewModel.vehiculos,
        viajeViewModel.conductoresActivos
    ) {
        TrasladoUiRules.resolverDetalleTraslado(
            traslado = traslado,
            viajeLocal = viajeLocal,
            direccionConComuna = { dir, comunaId -> viajeViewModel.direccionConComuna(dir, comunaId) },
            descripcionPasajeros = { ids -> viajeViewModel.descripcionPasajeros(ids) },
            descripcionConductor = { id -> viajeViewModel.descripcionConductor(id) },
            descripcionVehiculo = { id -> viajeViewModel.descripcionVehiculo(id) }
        )
    }

    val modoOfflineDetalle = datos.desdeCacheOffline || viajeViewModel.usandoCacheOffline
    val acciones = remember(rolEfectivo, datos.estado, modoOfflineDetalle) {
        TrasladoUiRules.accionesEfectivas(rolEfectivo, datos.estado, modoOfflineDetalle)
    }

    val conductoresActivos = remember(viajeViewModel.conductoresActivos) {
        FormHelpers.filtrarConductoresActivos(viajeViewModel.conductoresActivos)
    }
    val vehiculosActivos = remember(viajeViewModel.vehiculos) {
        FormHelpers.filtrarVehiculosActivos(viajeViewModel.vehiculos)
    }

    LaunchedEffect(acciones, traslado) {
        val sigueValido = when (modoAccion) {
            ModoAccionDetalle.NINGUNO -> true
            ModoAccionDetalle.ASIGNAR -> traslado != null && acciones.puedeAsignar
            ModoAccionDetalle.REASIGNAR -> traslado != null && acciones.puedeReasignar
            ModoAccionDetalle.EDITAR_RUTA -> traslado != null && acciones.puedeEditarRuta
            ModoAccionDetalle.CANCELAR -> traslado != null && acciones.puedeCancelar
        }
        if (!sigueValido) {
            modoAccion = ModoAccionDetalle.NINGUNO
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.imePadding()
            )
        },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detalle del Traslado #$viajeId",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { viajeViewModel.cargarDetalle(viajeId) },
                    enabled = !viajeViewModel.cargando
                ) {
                    Text("Actualizar")
                }
            }

            BannerCacheOffline(
                visible = datos.desdeCacheOffline || (viajeViewModel.usandoCacheOffline && traslado != null),
                texto = "Sin conexión: mostrando último estado guardado en caché local. Algunas acciones requieren conexión.",
                cargando = viajeViewModel.cargando,
                onReintentar = { viajeViewModel.cargarDetalle(viajeId) }
            )

            if (traslado == null && viajeLocal == null && !viajeViewModel.cargando) {
                EstadoListaVaciaConAccion(
                    titulo = "Traslado #$viajeId no disponible",
                    descripcion = "No se encontró el traslado en el servidor ni en la caché local de tu cuenta.",
                    etiquetaAccion = "Reintentar",
                    cargando = viajeViewModel.cargando,
                    onAccion = { viajeViewModel.cargarDetalle(viajeId) }
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EncabezadoTarjetaTraslado(
                            trasladoId = viajeId,
                            estado = datos.estado,
                            numeroVuelo = datos.numeroVuelo
                        )

                        BloqueRutaResumen(
                            origen = datos.origenDisplay,
                            destino = datos.destinoDisplay,
                            fechaInicio = datos.fechaInicio,
                            fechaTermino = datos.fechaTermino,
                            pasajeros = datos.pasajeros,
                            conductor = datos.conductor,
                            vehiculo = datos.vehiculo
                        )

                        if (acciones.esEstadoTerminal) {
                            Text(
                                text = "Este traslado se encuentra en estado terminal (${TrasladoUiRules.etiquetaEstado(datos.estado)}) y no admite modificaciones.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (mensajePrecision.isNotBlank()) {
                            Text(
                                text = mensajePrecision,
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (acciones.puedeNavegarMapa) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        abrirNavegacionGpsExterna(
                                            context,
                                            datos.origenDireccionRaw,
                                            datos.latOrigen,
                                            datos.lngOrigen
                                        ) { msg -> mensajePrecision = msg }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ir a Origen")
                                }

                                Button(
                                    onClick = {
                                        abrirNavegacionGpsExterna(
                                            context,
                                            datos.destinoDireccionRaw,
                                            datos.latDestino,
                                            datos.lngDestino
                                        ) { msg -> mensajePrecision = msg }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ir a Destino")
                                }
                            }
                        }

                        if (navController != null && acciones.puedeVerQr) {
                            OutlinedButton(
                                onClick = { navController.navigate("${Routes.CONDUCTOR_QR}/$viajeId") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Ver Código QR del Viaje")
                            }
                        }
                    }
                }
            }

            if (traslado != null && acciones.tieneAccionesGestion) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Acciones disponibles",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        when (modoAccion) {
                            ModoAccionDetalle.NINGUNO -> {
                                if (acciones.puedeIniciarViaje) {
                                    Button(
                                        onClick = {
                                            viajeViewModel.cambiarEstado(
                                                trasladoId = traslado.id,
                                                nuevoEstado = EstadoViaje.EN_CURSO
                                            )
                                        },
                                        enabled = !viajeViewModel.cargando,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Iniciar Viaje")
                                    }
                                } else if (acciones.puedeFinalizarViaje) {
                                    Button(
                                        onClick = {
                                            viajeViewModel.cambiarEstado(
                                                trasladoId = traslado.id,
                                                nuevoEstado = EstadoViaje.FINALIZADO
                                            )
                                        },
                                        enabled = !viajeViewModel.cargando,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Finalizar Viaje")
                                    }
                                }

                                if (acciones.puedeAsignar || acciones.puedeReasignar || acciones.puedeEditarRuta) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (acciones.puedeAsignar) {
                                            Button(
                                                onClick = { modoAccion = ModoAccionDetalle.ASIGNAR },
                                                enabled = !viajeViewModel.cargando,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Asignar")
                                            }
                                        } else if (acciones.puedeReasignar) {
                                            Button(
                                                onClick = { modoAccion = ModoAccionDetalle.REASIGNAR },
                                                enabled = !viajeViewModel.cargando,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Reasignar")
                                            }
                                        }

                                        if (acciones.puedeEditarRuta) {
                                            OutlinedButton(
                                                onClick = { modoAccion = ModoAccionDetalle.EDITAR_RUTA },
                                                enabled = !viajeViewModel.cargando,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Editar Ruta")
                                            }
                                        }
                                    }
                                }

                                if (acciones.puedeCancelar) {
                                    OutlinedButton(
                                        onClick = { modoAccion = ModoAccionDetalle.CANCELAR },
                                        enabled = !viajeViewModel.cargando,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Cancelar Traslado")
                                    }
                                }
                            }

                            ModoAccionDetalle.ASIGNAR, ModoAccionDetalle.REASIGNAR -> {
                                FormularioAsignarConductorVehiculo(
                                    traslado = traslado,
                                    conductoresActivos = conductoresActivos,
                                    vehiculosActivos = vehiculosActivos,
                                    cargando = viajeViewModel.cargando,
                                    esReasignacion = modoAccion == ModoAccionDetalle.REASIGNAR,
                                    onGuardar = { cId, vId, motivo, limpiar ->
                                        viajeViewModel.asignarConductor(
                                            trasladoId = traslado.id,
                                            conductorId = cId,
                                            vehiculoId = vId,
                                            motivo = motivo,
                                            onSuccess = {
                                                limpiar()
                                                modoAccion = ModoAccionDetalle.NINGUNO
                                            }
                                        )
                                    },
                                    onVolver = { modoAccion = ModoAccionDetalle.NINGUNO }
                                )
                            }

                            ModoAccionDetalle.EDITAR_RUTA -> {
                                FormularioEditarRutaTraslado(
                                    traslado = traslado,
                                    comunas = viajeViewModel.comunas,
                                    cargando = viajeViewModel.cargando,
                                    onGuardar = { cOrig, dirOrig, cDest, dirDest, iniIso, finIso, vuelo, motivo ->
                                        viajeViewModel.editarRuta(
                                            trasladoId = traslado.id,
                                            origen = UbicacionRequestDto(comunaId = cOrig, direccion = dirOrig),
                                            destino = UbicacionRequestDto(comunaId = cDest, direccion = dirDest),
                                            fechaHoraViaje = iniIso,
                                            fechaHoraTerminoEstimado = finIso,
                                            numeroVuelo = vuelo,
                                            motivo = motivo,
                                            onSuccess = { modoAccion = ModoAccionDetalle.NINGUNO }
                                        )
                                    },
                                    onVolver = { modoAccion = ModoAccionDetalle.NINGUNO }
                                )
                            }

                            ModoAccionDetalle.CANCELAR -> {
                                FormularioCancelarTrasladoInline(
                                    trasladoId = traslado.id,
                                    cargando = viajeViewModel.cargando,
                                    onConfirmar = { motivo, limpiarForm ->
                                        viajeViewModel.cancelarTraslado(
                                            trasladoId = traslado.id,
                                            motivo = motivo,
                                            onSuccess = {
                                                limpiarForm()
                                                modoAccion = ModoAccionDetalle.NINGUNO
                                            }
                                        )
                                    },
                                    onVolver = { modoAccion = ModoAccionDetalle.NINGUNO }
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Cronología del Traslado (${historialActual.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (viajeViewModel.cargando && historialActual.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else if (historialActual.isEmpty()) {
                Text(
                    text = "No se registraron cambios de historial aún.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column {
                    historialActual.forEachIndexed { index, h ->
                        ItemHistorialTimeline(
                            item = h,
                            esUltimo = index == historialActual.lastIndex,
                            descripcionUsuario = { viajeViewModel.descripcionUsuario(it) },
                            descripcionConductor = { viajeViewModel.descripcionConductor(it) },
                            descripcionVehiculo = { viajeViewModel.descripcionVehiculo(it) }
                        )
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
