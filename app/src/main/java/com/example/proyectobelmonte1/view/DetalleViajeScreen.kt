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
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.view.components.BadgeReputacionConductor
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.FormularioAsignarConductorVehiculo
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import com.example.proyectobelmonte1.view.components.FormularioEditarRutaTraslado
import com.example.proyectobelmonte1.view.components.ItemHistorialTimeline
import com.example.proyectobelmonte1.view.components.TarjetaEvaluacionTraslado
import com.example.proyectobelmonte1.view.components.TarjetaPagoWebpay
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.view.components.WebpayBrowserLauncher
import com.example.proyectobelmonte1.view.components.abrirNavegacionGpsExterna
import com.example.proyectobelmonte1.view.components.abrirRutaCompletaMaps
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var mensajePrecision by rememberSaveable(viajeId) { mutableStateOf("") }
    var modoAccion by rememberSaveable(viajeId) { mutableStateOf(ModoAccionDetalle.NINGUNO) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viajeId) {
        viajeViewModel.limpiarErrorPagoWebpay()
        viajeViewModel.limpiarErrorEvaluacion()
        viajeViewModel.cargarDetalle(viajeId)
    }

    var primerResumeConsumido by remember(viajeId) { mutableStateOf(false) }

    // Al volver desde Chrome Custom Tabs / navegador de Webpay, confirma automáticamente el pago;
    // en cualquier otro regreso a primer plano, refresca detalle, cobro, evaluación y lectura de avisos.
    DisposableEffect(lifecycleOwner, viajeId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pendiente = viajeViewModel.pagoWebpayPendiente
                if (pendiente != null &&
                    pendiente.trasladoId == viajeId &&
                    pendiente.navegadorAbierto &&
                    !pendiente.confirmacionAutomaticaIntentada &&
                    !viajeViewModel.procesandoPagoWebpay
                ) {
                    viajeViewModel.confirmarPagoWebpay(trasladoId = viajeId, cancelado = false)
                } else if (primerResumeConsumido) {
                    viajeViewModel.cargarDetalle(viajeId)
                }
                primerResumeConsumido = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

    LaunchedEffect(
        traslado?.id,
        traslado?.origen?.direccion,
        traslado?.origen?.comunaId,
        traslado?.destino?.direccion,
        traslado?.destino?.comunaId,
        traslado?.vehiculoId,
        viajeViewModel.comunas.size,
        viajeViewModel.vehiculos.size
    ) {
        traslado?.let { viajeViewModel.asegurarEstimacionRuta(it) }
    }

    val calculandoRutaDetalle = viajeViewModel.estaCalculandoRuta(viajeId)

    val rolEfectivo = userRole.ifBlank { viajeViewModel.rolUsuarioActual }
    val esAdministrador = TrasladoUiRules.normalizarRol(rolEfectivo) == "ADMINISTRADOR"

    val datos = remember(
        traslado,
        viajeLocal,
        viajeViewModel.comunas,
        viajeViewModel.vehiculos,
        viajeViewModel.conductoresActivos,
        viajeViewModel.reputacionConductores
    ) {
        TrasladoUiRules.resolverDetalleTraslado(
            traslado = traslado,
            viajeLocal = viajeLocal,
            direccionConComuna = { dir, comunaId -> viajeViewModel.direccionConComuna(dir, comunaId) },
            descripcionPasajeros = { ids -> viajeViewModel.descripcionPasajeros(ids) },
            descripcionConductor = { id -> viajeViewModel.descripcionConductor(id) },
            descripcionVehiculo = { id -> viajeViewModel.descripcionVehiculo(id) },
            reputacionConductor = { cId, prom, tot ->
                viajeViewModel.reputacionConductorPara(cId, prom, tot)
            }
        )
    }

    val modoOfflineDetalle = datos.desdeCacheOffline || viajeViewModel.usandoCacheOffline
    val acciones = remember(rolEfectivo, datos.estado, modoOfflineDetalle) {
        TrasladoUiRules.accionesEfectivas(rolEfectivo, datos.estado, modoOfflineDetalle)
    }

    val conductoresActivos = viajeViewModel.conductoresActivos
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
                            vehiculo = datos.vehiculo,
                            distanciaKm = datos.distanciaKm,
                            duracionEstimadaMinutos = datos.duracionEstimadaMinutos,
                            montoCalculado = datos.montoVigente,
                            estadoTraslado = datos.estado,
                            estadoPago = datos.estadoPago,
                            numeroBoleta = datos.numeroBoleta,
                            fuenteRuta = datos.fuenteRuta,
                            calculandoRuta = calculandoRutaDetalle
                        )

                        if (datos.conductorId != null &&
                            datos.promedioCalificacionConductor != null &&
                            (datos.totalEvaluacionesConductor ?: 0) > 0
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Calificación del conductor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                BadgeReputacionConductor(
                                    promedio = datos.promedioCalificacionConductor,
                                    totalEvaluaciones = datos.totalEvaluacionesConductor
                                )
                            }
                        }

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

                            OutlinedButton(
                                onClick = {
                                    abrirRutaCompletaMaps(
                                        context = context,
                                        origenDireccion = datos.origenDisplay,
                                        latOrigen = datos.latOrigen,
                                        lngOrigen = datos.lngOrigen,
                                        destinoDireccion = datos.destinoDisplay,
                                        latDestino = datos.latDestino,
                                        lngDestino = datos.lngDestino
                                    ) { msg -> mensajePrecision = msg }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Ver Ruta Completa (Origen → Destino)")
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
                                    estimacionParaVehiculo = { vId ->
                                        viajeViewModel.previsualizarEstimacionParaVehiculo(traslado, vId)
                                    },
                                    calculandoRuta = calculandoRutaDetalle,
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
                                    cargandoComunas = viajeViewModel.cargandoComunas,
                                    errorComunas = viajeViewModel.errorComunas,
                                    onReintentarComunas = { viajeViewModel.cargarComunas() },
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
                                            tipoVehiculo = viajeViewModel.tipoVehiculoPara(traslado.vehiculoId)
                                        )
                                    },
                                    onGuardar = { origenUbic, destinoUbic, iniIso, finIso, vuelo, motivo, estimacionEditada ->
                                        viajeViewModel.editarRuta(
                                            trasladoId = traslado.id,
                                            origen = origenUbic,
                                            destino = destinoUbic,
                                            fechaHoraViaje = iniIso,
                                            fechaHoraTerminoEstimado = finIso,
                                            numeroVuelo = vuelo,
                                            motivo = motivo,
                                            estimacionRutaPrevia = estimacionEditada,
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

            // --- CU-13: PAGO CON WEBPAY INTEGRACIÓN Y BOLETA ---
            if (traslado != null || viajeLocal != null) {
                TarjetaPagoWebpay(
                    trasladoId = viajeId,
                    estadoTraslado = datos.estado,
                    esAdministrador = esAdministrador,
                    modoOffline = modoOfflineDetalle,
                    estadoPago = datos.estadoPago,
                    numeroBoleta = datos.numeroBoleta,
                    fechaPago = datos.fechaPago,
                    montoPago = datos.montoPago,
                    metodoPago = datos.metodoPago,
                    montoCalculado = datos.montoVigente,
                    distanciaKm = datos.distanciaKm,
                    duracionEstimadaMinutos = datos.duracionEstimadaMinutos,
                    fuenteRuta = datos.fuenteRuta,
                    calculandoRuta = calculandoRutaDetalle,
                    pagoPendiente = viajeViewModel.pagoWebpayPendiente?.takeIf { it.trasladoId == viajeId },
                    procesando = viajeViewModel.procesandoPagoWebpay,
                    errorMensaje = viajeViewModel.errorPagoWebpay,
                    onRecalcularRuta = if (traslado != null && !modoOfflineDetalle) {
                        { viajeViewModel.asegurarEstimacionRuta(traslado, forzar = true) }
                    } else {
                        null
                    },
                    onIniciarPago = { monto ->
                        viajeViewModel.iniciarPagoWebpay(
                            trasladoId = viajeId,
                            monto = monto,
                            onUrlLista = { url ->
                                val token = viajeViewModel.pagoWebpayPendiente
                                    ?.takeIf { it.trasladoId == viajeId }
                                    ?.token
                                val apertura = WebpayBrowserLauncher.abrirUrlWebpay(context, url, token)
                                if (apertura.isSuccess) {
                                    viajeViewModel.marcarWebpayNavegadorAbierto(viajeId)
                                } else {
                                    mensajePrecision = apertura.exceptionOrNull()?.message
                                        ?: "No se pudo abrir Chrome Custom Tabs. Usa los botones de confirmación controlada."
                                }
                            }
                        )
                    },
                    onAbrirWebpayNuevamente = { url ->
                        val token = viajeViewModel.pagoWebpayPendiente
                            ?.takeIf { it.trasladoId == viajeId }
                            ?.token
                        val apertura = WebpayBrowserLauncher.abrirUrlWebpay(context, url, token)
                        if (apertura.isSuccess) {
                            viajeViewModel.marcarWebpayNavegadorAbierto(viajeId)
                        } else {
                            mensajePrecision = apertura.exceptionOrNull()?.message
                                ?: "No se pudo abrir Chrome Custom Tabs."
                        }
                    },
                    onConfirmarPago = { cancelado ->
                        viajeViewModel.confirmarPagoWebpay(
                            trasladoId = viajeId,
                            cancelado = cancelado
                        )
                    },
                    onDescartarPendiente = { viajeViewModel.cancelarFlujoWebpayLocal() },
                    onLimpiarError = { viajeViewModel.limpiarErrorPagoWebpay() }
                )

                // --- CU-14: CALIFICAR SERVICIO Y CONDUCTOR EN TRASLADOS FINALIZADOS ---
                TarjetaEvaluacionTraslado(
                    trasladoId = viajeId,
                    estadoTraslado = datos.estado,
                    rolUsuario = rolEfectivo,
                    modoOffline = modoOfflineDetalle,
                    evaluado = datos.evaluado,
                    calificacionActual = datos.calificacion,
                    comentarioActual = datos.comentarioEvaluacion,
                    fechaEvaluacion = datos.fechaEvaluacion,
                    conductorNombre = datos.conductor,
                    promedioConductor = datos.promedioCalificacionConductor,
                    totalEvaluacionesConductor = datos.totalEvaluacionesConductor,
                    enviando = viajeViewModel.enviandoEvaluacion,
                    errorMensaje = viajeViewModel.errorEvaluacion,
                    onEnviarEvaluacion = { calificacion, comentario ->
                        viajeViewModel.evaluarTraslado(
                            trasladoId = viajeId,
                            calificacion = calificacion,
                            comentario = comentario
                        )
                    },
                    onLimpiarError = { viajeViewModel.limpiarErrorEvaluacion() }
                )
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
