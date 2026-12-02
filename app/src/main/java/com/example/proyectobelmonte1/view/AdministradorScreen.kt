package com.example.proyectobelmonte1.view

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.admin.AdminEmpresasSection
import com.example.proyectobelmonte1.view.admin.AdminPersonasInvitacionesSection
import com.example.proyectobelmonte1.view.admin.AdminUsuariosSection
import com.example.proyectobelmonte1.view.components.BadgeEstadoPago
import com.example.proyectobelmonte1.view.components.BandejaAvisosDialog
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BarraBusquedaYFiltrosTraslados
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.CampoTextoConSugerencias
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaFiltrada
import com.example.proyectobelmonte1.view.components.FiltroEstadoTraslado
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.FormularioAsignarConductorVehiculo
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import com.example.proyectobelmonte1.view.components.FormularioEditarRutaTraslado
import com.example.proyectobelmonte1.view.components.SesionesActivasDialog
import com.example.proyectobelmonte1.view.components.SolicitarPermisoNotificacionesSiCorresponde
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import java.math.BigDecimal
import java.time.LocalDate

private enum class ModoAccionAdmin {
    NINGUNO,
    REASIGNAR,
    EDITAR_RUTA,
    CANCELAR
}

private enum class SeccionAdmin(val etiqueta: String) {
    TRASLADOS_FLOTA("Traslados y Flota"),
    USUARIOS("Usuarios"),
    PERSONAS_INVITACIONES("Personas e Invitaciones"),
    EMPRESAS("Empresas")
}

