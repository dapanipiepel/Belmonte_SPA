package com.example.proyectobelmonte1.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.BadgeReputacionConductor
import com.example.proyectobelmonte1.view.components.BandejaAvisosDialog
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BarraBusquedaYFiltrosTraslados
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaFiltrada
import com.example.proyectobelmonte1.view.components.FiltroEstadoTraslado
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import com.example.proyectobelmonte1.view.components.SesionesActivasDialog
import com.example.proyectobelmonte1.view.components.SolicitarPermisoNotificacionesSiCorresponde
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.view.components.abrirNavegacionGpsExterna
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import java.math.BigDecimal

@Composable
fun ConductorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    onAbrirDetalle: (Long) -> Unit = { id -> navController.navigate("${Routes.DETALLE_VIAJE}/$id") }
) {
    var mostrarSesiones by rememberSaveable { mutableStateOf(false) }
    var mostrarAvisos by rememberSaveable { mutableStateOf(false) }
    var filtroEstado by rememberSaveable { mutableStateOf(FiltroEstadoTraslado.TODOS) }
    var consultaBusqueda by rememberSaveable { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val filtrosDisponibles = remember { TrasladoUiRules.filtrosParaRol("CONDUCTOR") }
    val sesionActual by authViewModel.sessionState.collectAsState()

    SolicitarPermisoNotificacionesSiCorresponde()

    LaunchedEffect(sesionActual?.idUsuario) {
        viajeViewModel.cargarDatos()
        viajeViewModel.cargarComunas()
    }

    LaunchedEffect(mostrarAvisos) {
        if (mostrarAvisos) {
            viajeViewModel.reconciliarTrasladosEnSegundoPlano()
        }
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
        }
    }

    val remotosConductor = remember(viajeViewModel.traslados) {
        viajeViewModel.traslados.filter {
            TrasladoUiRules.normalizarEstado(it.estadoSeguro) != "PENDIENTE"
        }
    }

    LaunchedEffect(
        remotosConductor.map { it.id },
        viajeViewModel.comunas.size,
        viajeViewModel.vehiculos.size
    ) {
        remotosConductor.forEach { t ->
            viajeViewModel.asegurarEstimacionRuta(t)
        }
    }

    val localesConductor = remember(viajeViewModel.viajesLocales) {
        viajeViewModel.viajesLocales.filter { it.estado != EstadoViaje.PENDIENTE }
    }

    val usandoOffline = remotosConductor.isEmpty() && localesConductor.isNotEmpty()
    val conteosFiltros = remember(remotosConductor, localesConductor, usandoOffline) {
        if (!usandoOffline) {
            TrasladoUiRules.contarPorFiltroRemoto(remotosConductor, filtrosDisponibles, "CONDUCTOR")
        } else {
            TrasladoUiRules.contarPorFiltroLocal(localesConductor, filtrosDisponibles, "CONDUCTOR")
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
                    text = "Panel del Conductor",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        viajeViewModel.cargarDatos()
                        if (viajeViewModel.comunas.isEmpty()) {
                            viajeViewModel.cargarComunas()
                        }
                    },
                    enabled = !viajeViewModel.cargando
                ) {
                    Text(if (viajeViewModel.cargando) "Actualizando..." else "Actualizar")
                }
            }

            val reputacionPropia = remember(remotosConductor, viajeViewModel.reputacionConductores) {
                val sample = remotosConductor.firstOrNull {
                    it.promedioCalificacionConductor != null && (it.totalEvaluacionesConductor ?: 0) > 0
                }
                if (sample != null) {
                    viajeViewModel.reputacionConductorPara(
                        conductorId = sample.conductorId,
                        promedioFallback = sample.promedioCalificacionConductor,
                        totalFallback = sample.totalEvaluacionesConductor
                    )
                } else {
                    viajeViewModel.reputacionConductores.values.firstOrNull()
                }
            }
            if (reputacionPropia != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tu calificación promedio:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BadgeReputacionConductor(
                        promedio = reputacionPropia.promedio,
                        totalEvaluaciones = reputacionPropia.totalEvaluaciones
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { mostrarAvisos = true },
                    modifier = Modifier.weight(1f)
                ) {
                    val noLeidos = viajeViewModel.avisosNoLeidos
                    Text(if (noLeidos > 0) "Avisos ($noLeidos)" else "Avisos")
                }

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
                    Text("Salir")
                }
            }

            BannerCacheOffline(
                visible = viajeViewModel.usandoCacheOffline || usandoOffline,
                cargando = viajeViewModel.cargando,
                onReintentar = {
                    viajeViewModel.cargarDatos()
                    if (viajeViewModel.comunas.isEmpty()) viajeViewModel.cargarComunas()
                }
            )

            Text(
                text = "Tus viajes asignados",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (remotosConductor.isNotEmpty() || localesConductor.isNotEmpty()) {
                BarraBusquedaYFiltrosTraslados(
                    consulta = consultaBusqueda,
                    onConsultaChange = { consultaBusqueda = it },
                    filtros = filtrosDisponibles,
                    filtroSeleccionado = filtroEstado,
                    onFiltroChange = { filtroEstado = it },
                    conteos = conteosFiltros
                )
            }

            val hayFiltrosActivos = filtroEstado != FiltroEstadoTraslado.TODOS || consultaBusqueda.isNotBlank()

            if (remotosConductor.isEmpty() && localesConductor.isEmpty()) {
                EstadoListaVaciaConAccion(
                    titulo = if (viajeViewModel.cargando) "Cargando viajes..." else "Sin viajes asignados",
                    descripcion = if (viajeViewModel.cargando) {
                        "Consultando tus traslados asignados en el servidor."
                    } else {
                        "No tienes viajes asignados de momento o no se pudo sincronizar la lista."
                    },
                    etiquetaAccion = "Reintentar",
                    cargando = viajeViewModel.cargando,
                    onAccion = { viajeViewModel.cargarDatos() }
                )
            } else if (remotosConductor.isNotEmpty()) {
                val filtrados = remember(
                    remotosConductor,
                    filtroEstado,
                    consultaBusqueda,
                    viajeViewModel.comunas,
                    viajeViewModel.vehiculos
                ) {
                    TrasladoUiRules.filtrarTrasladosRemotos(
                        traslados = remotosConductor,
                        filtro = filtroEstado,
                        consulta = consultaBusqueda,
                        rol = "CONDUCTOR",
                        pasajerosText = { viajeViewModel.descripcionPasajeros(it.pasajeroIds) },
                        comunaNombre = { viajeViewModel.nombreComuna(it) },
                        vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
                        conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
                    )
                }

                if (filtrados.isEmpty()) {
                    EstadoListaVaciaFiltrada(
                        mensaje = "No se encontraron viajes con el filtro o búsqueda actual.",
                        hayFiltrosActivos = hayFiltrosActivos,
                        onLimpiarFiltros = {
                            filtroEstado = FiltroEstadoTraslado.TODOS
                            consultaBusqueda = ""
                        }
                    )
                } else {
                    filtrados.forEach { t ->
                        TarjetaViajeConductor(
                            trasladoId = t.id,
                            pasajero = viajeViewModel.descripcionPasajeros(t.pasajeroIds),
                            origen = viajeViewModel.direccionConComuna(t.origen?.direccionSegura, t.origen?.comunaId),
                            latOrigen = t.origen?.latitud,
                            lngOrigen = t.origen?.longitud,
                            destino = viajeViewModel.direccionConComuna(t.destino?.direccionSegura, t.destino?.comunaId),
                            latDestino = t.destino?.latitud,
                            lngDestino = t.destino?.longitud,
                            fechaHora = FormHelpers.formatearFechaHoraLocal(t.fechaHoraViaje),
                            fechaTermino = FormHelpers.formatearFechaHoraLocal(t.fechaHoraTerminoEstimado),
                            vehiculo = viajeViewModel.descripcionVehiculo(t.vehiculoId),
                            estado = t.estadoSeguro,
                            numeroVuelo = t.numeroVuelo,
                            distanciaKm = t.distanciaKm,
                            duracionEstimadaMinutos = t.duracionEstimadaMinutos,
                            montoCalculado = t.montoVigente,
                            estadoPago = t.estadoPagoNormalizado,
                            numeroBoleta = t.numeroBoleta,
                            fuenteRuta = t.fuenteRuta,
                            calculandoRuta = viajeViewModel.estaCalculandoRuta(t.id),
                            cargando = viajeViewModel.cargando,
                            modoOffline = viajeViewModel.usandoCacheOffline,
                            onCambiarEstado = { nuevoEstado, motivo ->
                                viajeViewModel.cambiarEstado(t.id, nuevoEstado, motivo)
                            },
                            onCancelar = { motivo, onSuccess ->
                                viajeViewModel.cancelarTraslado(
                                    trasladoId = t.id,
                                    motivo = motivo,
                                    onSuccess = onSuccess
                                )
                            },
                            onVerDetalle = { onAbrirDetalle(t.id) },
                            onVerQR = { navController.navigate("${Routes.CONDUCTOR_QR}/${t.id}") }
                        )
                    }
                }
            } else {
                val localesFiltrados = remember(
                    localesConductor,
                    filtroEstado,
                    consultaBusqueda,
                    viajeViewModel.vehiculos
                ) {
                    TrasladoUiRules.filtrarViajesLocales(
                        viajes = localesConductor,
                        filtro = filtroEstado,
                        consulta = consultaBusqueda,
                        rol = "CONDUCTOR",
                        vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
                        conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
                    )
                }

                if (localesFiltrados.isEmpty()) {
                    EstadoListaVaciaFiltrada(
                        mensaje = "No hay viajes en caché que coincidan con el filtro.",
                        hayFiltrosActivos = hayFiltrosActivos,
                        onLimpiarFiltros = {
                            filtroEstado = FiltroEstadoTraslado.TODOS
                            consultaBusqueda = ""
                        }
                    )
                } else {
                    localesFiltrados.forEach { v ->
                        TarjetaViajeConductor(
                            trasladoId = v.id,
                            pasajero = v.pasajero,
                            origen = v.origen,
                            latOrigen = v.latitudOrigen,
                            lngOrigen = v.longitudOrigen,
                            destino = v.destino,
                            latDestino = v.latitudDestino,
                            lngDestino = v.longitudDestino,
                            fechaHora = "${v.fecha} ${v.hora}".trim(),
                            fechaTermino = "",
                            vehiculo = viajeViewModel.descripcionVehiculo(v.vehiculoId),
                            estado = v.estado.name,
                            numeroVuelo = v.numeroVuelo,
                            distanciaKm = v.distanciaKm,
                            duracionEstimadaMinutos = v.duracionEstimadaMinutos,
                            montoCalculado = (v.montoPago ?: v.montoCalculado)?.let { BigDecimal.valueOf(it) },
                            estadoPago = v.estadoPago,
                            numeroBoleta = v.numeroBoleta,
                            fuenteRuta = v.fuenteRuta,
                            calculandoRuta = false,
                            cargando = viajeViewModel.cargando,
                            modoOffline = true,
                            onCambiarEstado = { nuevoEstado, motivo ->
                                viajeViewModel.cambiarEstado(v.id, nuevoEstado, motivo)
                            },
                            onCancelar = { motivo, onSuccess ->
                                viajeViewModel.cancelarTraslado(
                                    trasladoId = v.id,
                                    motivo = motivo,
                                    onSuccess = onSuccess
                                )
                            },
                            onVerDetalle = { onAbrirDetalle(v.id) },
                            onVerQR = { navController.navigate("${Routes.CONDUCTOR_QR}/${v.id}") }
                        )
                    }
                }
            }
        }
    }

    if (mostrarAvisos) {
        BandejaAvisosDialog(
            avisos = viajeViewModel.avisosNotificacion,
            noLeidos = viajeViewModel.avisosNoLeidos,
            reconciliando = viajeViewModel.reconciliandoAvisos,
            onSincronizar = {
                viajeViewModel.reconciliarTrasladosEnSegundoPlano(mostrarMensajeSiError = true)
            },
            onMarcarTodosLeidos = { viajeViewModel.marcarTodosAvisosLeidos() },
            onAbrirAviso = { aviso ->
                viajeViewModel.marcarAvisoLeido(aviso.id)
                mostrarAvisos = false
                aviso.trasladoId?.let { onAbrirDetalle(it) }
            },
            onDismiss = { mostrarAvisos = false }
        )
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
internal fun TarjetaViajeConductor(
    trasladoId: Long,
    pasajero: String,
    origen: String,
    latOrigen: Double?,
    lngOrigen: Double?,
    destino: String,
    latDestino: Double?,
    lngDestino: Double?,
    fechaHora: String,
    fechaTermino: String,
    vehiculo: String,
    estado: String,
    numeroVuelo: String?,
    distanciaKm: Double? = null,
    duracionEstimadaMinutos: Int? = null,
    montoCalculado: BigDecimal? = null,
    estadoPago: String? = null,
    numeroBoleta: String? = null,
    fuenteRuta: String? = null,
    calculandoRuta: Boolean = false,
    cargando: Boolean,
    modoOffline: Boolean = false,
    onCambiarEstado: (EstadoViaje, String?) -> Unit,
    onCancelar: (String, () -> Unit) -> Unit,
    onVerDetalle: () -> Unit,
    onVerQR: () -> Unit
) {
    val context = LocalContext.current
    var mostrandoCancelacion by rememberSaveable(trasladoId) { mutableStateOf(false) }
    var avisoPrecision by rememberSaveable(trasladoId) { mutableStateOf("") }
    val acciones = remember(estado, modoOffline) {
        TrasladoUiRules.accionesEfectivas("CONDUCTOR", estado, modoOffline)
    }

    LaunchedEffect(acciones.puedeCancelar) {
        if (!acciones.puedeCancelar) {
            mostrandoCancelacion = false
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EncabezadoTarjetaTraslado(
                trasladoId = trasladoId,
                estado = estado,
                numeroVuelo = numeroVuelo
            )

            BloqueRutaResumen(
                origen = origen,
                destino = destino,
                fechaInicio = fechaHora,
                fechaTermino = fechaTermino,
                pasajeros = pasajero,
                vehiculo = vehiculo,
                distanciaKm = distanciaKm,
                duracionEstimadaMinutos = duracionEstimadaMinutos,
                montoCalculado = montoCalculado,
                estadoTraslado = estado,
                estadoPago = estadoPago,
                numeroBoleta = numeroBoleta,
                fuenteRuta = fuenteRuta,
                calculandoRuta = calculandoRuta
            )

            if (modoOffline) {
                Text(
                    text = "Sin conexión: iniciar, finalizar o cancelar requiere internet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (avisoPrecision.isNotBlank()) {
                Text(
                    text = avisoPrecision,
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (acciones.puedeNavegarMapa) {
                val irAlRecojo = acciones.estadoNormalizado == "ASIGNADO"
                val lat = if (irAlRecojo) latOrigen else latDestino
                val lng = if (irAlRecojo) lngOrigen else lngDestino
                val dir = if (irAlRecojo) origen else destino
                val labelNav = if (irAlRecojo) "Navegar a punto de recogida" else "Navegar al Destino"

                Button(
                    onClick = {
                        abrirNavegacionGpsExterna(context, dir, lat, lng) { aviso ->
                            avisoPrecision = aviso
                        }
                    },
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(labelNav)
                }
            }

            if (acciones.puedeIniciarViaje) {
                Button(
                    onClick = { onCambiarEstado(EstadoViaje.EN_CURSO, null) },
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Iniciar Viaje")
                }
            } else if (acciones.puedeFinalizarViaje) {
                Button(
                    onClick = { onCambiarEstado(EstadoViaje.FINALIZADO, null) },
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Finalizar Viaje")
                }
            }

            if (acciones.puedeCancelar) {
                if (!mostrandoCancelacion) {
                    OutlinedButton(
                        onClick = { mostrandoCancelacion = true },
                        enabled = !cargando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar Viaje")
                    }
                } else {
                    FormularioCancelarTrasladoInline(
                        trasladoId = trasladoId,
                        cargando = cargando,
                        titulo = "Cancelar Viaje",
                        onConfirmar = { motivo, limpiarForm ->
                            onCancelar(motivo) {
                                limpiarForm()
                                mostrandoCancelacion = false
                            }
                        },
                        onVolver = { mostrandoCancelacion = false }
                    )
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
                    Text("Timeline y Detalle")
                }

                if (acciones.puedeVerQr) {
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
}
