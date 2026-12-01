package com.example.proyectobelmonte1.view

import android.content.Context
import android.location.Address
import android.location.Geocoder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.BandejaAvisosDialog
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BarraBusquedaYFiltrosTraslados
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.CampoTextoConSugerencias
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaFiltrada
import com.example.proyectobelmonte1.view.components.EstadoSugerenciasComunas
import com.example.proyectobelmonte1.view.components.FiltroEstadoTraslado
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import com.example.proyectobelmonte1.view.components.SelectorDropdown
import com.example.proyectobelmonte1.view.components.SelectorFechaHoraRow
import com.example.proyectobelmonte1.view.components.SesionesActivasDialog
import com.example.proyectobelmonte1.view.components.SolicitarPermisoNotificacionesSiCorresponde
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.coroutines.resume

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SolicitanteScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pasajerosSeleccionados by remember { mutableStateOf<List<PasajeroDto>>(emptyList()) }
    var busquedaPasajero by rememberSaveable { mutableStateOf("") }
    var mostrarDialogoNuevoPasajero by rememberSaveable { mutableStateOf(false) }
    var mostrarSesiones by rememberSaveable { mutableStateOf(false) }
    var mostrarAvisos by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    SolicitarPermisoNotificacionesSiCorresponde()

    var fechaSeleccionada by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var horaSeleccionada by remember {
        mutableStateOf<LocalTime?>(LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0))
    }
    var duracionMinutos by rememberSaveable { mutableStateOf("60") }

    var comunaOrigenTexto by rememberSaveable { mutableStateOf("") }
    var comunaOrigenIdSeleccionada by rememberSaveable { mutableStateOf<Long?>(null) }
    var origen by rememberSaveable { mutableStateOf("") }
    var comunaDestinoTexto by rememberSaveable { mutableStateOf("") }
    var comunaDestinoIdSeleccionada by rememberSaveable { mutableStateOf<Long?>(null) }
    var destino by rememberSaveable { mutableStateOf("") }
    var numeroVuelo by rememberSaveable { mutableStateOf("") }
    var mensajeLocal by rememberSaveable { mutableStateOf("") }
    var filtroEstado by rememberSaveable { mutableStateOf(FiltroEstadoTraslado.TODOS) }
    var consultaBusqueda by rememberSaveable { mutableStateOf("") }

    val filtrosDisponibles = remember { TrasladoUiRules.filtrosParaRol("SOLICITANTE") }

    val sugerenciasComunaOrigen = remember(viajeViewModel.comunas, comunaOrigenTexto) {
        FormHelpers.sugerenciasComunas(viajeViewModel.comunas, comunaOrigenTexto)
    }
    val sugerenciasComunaDestino = remember(viajeViewModel.comunas, comunaDestinoTexto) {
        FormHelpers.sugerenciasComunas(viajeViewModel.comunas, comunaDestinoTexto)
    }

    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos()
        viajeViewModel.cargarComunas()
        viajeViewModel.cargarCatalogosPasajero()
    }

    LaunchedEffect(viajeViewModel.mensajeEventId) {
        if (viajeViewModel.mensajeEventId > 0L && viajeViewModel.mensaje.isNotBlank()) {
            snackbarHostState.showSnackbar(viajeViewModel.mensaje)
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
                    text = "Solicitar un traslado",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        viajeViewModel.cargarDatos()
                        if (!viajeViewModel.cargandoComunas) {
                            viajeViewModel.cargarComunas()
                        }
                        if (viajeViewModel.paises.isEmpty() ||
                            viajeViewModel.tiposDocumento.isEmpty() ||
                            viajeViewModel.empresas.isEmpty()
                        ) {
                            viajeViewModel.cargarCatalogosPasajero()
                        }
                    },
                    enabled = !viajeViewModel.cargando
                ) {
                    Text(if (viajeViewModel.cargando) "Actualizando..." else "Actualizar")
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

        Text(
            text = "Completa los datos para registrar tu solicitud de viaje.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pasajeros (${pasajerosSeleccionados.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = {
                            if (viajeViewModel.paises.isEmpty() ||
                                viajeViewModel.tiposDocumento.isEmpty() ||
                                viajeViewModel.empresas.isEmpty()
                            ) {
                                viajeViewModel.cargarCatalogosPasajero()
                            }
                            mostrarDialogoNuevoPasajero = true
                        }
                    ) {
                        Text("+ Nuevo pasajero")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = busquedaPasajero,
                        onValueChange = { busquedaPasajero = it },
                        label = { Text("Buscar pasajero por nombre") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = { viajeViewModel.buscarPasajeros("NOMBRE", busquedaPasajero) },
                        enabled = busquedaPasajero.isNotBlank() && !viajeViewModel.cargando
                    ) {
                        Text("Buscar")
                    }
                }

                if (pasajerosSeleccionados.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pasajerosSeleccionados.forEach { p ->
                            val nombre = p.nombreCompleto?.ifBlank { null } ?: "Pasajero #${p.idPasajero}"
                            InputChip(
                                selected = true,
                                onClick = {
                                    pasajerosSeleccionados = pasajerosSeleccionados.filterNot { it.idPasajero == p.idPasajero }
                                },
                                label = { Text("$nombre (#${p.idPasajero})") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Quitar pasajero",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Busca y selecciona al menos un pasajero o crea uno nuevo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (viajeViewModel.pasajerosEncontrados.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Resultados de búsqueda:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        viajeViewModel.pasajerosEncontrados.take(6).forEach { p ->
                            val yaSeleccionado = pasajerosSeleccionados.any { it.idPasajero == p.idPasajero }
                            val etiqueta = buildString {
                                append(if (yaSeleccionado) "✓ " else "+ ")
                                append(p.nombreCompleto?.ifBlank { null } ?: "Pasajero #${p.idPasajero}")
                                if (!p.empresa.isNullOrBlank()) append(" (${p.empresa})")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!yaSeleccionado) {
                                        pasajerosSeleccionados = pasajerosSeleccionados + p
                                    }
                                },
                                enabled = !yaSeleccionado,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(etiqueta)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Fecha y hora del traslado",
                    style = MaterialTheme.typography.titleMedium
                )

                SelectorFechaHoraRow(
                    fechaSeleccionada = fechaSeleccionada,
                    horaSeleccionada = horaSeleccionada,
                    onFechaChange = { fechaSeleccionada = it },
                    onHoraChange = { horaSeleccionada = it },
                    enabled = !viajeViewModel.cargando
                )

                OutlinedTextField(
                    value = duracionMinutos,
                    onValueChange = { duracionMinutos = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Duración estimada (minutos)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Origen y Destino",
                    style = MaterialTheme.typography.titleMedium
                )

                EstadoSugerenciasComunas(
                    comunasVacias = viajeViewModel.comunas.isEmpty(),
                    cargandoComunas = viajeViewModel.cargandoComunas,
                    errorComunas = viajeViewModel.errorComunas,
                    habilitarReintento = !viajeViewModel.cargando,
                    onReintentar = { viajeViewModel.cargarComunas() }
                )

                CampoTextoConSugerencias(
                    label = "Comuna de origen",
                    value = comunaOrigenTexto,
                    onValueChange = {
                        comunaOrigenTexto = it
                        comunaOrigenIdSeleccionada = null
                    },
                    suggestions = sugerenciasComunaOrigen,
                    suggestionLabel = { FormHelpers.etiquetaComuna(it) },
                    onSelectSuggestion = {
                        comunaOrigenTexto = FormHelpers.normalizarTextoCatalogo(it.nombreComuna)
                        comunaOrigenIdSeleccionada = it.idComuna
                    },
                    placeholder = "Ej.: Providencia, Las Condes",
                    maxLength = FormHelpers.MAX_COMUNA_LENGTH,
                    enabled = !viajeViewModel.cargando
                )

                OutlinedTextField(
                    value = origen,
                    onValueChange = { origen = it },
                    label = { Text("Dirección de origen") },
                    placeholder = { Text("Ej.: Av. Providencia 1234, Santiago") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                CampoTextoConSugerencias(
                    label = "Comuna de destino",
                    value = comunaDestinoTexto,
                    onValueChange = {
                        comunaDestinoTexto = it
                        comunaDestinoIdSeleccionada = null
                    },
                    suggestions = sugerenciasComunaDestino,
                    suggestionLabel = { FormHelpers.etiquetaComuna(it) },
                    onSelectSuggestion = {
                        comunaDestinoTexto = FormHelpers.normalizarTextoCatalogo(it.nombreComuna)
                        comunaDestinoIdSeleccionada = it.idComuna
                    },
                    placeholder = "Ej.: Pudahuel, Santiago",
                    maxLength = FormHelpers.MAX_COMUNA_LENGTH,
                    enabled = !viajeViewModel.cargando
                )

                OutlinedTextField(
                    value = destino,
                    onValueChange = { destino = it },
                    label = { Text("Dirección de destino") },
                    placeholder = { Text("Ej.: Aeropuerto Pudahuel, Santiago") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = numeroVuelo,
                    onValueChange = { numeroVuelo = it.take(FormHelpers.MAX_NUMERO_VUELO_LENGTH) },
                    label = { Text("Número de vuelo (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Button(
                    onClick = {
                        val ids = pasajerosSeleccionados.map { it.idPasajero }.distinct()
                        val cOrigen = FormHelpers.normalizarTextoCatalogo(comunaOrigenTexto)
                        val cDestino = FormHelpers.normalizarTextoCatalogo(comunaDestinoTexto)
                        val minutos = duracionMinutos.trim().toLongOrNull() ?: 0L
                        val fechaSel = fechaSeleccionada
                        val horaSel = horaSeleccionada
                        val fechasIso = if (fechaSel != null && horaSel != null) {
                            FormHelpers.construirRangoIsoConOffset(fechaSel, horaSel, minutos)
                        } else {
                            null
                        }

                        val errorFechaHora = FormHelpers.validarFechaHoraFutura(fechaSel, horaSel)

                        when {
                            ids.isEmpty() -> mensajeLocal = "Selecciona o crea al menos un pasajero."
                            cOrigen.isBlank() || cDestino.isBlank() ->
                                mensajeLocal = "Ingresa o selecciona las comunas de origen y destino."
                            cOrigen.length > FormHelpers.MAX_COMUNA_LENGTH ||
                                cDestino.length > FormHelpers.MAX_COMUNA_LENGTH ->
                                mensajeLocal = "El nombre de la comuna no puede superar ${FormHelpers.MAX_COMUNA_LENGTH} caracteres."
                            origen.isBlank() || destino.isBlank() ->
                                mensajeLocal = "Completa las direcciones de origen y destino."
                            fechaSel == null || horaSel == null ->
                                mensajeLocal = "Selecciona fecha y hora del traslado."
                            errorFechaHora != null ->
                                mensajeLocal = errorFechaHora
                            fechasIso == null ->
                                mensajeLocal = "La duración estimada debe ser mayor a 0 minutos."
                            else -> {
                                scope.launch {
                                    mensajeLocal = "Buscando coordenadas opcionales..."
                                    val coordsOrigen = buscarCoordenadas(context, origen.trim())
                                    val coordsDestino = buscarCoordenadas(context, destino.trim())

                                    viajeViewModel.crearTraslado(
                                        comunaOrigenTexto = cOrigen,
                                        origenDireccion = origen.trim(),
                                        latOrigen = coordsOrigen?.first,
                                        lngOrigen = coordsOrigen?.second,
                                        comunaDestinoTexto = cDestino,
                                        destinoDireccion = destino.trim(),
                                        latDestino = coordsDestino?.first,
                                        lngDestino = coordsDestino?.second,
                                        fechaHoraViaje = fechasIso.first,
                                        fechaHoraTerminoEstimado = fechasIso.second,
                                        pasajeroIds = ids,
                                        numeroVuelo = FormHelpers.sanitizarNumeroVuelo(numeroVuelo),
                                        comunaOrigenIdPreferida = comunaOrigenIdSeleccionada,
                                        comunaDestinoIdPreferida = comunaDestinoIdSeleccionada,
                                        onSuccess = {
                                            pasajerosSeleccionados = emptyList()
                                            busquedaPasajero = ""
                                            comunaOrigenTexto = ""
                                            comunaOrigenIdSeleccionada = null
                                            origen = ""
                                            comunaDestinoTexto = ""
                                            comunaDestinoIdSeleccionada = null
                                            destino = ""
                                            numeroVuelo = ""
                                            mensajeLocal = ""
                                        }
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !viajeViewModel.cargando
                ) {
                    if (viajeViewModel.cargando) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Guardar y Enviar Solicitud")
                    }
                }

                val mensajeMostrar = mensajeLocal.ifBlank { viajeViewModel.mensaje }

                if (mensajeMostrar.isNotBlank()) {
                    Text(
                        text = mensajeMostrar,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Text(
            text = "Mis solicitudes",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        val lista = viajeViewModel.traslados
        val usandoOffline = lista.isEmpty() && viajeViewModel.viajesLocales.isNotEmpty()
        BannerCacheOffline(
            visible = viajeViewModel.usandoCacheOffline || usandoOffline,
            cargando = viajeViewModel.cargando,
            onReintentar = {
                viajeViewModel.cargarDatos()
                if (viajeViewModel.comunas.isEmpty()) viajeViewModel.cargarComunas()
            }
        )

        val conteosFiltros = remember(lista, viajeViewModel.viajesLocales, usandoOffline) {
            if (!usandoOffline) {
                TrasladoUiRules.contarPorFiltroRemoto(lista, filtrosDisponibles, "SOLICITANTE")
            } else {
                TrasladoUiRules.contarPorFiltroLocal(viajeViewModel.viajesLocales, filtrosDisponibles, "SOLICITANTE")
            }
        }

        if (lista.isNotEmpty() || viajeViewModel.viajesLocales.isNotEmpty()) {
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

        if (lista.isEmpty() && viajeViewModel.viajesLocales.isEmpty()) {
            EstadoListaVaciaConAccion(
                titulo = if (viajeViewModel.cargando) "Cargando solicitudes..." else "Sin solicitudes registradas",
                descripcion = if (viajeViewModel.cargando) {
                    "Consultando tus traslados en el servidor."
                } else {
                    "Todavía no tienes solicitudes guardadas o no se pudo sincronizar el listado."
                },
                etiquetaAccion = "Reintentar",
                cargando = viajeViewModel.cargando,
                onAccion = { viajeViewModel.cargarDatos() }
            )
        } else if (lista.isNotEmpty()) {
            val listaFiltrada = remember(
                lista,
                filtroEstado,
                consultaBusqueda,
                viajeViewModel.comunas,
                viajeViewModel.vehiculos
            ) {
                TrasladoUiRules.filtrarTrasladosRemotos(
                    traslados = lista,
                    filtro = filtroEstado,
                    consulta = consultaBusqueda,
                    rol = "SOLICITANTE",
                    pasajerosText = { viajeViewModel.descripcionPasajeros(it.pasajeroIds) },
                    comunaNombre = { viajeViewModel.nombreComuna(it) },
                    vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
                    conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
                )
            }

            if (listaFiltrada.isEmpty()) {
                EstadoListaVaciaFiltrada(
                    mensaje = "No se encontraron solicitudes con el filtro o búsqueda actual.",
                    hayFiltrosActivos = hayFiltrosActivos,
                    onLimpiarFiltros = {
                        filtroEstado = FiltroEstadoTraslado.TODOS
                        consultaBusqueda = ""
                    }
                )
            } else {
                listaFiltrada.forEach { t ->
                    TarjetaSolicitudSolicitante(
                        trasladoId = t.id,
                        origen = viajeViewModel.direccionConComuna(t.origen?.direccionSegura, t.origen?.comunaId),
                        destino = viajeViewModel.direccionConComuna(t.destino?.direccionSegura, t.destino?.comunaId),
                        pasajeros = viajeViewModel.descripcionPasajeros(t.pasajeroIds),
                        fechaHora = FormHelpers.formatearFechaHoraLocal(t.fechaHoraViaje),
                        fechaTermino = FormHelpers.formatearFechaHoraLocal(t.fechaHoraTerminoEstimado),
                        numeroVuelo = t.numeroVuelo,
                        conductor = t.conductorId?.let {
                            viajeViewModel.descripcionConductorConReputacion(
                                conductorId = it,
                                promedioFallback = t.promedioCalificacionConductor,
                                totalFallback = t.totalEvaluacionesConductor
                            )
                        },
                        vehiculo = t.vehiculoId?.let { viajeViewModel.descripcionVehiculo(it) },
                        estado = t.estadoSeguro,
                        evaluado = t.estaEvaluado,
                        calificacion = t.calificacion,
                        cargando = viajeViewModel.cargando,
                        onVerDetalle = { navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}") },
                        onCancelar = { motivo, onSuccess ->
                            viajeViewModel.cancelarTraslado(
                                trasladoId = t.id,
                                motivo = motivo,
                                onSuccess = onSuccess
                            )
                        }
                    )
                }
            }
        } else {
            val localesFiltrados = remember(
                viajeViewModel.viajesLocales,
                filtroEstado,
                consultaBusqueda,
                viajeViewModel.vehiculos
            ) {
                TrasladoUiRules.filtrarViajesLocales(
                    viajes = viajeViewModel.viajesLocales,
                    filtro = filtroEstado,
                    consulta = consultaBusqueda,
                    rol = "SOLICITANTE",
                    vehiculoText = { id -> id?.let { viajeViewModel.descripcionVehiculo(it) } },
                    conductorText = { id -> id?.let { viajeViewModel.descripcionConductor(it) } }
                )
            }

            if (localesFiltrados.isEmpty()) {
                EstadoListaVaciaFiltrada(
                    mensaje = "No hay solicitudes en caché que coincidan con el filtro.",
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
                                vehiculo = v.vehiculoId?.let { viajeViewModel.descripcionVehiculo(it) }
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
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        )
    }

    if (mostrarDialogoNuevoPasajero) {
        DialogoAltaPasajero(
            paises = viajeViewModel.paises,
            tiposDocumento = viajeViewModel.tiposDocumento,
            empresas = viajeViewModel.empresas,
            cargando = viajeViewModel.cargando,
            onDismiss = { mostrarDialogoNuevoPasajero = false },
            onCrear = { nombre, paisId, tipoDocId, numDoc, email, tel, empresaId, onError ->
                viajeViewModel.crearPasajero(
                    nombreCompleto = nombre,
                    paisDocumentoId = paisId,
                    tipoDocumentoId = tipoDocId,
                    numeroDocumento = numDoc,
                    email = email,
                    telefono = tel,
                    empresaId = empresaId,
                    onSuccess = { nuevo ->
                        if (pasajerosSeleccionados.none { it.idPasajero == nuevo.idPasajero }) {
                            pasajerosSeleccionados = pasajerosSeleccionados + nuevo
                        }
                        mostrarDialogoNuevoPasajero = false
                    },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun TarjetaSolicitudSolicitante(
    trasladoId: Long,
    origen: String,
    destino: String,
    pasajeros: String,
    fechaHora: String,
    fechaTermino: String,
    numeroVuelo: String?,
    conductor: String?,
    vehiculo: String?,
    estado: String,
    evaluado: Boolean = false,
    calificacion: Int? = null,
    cargando: Boolean,
    onVerDetalle: () -> Unit,
    onCancelar: (String, () -> Unit) -> Unit
) {
    var mostrandoCancelacion by rememberSaveable(trasladoId) { mutableStateOf(false) }
    val acciones = remember(estado) { TrasladoUiRules.accionesPara("SOLICITANTE", estado) }
    val puedeEvaluar = remember(estado, evaluado) {
        TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", estado, evaluado, modoOffline = false)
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
                pasajeros = pasajeros,
                conductor = conductor,
                vehiculo = vehiculo
            )

            if (evaluado && calificacion != null) {
                Text(
                    text = "Servicio calificado: ★ $calificacion / 5",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else if (puedeEvaluar) {
                Button(
                    onClick = onVerDetalle,
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Calificar servicio y conductor")
                }
            }

            OutlinedButton(
                onClick = onVerDetalle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver Historial y Detalle")
            }

            if (acciones.puedeCancelar) {
                if (!mostrandoCancelacion) {
                    OutlinedButton(
                        onClick = { mostrandoCancelacion = true },
                        enabled = !cargando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar solicitud")
                    }
                } else {
                    FormularioCancelarTrasladoInline(
                        trasladoId = trasladoId,
                        cargando = cargando,
                        titulo = "Cancelar solicitud",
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
        }
    }
}

@Composable
private fun DialogoAltaPasajero(
    paises: List<PaisDto>,
    tiposDocumento: List<TipoDocumentoDto>,
    empresas: List<EmpresaResumenDto>,
    cargando: Boolean,
    onDismiss: () -> Unit,
    onCrear: (
        nombreCompleto: String,
        paisId: Long,
        tipoDocumentoId: Long,
        numeroDocumento: String,
        email: String,
        telefono: String,
        empresaId: Long,
        onError: (String) -> Unit
    ) -> Unit
) {
    var nombreCompleto by rememberSaveable { mutableStateOf("") }
    var paisId by rememberSaveable { mutableStateOf<Long?>(null) }
    var tipoDocumentoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var numeroDocumento by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var empresaId by rememberSaveable { mutableStateOf<Long?>(null) }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(paises) {
        paisId = FormHelpers.resolverIdSeleccionado(paisId, paises.map { it.idPais })
    }
    LaunchedEffect(tiposDocumento) {
        tipoDocumentoId = FormHelpers.resolverIdSeleccionado(
            tipoDocumentoId,
            tiposDocumento.map { it.idTipoDocumento }
        )
    }
    LaunchedEffect(empresas) {
        empresaId = FormHelpers.resolverIdSeleccionado(empresaId, empresas.map { it.idEmpresa })
    }

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text("Alta rápida de pasajero") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nombreCompleto,
                    onValueChange = { nombreCompleto = it },
                    label = { Text("Nombre completo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SelectorDropdown(
                    label = "País del documento",
                    items = paises,
                    selectedItem = paises.find { it.idPais == paisId },
                    itemLabel = { it.nombrePais },
                    onSelect = { paisId = it.idPais },
                    emptyText = "Cargando países...",
                    enabled = !cargando
                )

                SelectorDropdown(
                    label = "Tipo de documento",
                    items = tiposDocumento,
                    selectedItem = tiposDocumento.find { it.idTipoDocumento == tipoDocumentoId },
                    itemLabel = { td ->
                        if (!td.descripcion.isNullOrBlank()) "${td.codigoTipo} · ${td.descripcion}" else td.codigoTipo
                    },
                    onSelect = { tipoDocumentoId = it.idTipoDocumento },
                    emptyText = "Cargando tipos...",
                    enabled = !cargando
                )

                OutlinedTextField(
                    value = numeroDocumento,
                    onValueChange = { numeroDocumento = it },
                    label = { Text("Número de documento (RUT/Pasaporte)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it },
                    label = { Text("Teléfono") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SelectorDropdown(
                    label = "Empresa",
                    items = empresas,
                    selectedItem = empresas.find { it.idEmpresa == empresaId },
                    itemLabel = { "${it.razonSocial} (${it.rutEmpresa})" },
                    onSelect = { empresaId = it.idEmpresa },
                    emptyText = "Cargando empresas...",
                    enabled = !cargando
                )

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
                    val pId = paisId
                    val tdId = tipoDocumentoId
                    val empId = empresaId
                    when {
                        nombreCompleto.isBlank() -> errorLocal = "Ingresa el nombre completo."
                        pId == null -> errorLocal = "Selecciona el país del documento."
                        tdId == null -> errorLocal = "Selecciona el tipo de documento."
                        numeroDocumento.isBlank() -> errorLocal = "Ingresa el número de documento."
                        email.isBlank() -> errorLocal = "Ingresa el correo electrónico."
                        telefono.isBlank() -> errorLocal = "Ingresa el teléfono."
                        empId == null -> errorLocal = "Selecciona una empresa."
                        else -> {
                            errorLocal = ""
                            onCrear(
                                nombreCompleto.trim(),
                                pId,
                                tdId,
                                numeroDocumento.trim(),
                                email.trim(),
                                telefono.trim(),
                                empId
                            ) { err ->
                                errorLocal = err
                            }
                        }
                    }
                },
                enabled = !cargando
            ) {
                Text("Crear pasajero")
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

@Suppress("DEPRECATION")
private suspend fun buscarCoordenadas(
    context: Context,
    direccion: String
): Pair<Double, Double>? {
    if (!Geocoder.isPresent()) return null
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale("es", "CL"))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(
                        direccion,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                val first = addresses.firstOrNull()
                                if (continuation.isActive) {
                                    continuation.resume(first?.let { Pair(it.latitude, it.longitude) })
                                }
                            }
                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) continuation.resume(null)
                            }
                        }
                    )
                }
            } else {
                val list = geocoder.getFromLocationName(direccion, 1)
                list?.firstOrNull()?.let { Pair(it.latitude, it.longitude) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