@Composable
fun AdministradorScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    adminUsuariosViewModel: AdminUsuariosViewModel? = null
) {
    val application = LocalContext.current.applicationContext as Application
    val adminFactory = remember(application) {
        AppContainerProvider.get(application).viewModelFactory(application)
    }
    val resolvedAdminVm = adminUsuariosViewModel ?: viewModel(factory = adminFactory)

    var seccionActiva by rememberSaveable { mutableStateOf(SeccionAdmin.TRASLADOS_FLOTA) }
    var mostrarDialogoNuevoVehiculo by rememberSaveable { mutableStateOf(false) }
    var mostrarSesiones by rememberSaveable { mutableStateOf(false) }
    var mostrarAvisos by rememberSaveable { mutableStateOf(false) }
    var filtroEstado by rememberSaveable { mutableStateOf(FiltroEstadoTraslado.TODOS) }
    var consultaBusqueda by rememberSaveable { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val filtrosDisponibles = remember { TrasladoUiRules.filtrosParaRol("ADMINISTRADOR") }
    val sesionActual by authViewModel.sessionState.collectAsState()

    SolicitarPermisoNotificacionesSiCorresponde()

    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
        viajeViewModel.cargarComunas()
        viajeViewModel.cargarCatalogosVehiculos()
        resolvedAdminVm.cargarEmpresasActivasParaAsignacion()
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
        }
    }

    LaunchedEffect(resolvedAdminVm.mensajeEventId) {
        if (resolvedAdminVm.mensajeEventId > 0L && resolvedAdminVm.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(resolvedAdminVm.mensaje)
        }
    }

    val conductoresActivos = viajeViewModel.conductoresActivos
    val vehiculosActivos = remember(viajeViewModel.vehiculos) {
        FormHelpers.filtrarVehiculosActivos(viajeViewModel.vehiculos)
    }

    val listaRemota = viajeViewModel.traslados
    val usandoOffline = !viajeViewModel.cargando && listaRemota.isEmpty() && viajeViewModel.viajesLocales.isNotEmpty()
    val conteosFiltros = remember(listaRemota, viajeViewModel.viajesLocales, usandoOffline) {
        if (!usandoOffline) {
            TrasladoUiRules.contarPorFiltroRemoto(listaRemota, filtrosDisponibles, "ADMINISTRADOR")
        } else {
            TrasladoUiRules.contarPorFiltroLocal(viajeViewModel.viajesLocales, filtrosDisponibles, "ADMINISTRADOR")
        }
    }

    val trasladosFiltrados = remember(
        listaRemota,
        filtroEstado,
        consultaBusqueda,
        viajeViewModel.comunas,
        viajeViewModel.vehiculos,
        viajeViewModel.conductoresActivos
    ) {
        TrasladoUiRules.filtrarTrasladosRemotos(
            traslados = listaRemota,
            filtro = filtroEstado,
            consulta = consultaBusqueda,
            rol = "ADMINISTRADOR",
            pasajerosText = { viajeViewModel.descripcionPasajeros(it.pasajeroIds) },
            comunaNombre = { viajeViewModel.nombreComuna(it) },
            vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
            conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
        )
    }

    val pendientes = remember(trasladosFiltrados) {
        trasladosFiltrados.filter { TrasladoUiRules.normalizarEstado(it.estadoSeguro) == "PENDIENTE" }
    }
    val enGestion = remember(trasladosFiltrados) {
        trasladosFiltrados.filter { TrasladoUiRules.normalizarEstado(it.estadoSeguro) != "PENDIENTE" }
    }
    val hayFiltrosActivos = filtroEstado != FiltroEstadoTraslado.TODOS || consultaBusqueda.isNotBlank()

    LaunchedEffect(
        trasladosFiltrados.map { it.id },
        viajeViewModel.comunas.size,
        viajeViewModel.vehiculos.size
    ) {
        trasladosFiltrados.forEach { t ->
            viajeViewModel.asegurarEstimacionRuta(t)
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
                    text = "Panel del Administrador",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        when (seccionActiva) {
                            SeccionAdmin.TRASLADOS_FLOTA -> {
                                viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
                                if (!viajeViewModel.cargandoComunas) {
                                    viajeViewModel.cargarComunas()
                                }
                                if (!viajeViewModel.cargandoCatalogosVehiculo) {
                                    viajeViewModel.cargarCatalogosVehiculos()
                                }
                            }
                            SeccionAdmin.USUARIOS -> {
                                resolvedAdminVm.cargarUsuariosYRoles()
                                resolvedAdminVm.cargarEmpresasActivasParaAsignacion()
                            }
                            SeccionAdmin.PERSONAS_INVITACIONES -> {
                                resolvedAdminVm.cargarPersonas(pagina = resolvedAdminVm.personasPagina)
                                resolvedAdminVm.cargarInvitaciones()
                            }
                            SeccionAdmin.EMPRESAS -> {
                                resolvedAdminVm.cargarEmpresas(pagina = resolvedAdminVm.empresasPagina)
                            }
                        }
                    },
                    enabled = !viajeViewModel.cargando && !resolvedAdminVm.cargando
                ) {
                    Text(if (viajeViewModel.cargando || resolvedAdminVm.cargando) "Actualizando..." else "Actualizar")
                }
            }

            val empresaSesionTexto = resolvedAdminVm.etiquetaEmpresa(sesionActual?.empresaId)
            Text(
                text = if (empresaSesionTexto != null) {
                    "Empresa en sesión: $empresaSesionTexto"
                } else {
                    "Sin empresa asignada en tu sesión (asígnala en Usuarios para autorizar pagos de facturas)"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (empresaSesionTexto != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (empresaSesionTexto != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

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
                        resolvedAdminVm.limpiarEstado()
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeccionAdmin.entries.forEach { seccion ->
                    FilterChip(
                        selected = seccionActiva == seccion,
                        onClick = { seccionActiva = seccion },
                        label = { Text(seccion.etiqueta) }
                    )
                }
            }

            val modoOfflineGlobal = viajeViewModel.usandoCacheOffline || usandoOffline || resolvedAdminVm.modoOffline
            LaunchedEffect(viajeViewModel.usandoCacheOffline, usandoOffline) {
                resolvedAdminVm.sincronizarModoOffline(viajeViewModel.usandoCacheOffline || usandoOffline)
            }

            BannerCacheOffline(
                visible = modoOfflineGlobal,
                cargando = viajeViewModel.cargando || resolvedAdminVm.cargando,
                onReintentar = {
                    viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
                    when (seccionActiva) {
                        SeccionAdmin.USUARIOS -> {
                            resolvedAdminVm.cargarUsuariosYRoles()
                            resolvedAdminVm.cargarEmpresasActivasParaAsignacion()
                        }
                        SeccionAdmin.PERSONAS_INVITACIONES -> {
                            resolvedAdminVm.cargarPersonas(pagina = resolvedAdminVm.personasPagina)
                            resolvedAdminVm.cargarInvitaciones()
                        }
                        SeccionAdmin.EMPRESAS -> {
                            resolvedAdminVm.cargarEmpresas(pagina = resolvedAdminVm.empresasPagina)
                        }
                        SeccionAdmin.TRASLADOS_FLOTA -> Unit
                    }
                }
            )

            val mensajeVisible = if (seccionActiva == SeccionAdmin.TRASLADOS_FLOTA) {
                viajeViewModel.mensaje
            } else {
                resolvedAdminVm.mensaje
            }
            if (mensajeVisible.isNotBlank()) {
                val esError = mensajeVisible.startsWith("Error", ignoreCase = true) ||
                    mensajeVisible.contains("ORA-", ignoreCase = true) ||
                    mensajeVisible.contains("Sin conexión", ignoreCase = true) ||
                    mensajeVisible.contains("Modo offline", ignoreCase = true) ||
                    mensajeVisible.contains("Acción protegida", ignoreCase = true) ||
                    mensajeVisible.contains("requiere conexión", ignoreCase = true) ||
                    mensajeVisible.contains("conflicto", ignoreCase = true) ||
                    mensajeVisible.contains("no existe", ignoreCase = true) ||
                    mensajeVisible.contains("no tienes permisos", ignoreCase = true) ||
                    mensajeVisible.contains("deshabilitada", ignoreCase = true)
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mensajeVisible,
                            color = if (esError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (seccionActiva == SeccionAdmin.TRASLADOS_FLOTA) {
                                    viajeViewModel.limpiarMensaje()
                                } else {
                                    resolvedAdminVm.limpiarMensaje()
                                }
                            }
                        ) {
                            Text("Cerrar")
                        }
                    }
                }
            }

            if (seccionActiva != SeccionAdmin.TRASLADOS_FLOTA) {
                when (seccionActiva) {
                    SeccionAdmin.USUARIOS -> AdminUsuariosSection(
                        viewModel = resolvedAdminVm,
                        modoOffline = modoOfflineGlobal
                    )
                    SeccionAdmin.PERSONAS_INVITACIONES -> AdminPersonasInvitacionesSection(
                        viewModel = resolvedAdminVm,
                        modoOffline = modoOfflineGlobal
                    )
                    SeccionAdmin.EMPRESAS -> AdminEmpresasSection(
                        viewModel = resolvedAdminVm,
                        modoOffline = modoOfflineGlobal
                    )
                    SeccionAdmin.TRASLADOS_FLOTA -> Unit
                }
            } else {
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
                        if (!viajeViewModel.cargandoCatalogosVehiculo) {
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
                EstadoListaVaciaConAccion(
                    titulo = "Flota sin cargar",
                    descripcion = "No se cargaron vehículos de la flota en este momento.",
                    etiquetaAccion = "Reintentar",
                    cargando = viajeViewModel.cargando,
                    onAccion = { viajeViewModel.cargarVehiculos(soloActivos = false) }
                )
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

            Spacer(modifier = Modifier.height(4.dp))

            // --- BÚSQUEDA Y FILTROS OPERATIVOS DE TRASLADOS ---
            Text(
                text = "Gestión de Traslados",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (listaRemota.isNotEmpty() || viajeViewModel.viajesLocales.isNotEmpty()) {
                BarraBusquedaYFiltrosTraslados(
                    consulta = consultaBusqueda,
                    onConsultaChange = { consultaBusqueda = it },
                    filtros = filtrosDisponibles,
                    filtroSeleccionado = filtroEstado,
                    onFiltroChange = { filtroEstado = it },
                    conteos = conteosFiltros,
                    placeholder = "Buscar por pasajero, comuna, patente, conductor o vuelo"
                )
            }

            if (listaRemota.isEmpty() && viajeViewModel.viajesLocales.isEmpty()) {
                EstadoListaVaciaConAccion(
                    titulo = if (viajeViewModel.cargando) "Cargando traslados..." else "Sin traslados registrados",
                    descripcion = if (viajeViewModel.cargando) {
                        "Consultando el estado más reciente de los traslados."
                    } else {
                        "No hay traslados registrados o no se pudo conectar con el servidor."
                    },
                    etiquetaAccion = "Reintentar",
                    cargando = viajeViewModel.cargando,
                    onAccion = {
                        viajeViewModel.cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
                    }
                )
            } else if (usandoOffline) {
                val localesFiltrados = remember(
                    viajeViewModel.viajesLocales,
                    filtroEstado,
                    consultaBusqueda,
                    viajeViewModel.vehiculos,
                    viajeViewModel.conductoresActivos
                ) {
                    TrasladoUiRules.filtrarViajesLocales(
                        viajes = viajeViewModel.viajesLocales,
                        filtro = filtroEstado,
                        consulta = consultaBusqueda,
                        rol = "ADMINISTRADOR",
                        vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
                        conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
                    )
                }

                if (localesFiltrados.isEmpty()) {
                    EstadoListaVaciaFiltrada(
                        mensaje = "No hay traslados en caché que coincidan con el filtro o búsqueda.",
                        hayFiltrosActivos = hayFiltrosActivos,
                        onLimpiarFiltros = {
                            filtroEstado = FiltroEstadoTraslado.TODOS
                            consultaBusqueda = ""
                        }
                    )
                } else {
                    localesFiltrados.forEach { v ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EncabezadoTarjetaTraslado(
                                    trasladoId = v.id,
                                    estado = v.estado.name,
                                    numeroVuelo = v.numeroVuelo
                                )
                                BloqueRutaResumen(
                                    origen = v.origen,
                                    destino = v.destino,
                                    fechaInicio = "${v.fecha} ${v.hora}".trim(),
                                    pasajeros = v.pasajero,
                                    conductor = v.conductorId?.let { viajeViewModel.descripcionConductor(it) } ?: v.conductor,
                                    vehiculo = v.vehiculoId?.let { viajeViewModel.descripcionVehiculo(it) },
                                    distanciaKm = v.distanciaKm,
                                    duracionEstimadaMinutos = v.duracionEstimadaMinutos,
                                    montoCalculado = (v.montoPago ?: v.montoCalculado)?.let { BigDecimal.valueOf(it) },
                                    estadoTraslado = v.estado.name,
                                    estadoPago = v.estadoPago,
                                    numeroBoleta = v.numeroBoleta,
                                    fuenteRuta = v.fuenteRuta
                                )
                                OutlinedButton(
                                    onClick = { navController.navigate("${Routes.DETALLE_VIAJE}/${v.id}") },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Ver Historial y Detalle")
                                }
                            }
                        }
                    }
                }
            } else if (trasladosFiltrados.isEmpty()) {
                EstadoListaVaciaFiltrada(
                    mensaje = "No se encontraron traslados para el filtro o búsqueda aplicada.",
                    hayFiltrosActivos = hayFiltrosActivos,
                    onLimpiarFiltros = {
                        filtroEstado = FiltroEstadoTraslado.TODOS
                        consultaBusqueda = ""
                    }
                )
            } else {
                val mostrarSeccionPendientes =
                    filtroEstado == FiltroEstadoTraslado.TODOS || filtroEstado == FiltroEstadoTraslado.PENDIENTE
                val mostrarSeccionGestion = filtroEstado != FiltroEstadoTraslado.PENDIENTE

                if (mostrarSeccionPendientes) {
                    Text(
                        text = "Solicitudes pendientes (${pendientes.size})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    if (pendientes.isEmpty()) {
                        Text(
                            text = "No hay solicitudes pendientes de asignación.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pendientes.forEach { t ->
                            TarjetaAsignacionAdmin(
                                traslado = t,
                                origenDisplay = viajeViewModel.direccionConComuna(t.origen?.direccionSegura, t.origen?.comunaId),
                                destinoDisplay = viajeViewModel.direccionConComuna(t.destino?.direccionSegura, t.destino?.comunaId),
                                pasajerosDisplay = viajeViewModel.descripcionPasajeros(t.pasajeroIds),
                                conductoresActivos = conductoresActivos,
                                vehiculosActivos = vehiculosActivos,
                                comunas = viajeViewModel.comunas,
                                cargandoComunas = viajeViewModel.cargandoComunas,
                                errorComunas = viajeViewModel.errorComunas,
                                onReintentarComunas = { viajeViewModel.cargarComunas() },
                                cargando = viajeViewModel.cargando,
                                calculandoRuta = viajeViewModel.estaCalculandoRuta(t.id),
                                estimacionParaVehiculo = { vId ->
                                    viajeViewModel.previsualizarEstimacionParaVehiculo(t, vId)
                                },
                                onEstimarRuta = { origDir, origCom, latO, lngO, destDir, destCom, latD, lngD ->
                                    viajeViewModel.estimarRutaLibre(
                                        origenDireccion = origDir,
                                        origenComuna = origCom,
                                        latOrigen = latO,
                                        lngOrigen = lngO,
                                        destinoDireccion = destDir,
                                        destinoComuna = destCom,
                                        latDestino = latD,
                                        lngDestino = lngD,
                                        tipoVehiculo = viajeViewModel.tipoVehiculoPara(t.vehiculoId)
                                    )
                                },
                                onAsignar = { conductorId, vehiculoId, motivo, onSuccess ->
                                    viajeViewModel.asignarConductor(
                                        trasladoId = t.id,
                                        conductorId = conductorId,
                                        vehiculoId = vehiculoId,
                                        motivo = motivo,
                                        onSuccess = onSuccess
                                    )
                                },
                                onEditarRuta = { origenUbicacion, destinoUbicacion, nuevaFechaInicio, nuevaFechaTermino, nuevoVuelo, motivo, estimacionEditada, onSuccess ->
                                    viajeViewModel.editarRuta(
                                        trasladoId = t.id,
                                        origen = origenUbicacion,
                                        destino = destinoUbicacion,
                                        fechaHoraViaje = nuevaFechaInicio,
                                        fechaHoraTerminoEstimado = nuevaFechaTermino,
                                        numeroVuelo = nuevoVuelo,
                                        motivo = motivo,
                                        estimacionRutaPrevia = estimacionEditada,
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

                if (mostrarSeccionGestion) {
                    Spacer(modifier = Modifier.height(4.dp))

                    val tituloGestion = when (filtroEstado) {
                        FiltroEstadoTraslado.ASIGNADO -> "Traslados asignados (${enGestion.size})"
                        FiltroEstadoTraslado.EN_CURSO -> "Traslados en curso (${enGestion.size})"
                        FiltroEstadoTraslado.FINALIZADO -> "Traslados finalizados (${enGestion.size})"
                        FiltroEstadoTraslado.CANCELADO -> "Traslados cancelados (${enGestion.size})"
                        else -> "Traslados en gestión e historial (${enGestion.size})"
                    }

                    Text(
                        text = tituloGestion,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    if (enGestion.isEmpty()) {
                        Text(
                            text = "No hay traslados en esta categoría.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        enGestion.forEach { t ->
                            TarjetaGestionAdmin(
                                traslado = t,
                                origenDisplay = viajeViewModel.direccionConComuna(t.origen?.direccionSegura, t.origen?.comunaId),
                                destinoDisplay = viajeViewModel.direccionConComuna(t.destino?.direccionSegura, t.destino?.comunaId),
                                pasajerosDisplay = viajeViewModel.descripcionPasajeros(t.pasajeroIds),
                                descripcionConductor = viajeViewModel.descripcionConductorConReputacion(
                                    conductorId = t.conductorId,
                                    promedioFallback = t.promedioCalificacionConductor,
                                    totalFallback = t.totalEvaluacionesConductor
                                ),
                                descripcionVehiculo = viajeViewModel.descripcionVehiculo(t.vehiculoId),
                                conductoresActivos = conductoresActivos,
                                vehiculosActivos = vehiculosActivos,
                                comunas = viajeViewModel.comunas,
                                cargandoComunas = viajeViewModel.cargandoComunas,
                                errorComunas = viajeViewModel.errorComunas,
                                onReintentarComunas = { viajeViewModel.cargarComunas() },
                                cargando = viajeViewModel.cargando,
                                calculandoRuta = viajeViewModel.estaCalculandoRuta(t.id),
                                estimacionParaVehiculo = { vId ->
                                    viajeViewModel.previsualizarEstimacionParaVehiculo(t, vId)
                                },
                                onEstimarRuta = { origDir, origCom, latO, lngO, destDir, destCom, latD, lngD ->
                                    viajeViewModel.estimarRutaLibre(
                                        origenDireccion = origDir,
                                        origenComuna = origCom,
                                        latOrigen = latO,
                                        lngOrigen = lngO,
                                        destinoDireccion = destDir,
                                        destinoComuna = destCom,
                                        latDestino = latD,
                                        lngDestino = lngD,
                                        tipoVehiculo = viajeViewModel.tipoVehiculoPara(t.vehiculoId)
                                    )
                                },
                                onReasignar = { conductorId, vehiculoId, motivo, onSuccess ->
                                    viajeViewModel.asignarConductor(
                                        trasladoId = t.id,
                                        conductorId = conductorId,
                                        vehiculoId = vehiculoId,
                                        motivo = motivo,
                                        onSuccess = onSuccess
                                    )
                                },
                                onEditarRuta = { origenUbicacion, destinoUbicacion, nuevaFechaInicio, nuevaFechaTermino, nuevoVuelo, motivo, estimacionEditada, onSuccess ->
                                    viajeViewModel.editarRuta(
                                        trasladoId = t.id,
                                        origen = origenUbicacion,
                                        destino = destinoUbicacion,
                                        fechaHoraViaje = nuevaFechaInicio,
                                        fechaHoraTerminoEstimado = nuevaFechaTermino,
                                        numeroVuelo = nuevoVuelo,
                                        motivo = motivo,
                                        estimacionRutaPrevia = estimacionEditada,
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
                aviso.trasladoId?.let { id ->
                    navController.navigate("${Routes.DETALLE_VIAJE}/$id")
                }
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
                resolvedAdminVm.limpiarEstado()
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
            cargandoSugerencias = viajeViewModel.cargandoCatalogosVehiculo,
            errorSugerencias = viajeViewModel.errorCatalogosVehiculo,
            onReintentarSugerencias = { viajeViewModel.cargarCatalogosVehiculos() },
            onDismiss = { mostrarDialogoNuevoVehiculo = false },
            onCrear = { tipoTexto, marcaTexto, modeloTexto, patente, anio, color, capacidad, activo, onError ->
                viajeViewModel.crearVehiculo(
                    tipoTexto = tipoTexto,
                    marcaTexto = marcaTexto,
                    modeloTexto = modeloTexto,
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
    origenDisplay: String,
    destinoDisplay: String,
    pasajerosDisplay: String,
    conductoresActivos: List<ConductorDto>,
    vehiculosActivos: List<VehiculoResponse>,
    comunas: List<ComunaDto>,
    cargandoComunas: Boolean,
    errorComunas: String?,
    onReintentarComunas: () -> Unit,
    cargando: Boolean,
    calculandoRuta: Boolean,
    estimacionParaVehiculo: (Long?) -> EstimacionRuta,
    onEstimarRuta: suspend (String, String?, Double?, Double?, String, String?, Double?, Double?) -> EstimacionRuta,
    onAsignar: (Long, Long, String?, () -> Unit) -> Unit,
    onEditarRuta: (UbicacionRequestDto, UbicacionRequestDto, String, String, String?, String?, EstimacionRuta?, () -> Unit) -> Unit,
    onCancelar: (String, () -> Unit) -> Unit,
    onVerDetalle: () -> Unit
) {
    var modoActivo by rememberSaveable(traslado.id) { mutableStateOf(ModoAccionAdmin.NINGUNO) }
    val acciones = remember(traslado.estadoSeguro) {
        TrasladoUiRules.accionesPara("ADMINISTRADOR", traslado.estadoSeguro)
    }

    LaunchedEffect(traslado.estadoSeguro) {
        if ((modoActivo == ModoAccionAdmin.EDITAR_RUTA && !acciones.puedeEditarRuta) ||
            (modoActivo == ModoAccionAdmin.CANCELAR && !acciones.puedeCancelar)
        ) {
            modoActivo = ModoAccionAdmin.NINGUNO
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
                trasladoId = traslado.id,
                estado = traslado.estadoSeguro,
                numeroVuelo = traslado.numeroVuelo
            )

            BloqueRutaResumen(
                origen = origenDisplay,
                destino = destinoDisplay,
                fechaInicio = FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraViaje),
                fechaTermino = FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraTerminoEstimado),
                pasajeros = pasajerosDisplay,
                distanciaKm = traslado.distanciaKm,
                duracionEstimadaMinutos = traslado.duracionEstimadaMinutos,
                montoCalculado = traslado.montoVigente,
                estadoTraslado = traslado.estadoSeguro,
                estadoPago = traslado.estadoPagoNormalizado,
                numeroBoleta = traslado.numeroBoleta,
                fuenteRuta = traslado.fuenteRuta,
                calculandoRuta = calculandoRuta
            )

            when (modoActivo) {
                ModoAccionAdmin.NINGUNO, ModoAccionAdmin.REASIGNAR -> {
                    if (acciones.puedeAsignar) {
                        FormularioAsignarConductorVehiculo(
                            traslado = traslado,
                            conductoresActivos = conductoresActivos,
                            vehiculosActivos = vehiculosActivos,
                            cargando = cargando,
                            esReasignacion = false,
                            estimacionParaVehiculo = estimacionParaVehiculo,
                            calculandoRuta = calculandoRuta,
                            onGuardar = { cId, vId, motivo, onSuccess ->
                                onAsignar(cId, vId, motivo, onSuccess)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (acciones.puedeEditarRuta) {
                            OutlinedButton(
                                onClick = { modoActivo = ModoAccionAdmin.EDITAR_RUTA },
                                enabled = !cargando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Editar Ruta")
                            }
                        }

                        if (acciones.puedeCancelar) {
                            OutlinedButton(
                                onClick = { modoActivo = ModoAccionAdmin.CANCELAR },
                                enabled = !cargando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelar")
                            }
                        }
                    }
                }

                ModoAccionAdmin.EDITAR_RUTA -> {
                    FormularioEditarRutaTraslado(
                        traslado = traslado,
                        comunas = comunas,
                        cargando = cargando,
                        cargandoComunas = cargandoComunas,
                        errorComunas = errorComunas,
                        onReintentarComunas = onReintentarComunas,
                        onEstimarRuta = onEstimarRuta,
                        onGuardar = { origenUbic, destinoUbic, iniIso, finIso, vuelo, motivo, estimacionEditada ->
                            onEditarRuta(origenUbic, destinoUbic, iniIso, finIso, vuelo, motivo, estimacionEditada) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }

                ModoAccionAdmin.CANCELAR -> {
                    FormularioCancelarTrasladoInline(
                        trasladoId = traslado.id,
                        cargando = cargando,
                        onConfirmar = { motivo, limpiarForm ->
                            onCancelar(motivo) {
                                limpiarForm()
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
    origenDisplay: String,
    destinoDisplay: String,
    pasajerosDisplay: String,
    descripcionConductor: String,
    descripcionVehiculo: String,
    conductoresActivos: List<ConductorDto>,
    vehiculosActivos: List<VehiculoResponse>,
    comunas: List<ComunaDto>,
    cargandoComunas: Boolean,
    errorComunas: String?,
    onReintentarComunas: () -> Unit,
    cargando: Boolean,
    calculandoRuta: Boolean,
    estimacionParaVehiculo: (Long?) -> EstimacionRuta,
    onEstimarRuta: suspend (String, String?, Double?, Double?, String, String?, Double?, Double?) -> EstimacionRuta,
    onReasignar: (Long, Long, String?, () -> Unit) -> Unit,
    onEditarRuta: (UbicacionRequestDto, UbicacionRequestDto, String, String, String?, String?, EstimacionRuta?, () -> Unit) -> Unit,
    onCancelar: (String, () -> Unit) -> Unit,
    onVerDetalle: () -> Unit
) {
    var modoActivo by rememberSaveable(traslado.id) { mutableStateOf(ModoAccionAdmin.NINGUNO) }
    val acciones = remember(traslado.estadoSeguro) {
        TrasladoUiRules.accionesPara("ADMINISTRADOR", traslado.estadoSeguro)
    }

    LaunchedEffect(traslado.estadoSeguro) {
        val valido = when (modoActivo) {
            ModoAccionAdmin.NINGUNO -> true
            ModoAccionAdmin.REASIGNAR -> acciones.puedeReasignar
            ModoAccionAdmin.EDITAR_RUTA -> acciones.puedeEditarRuta
            ModoAccionAdmin.CANCELAR -> acciones.puedeCancelar
        }
        if (!valido) {
            modoActivo = ModoAccionAdmin.NINGUNO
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
                trasladoId = traslado.id,
                estado = traslado.estadoSeguro,
                numeroVuelo = traslado.numeroVuelo
            )

            if (traslado.estadoPagoNormalizado != null || traslado.estaEvaluado) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (traslado.estadoPagoNormalizado != null) {
                        BadgeEstadoPago(
                            estadoPago = traslado.estadoPagoNormalizado,
                            numeroBoleta = traslado.numeroBoleta
                        )
                    }
                    if (traslado.estaEvaluado && traslado.calificacion != null) {
                        Text(
                            text = "Calificado: ★ ${traslado.calificacion}/5",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            BloqueRutaResumen(
                origen = origenDisplay,
                destino = destinoDisplay,
                fechaInicio = FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraViaje),
                fechaTermino = FormHelpers.formatearFechaHoraLocal(traslado.fechaHoraTerminoEstimado),
                pasajeros = pasajerosDisplay,
                conductor = descripcionConductor,
                vehiculo = descripcionVehiculo,
                distanciaKm = traslado.distanciaKm,
                duracionEstimadaMinutos = traslado.duracionEstimadaMinutos,
                montoCalculado = traslado.montoVigente,
                estadoTraslado = traslado.estadoSeguro,
                estadoPago = traslado.estadoPagoNormalizado,
                numeroBoleta = traslado.numeroBoleta,
                fuenteRuta = traslado.fuenteRuta,
                calculandoRuta = calculandoRuta
            )

            when (modoActivo) {
                ModoAccionAdmin.NINGUNO -> {
                    if (acciones.puedeReasignar || acciones.puedeEditarRuta) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (acciones.puedeReasignar) {
                                Button(
                                    onClick = { modoActivo = ModoAccionAdmin.REASIGNAR },
                                    enabled = !cargando,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reasignar")
                                }
                            }
                            if (acciones.puedeEditarRuta) {
                                OutlinedButton(
                                    onClick = { modoActivo = ModoAccionAdmin.EDITAR_RUTA },
                                    enabled = !cargando,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Editar Ruta")
                                }
                            }
                        }
                    }

                    if (acciones.puedeCancelar) {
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
                    FormularioAsignarConductorVehiculo(
                        traslado = traslado,
                        conductoresActivos = conductoresActivos,
                        vehiculosActivos = vehiculosActivos,
                        cargando = cargando,
                        esReasignacion = true,
                        estimacionParaVehiculo = estimacionParaVehiculo,
                        calculandoRuta = calculandoRuta,
                        onGuardar = { cId, vId, motivo, onSuccess ->
                            onReasignar(cId, vId, motivo) {
                                onSuccess()
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }

                ModoAccionAdmin.EDITAR_RUTA -> {
                    FormularioEditarRutaTraslado(
                        traslado = traslado,
                        comunas = comunas,
                        cargando = cargando,
                        cargandoComunas = cargandoComunas,
                        errorComunas = errorComunas,
                        onReintentarComunas = onReintentarComunas,
                        onEstimarRuta = onEstimarRuta,
                        onGuardar = { origenUbic, destinoUbic, iniIso, finIso, vuelo, motivo, estimacionEditada ->
                            onEditarRuta(origenUbic, destinoUbic, iniIso, finIso, vuelo, motivo, estimacionEditada) {
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }

                ModoAccionAdmin.CANCELAR -> {
                    FormularioCancelarTrasladoInline(
                        trasladoId = traslado.id,
                        cargando = cargando,
                        onConfirmar = { motivo, limpiarForm ->
                            onCancelar(motivo) {
                                limpiarForm()
                                modoActivo = ModoAccionAdmin.NINGUNO
                            }
                        },
                        onVolver = { modoActivo = ModoAccionAdmin.NINGUNO }
                    )
                }
            }

            val puedePagar = TrasladoUiRules.puedePagarWebpay(
                rol = "ADMINISTRADOR",
                estado = traslado.estadoSeguro,
                estadoPago = traslado.estadoPagoNormalizado,
                modoOffline = false
            )
            val puedeEvaluar = TrasladoUiRules.puedeEvaluarTraslado(
                rol = "ADMINISTRADOR",
                estado = traslado.estadoSeguro,
                evaluado = traslado.estaEvaluado,
                modoOffline = false
            )

            if (puedePagar || puedeEvaluar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (puedePagar) {
                        Button(
                            onClick = onVerDetalle,
                            enabled = !cargando,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (traslado.estadoPagoNormalizado == "RECHAZADO") "Reintentar Webpay"
                                else "Pagar con Webpay"
                            )
                        }
                    }
                    if (puedeEvaluar) {
                        OutlinedButton(
                            onClick = onVerDetalle,
                            enabled = !cargando,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Calificar")
                        }
                    }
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
internal fun DialogoAltaVehiculo(
    tipos: List<TipoVehiculoDto>,
    marcas: List<MarcaVehiculoDto>,
    modelos: List<ModeloVehiculoDto>,
    cargando: Boolean,
    cargandoSugerencias: Boolean = false,
    errorSugerencias: String? = null,
    onReintentarSugerencias: () -> Unit = {},
    onDismiss: () -> Unit,
    onCrear: (
        tipoTexto: String,
        marcaTexto: String,
        modeloTexto: String,
        patente: String,
        anio: Int,
        color: String?,
        capacidadPasajeros: Int,
        activo: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    var tipoTexto by rememberSaveable { mutableStateOf("") }
    var marcaTexto by rememberSaveable { mutableStateOf("") }
    var modeloTexto by rememberSaveable { mutableStateOf("") }
    var patente by rememberSaveable { mutableStateOf("") }
    var anio by rememberSaveable { mutableStateOf(LocalDate.now().year.toString()) }
    var color by rememberSaveable { mutableStateOf("") }
    var capacidad by rememberSaveable { mutableStateOf("4") }
    var activo by rememberSaveable { mutableStateOf(true) }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    val marcasPorId = remember(marcas) { marcas.associateBy { it.id } }

    val tiposSugeridos = remember(tipos, tipoTexto) {
        FormHelpers.filtrarSugerenciasTexto(
            sugerencias = tipos,
            consulta = tipoTexto,
            textoPrincipal = { FormHelpers.etiquetaTipoVehiculo(it) },
            textoExtra = { it.codigo }
        )
    }

    val marcasSugeridas = remember(marcas, marcaTexto) {
        FormHelpers.filtrarSugerenciasTexto(
            sugerencias = marcas,
            consulta = marcaTexto,
            textoPrincipal = { it.nombre.orEmpty() }
        )
    }

    val modelosSugeridos = remember(modelos, marcas, marcaTexto, modeloTexto) {
        FormHelpers.sugerenciasModelosVehiculo(
            modelos = modelos,
            marcas = marcas,
            marcaTexto = marcaTexto,
            modeloTexto = modeloTexto
        )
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
                when {
                    cargandoSugerencias -> {
                        Text(
                            text = "Cargando sugerencias en segundo plano. Puedes escribir los datos libremente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    !errorSugerencias.isNullOrBlank() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No se pudieron cargar las sugerencias; puedes escribir los valores manualmente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onReintentarSugerencias,
                                enabled = !cargando
                            ) {
                                Text("Reintentar")
                            }
                        }
                    }
                    tipos.isEmpty() && marcas.isEmpty() && modelos.isEmpty() -> {
                        Text(
                            text = "Sin catálogos previos: escribe tipo, marca y modelo nuevos y se registrarán automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                CampoTextoConSugerencias(
                    label = "Tipo de vehículo",
                    value = tipoTexto,
                    onValueChange = { tipoTexto = it },
                    suggestions = tiposSugeridos,
                    suggestionLabel = { FormHelpers.etiquetaSugerenciaTipoVehiculo(it) },
                    onSelectSuggestion = { tipoTexto = FormHelpers.etiquetaTipoVehiculo(it) },
                    placeholder = "Ej.: Van, Sedán, Minibús",
                    maxLength = FormHelpers.MAX_TIPO_VEHICULO_LENGTH,
                    enabled = !cargando
                )

                CampoTextoConSugerencias(
                    label = "Marca",
                    value = marcaTexto,
                    onValueChange = { marcaTexto = it },
                    suggestions = marcasSugeridas,
                    suggestionLabel = { it.nombre?.trim()?.ifBlank { null } ?: "Marca #${it.id}" },
                    onSelectSuggestion = { marca ->
                        marcaTexto = FormHelpers.normalizarTextoCatalogo(marca.nombre)
                    },
                    placeholder = "Ej.: Toyota, Mercedes-Benz",
                    maxLength = FormHelpers.MAX_MARCA_VEHICULO_LENGTH,
                    enabled = !cargando
                )

                CampoTextoConSugerencias(
                    label = "Modelo",
                    value = modeloTexto,
                    onValueChange = { modeloTexto = it },
                    suggestions = modelosSugeridos,
                    suggestionLabel = { modelo ->
                        val nombreModelo = modelo.nombre?.trim()?.ifBlank { null } ?: "Modelo #${modelo.id}"
                        val nombreMarca = modelo.marcaId?.let { marcasPorId[it]?.nombre?.trim()?.ifBlank { null } }
                        if (marcaTexto.isBlank() && !nombreMarca.isNullOrBlank()) {
                            "$nombreModelo · $nombreMarca"
                        } else {
                            nombreModelo
                        }
                    },
                    onSelectSuggestion = { modelo ->
                        modeloTexto = FormHelpers.normalizarTextoCatalogo(modelo.nombre)
                        if (marcaTexto.isBlank()) {
                            modelo.marcaId?.let { idMarca ->
                                marcasPorId[idMarca]?.nombre?.let { nombreMarca ->
                                    marcaTexto = FormHelpers.normalizarTextoCatalogo(nombreMarca)
                                }
                            }
                        }
                    },
                    placeholder = "Ej.: Hiace, Sprinter",
                    maxLength = FormHelpers.MAX_MODELO_VEHICULO_LENGTH,
                    enabled = !cargando
                )

                OutlinedTextField(
                    value = patente,
                    onValueChange = { patente = it.uppercase().take(10) },
                    label = { Text("Patente (ej.: ABCD12)") },
                    singleLine = true,
                    enabled = !cargando,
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
                        enabled = !cargando,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = capacidad,
                        onValueChange = { capacidad = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Capacidad") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !cargando,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = color,
                    onValueChange = { color = it.take(30) },
                    label = { Text("Color (opcional)") },
                    singleLine = true,
                    enabled = !cargando,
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
                    val tipoNorm = FormHelpers.normalizarTextoCatalogo(tipoTexto)
                    val marcaNorm = FormHelpers.normalizarTextoCatalogo(marcaTexto)
                    val modeloNorm = FormHelpers.normalizarTextoCatalogo(modeloTexto)
                    val pat = patente.trim().uppercase()
                    val anioInt = anio.trim().toIntOrNull()
                    val capInt = capacidad.trim().toIntOrNull()
                    when {
                        tipoNorm.isBlank() -> errorLocal = "Ingresa o selecciona un tipo de vehículo."
                        tipoNorm.length > FormHelpers.MAX_TIPO_VEHICULO_LENGTH ->
                            errorLocal = "El tipo de vehículo no puede superar ${FormHelpers.MAX_TIPO_VEHICULO_LENGTH} caracteres."
                        marcaNorm.isBlank() -> errorLocal = "Ingresa o selecciona una marca."
                        marcaNorm.length > FormHelpers.MAX_MARCA_VEHICULO_LENGTH ->
                            errorLocal = "La marca no puede superar ${FormHelpers.MAX_MARCA_VEHICULO_LENGTH} caracteres."
                        modeloNorm.isBlank() -> errorLocal = "Ingresa o selecciona un modelo."
                        modeloNorm.length > FormHelpers.MAX_MODELO_VEHICULO_LENGTH ->
                            errorLocal = "El modelo no puede superar ${FormHelpers.MAX_MODELO_VEHICULO_LENGTH} caracteres."
                        pat.isBlank() -> errorLocal = "Ingresa la patente."
                        anioInt == null || anioInt < 1990 || anioInt > 2100 ->
                            errorLocal = "Ingresa un año válido (1990-2100)."
                        capInt == null || capInt <= 0 || capInt > 999 ->
                            errorLocal = "La capacidad de pasajeros debe estar entre 1 y 999."
                        else -> {
                            errorLocal = ""
                            onCrear(
                                tipoNorm,
                                marcaNorm,
                                modeloNorm,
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
