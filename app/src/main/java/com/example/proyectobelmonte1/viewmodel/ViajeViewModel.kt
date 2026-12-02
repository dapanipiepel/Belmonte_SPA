package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.NotificacionesRepository
import com.example.proyectobelmonte1.data.PagoWebpayRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.fcm.FcmNotificationEventBus
import com.example.proyectobelmonte1.data.fcm.ParsedFcmNotification
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.ruta.Coordenadas
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.data.ruta.FuenteEstimacionRuta
import com.example.proyectobelmonte1.data.ruta.RutaEstimacionService
import com.example.proyectobelmonte1.data.ruta.RutaTarifaCalculator
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.di.AppContainer
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.model.AvisoNotificacion
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.ReputacionConductor
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * Estado estrictamente en memoria de una transacción Webpay iniciada y pendiente de confirmación.
 * El [token] es transitorio: nunca se persiste en Room/DataStore ni se expone en logs o UI.
 */
data class PagoWebpayPendiente(
    val trasladoId: Long,
    val monto: BigDecimal,
    val buyOrder: String,
    val sessionId: String,
    val url: String,
    val token: String,
    val ambiente: String,
    val navegadorAbierto: Boolean = false,
    val confirmacionAutomaticaIntentada: Boolean = false
) {
    override fun toString(): String {
        return "PagoWebpayPendiente(trasladoId=$trasladoId, monto=$monto, buyOrder=$buyOrder, " +
            "sessionId=[REDACTED], url=${url.substringBefore('?')}, token=[REDACTED], " +
            "ambiente=$ambiente, navegadorAbierto=$navegadorAbierto)"
    }
}

class ViajeViewModel(
    application: Application,
    private val sessionManager: SessionManager,
    private val viajeRepository: ViajeRepository,
    private val vehiculoRepository: VehiculoRepository?,
    private val catalogoRepository: CatalogoRepository?,
    private val notificacionesRepository: NotificacionesRepository? = null,
    private val pagoWebpayRepository: PagoWebpayRepository? = null,
    private val rutaEstimacionService: RutaEstimacionService? = null
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        container = AppContainerProvider.get(application)
    )

    internal constructor(
        application: Application,
        container: AppContainer
    ) : this(
        application = application,
        sessionManager = container.sessionManager,
        viajeRepository = container.viajeRepository,
        vehiculoRepository = container.vehiculoRepository,
        catalogoRepository = container.catalogoRepository,
        notificacionesRepository = container.notificacionesRepository,
        pagoWebpayRepository = container.pagoWebpayRepository,
        rutaEstimacionService = container.rutaEstimacionService
    )

    var traslados by mutableStateOf<List<TrasladoResponse>>(emptyList())
        private set

    var trasladoDetalle by mutableStateOf<TrasladoResponse?>(null)
        private set

    var viajesLocales by mutableStateOf<List<Viaje>>(emptyList())
        private set

    var vehiculos by mutableStateOf<List<VehiculoResponse>>(emptyList())
        private set

    var comunas by mutableStateOf<List<ComunaDto>>(emptyList())
        private set

    var cargandoComunas by mutableStateOf(false)
        private set

    var errorComunas by mutableStateOf<String?>(null)
        private set

    private var comunasJob: Job? = null
    private var comunasSeq: Long = 0L

    var empresas by mutableStateOf<List<EmpresaResumenDto>>(emptyList())
        private set

    var paises by mutableStateOf<List<PaisDto>>(emptyList())
        private set

    var tiposDocumento by mutableStateOf<List<TipoDocumentoDto>>(emptyList())
        private set

    var tiposVehiculo by mutableStateOf<List<TipoVehiculoDto>>(emptyList())
        private set

    var marcasVehiculo by mutableStateOf<List<MarcaVehiculoDto>>(emptyList())
        private set

    var modelosVehiculo by mutableStateOf<List<ModeloVehiculoDto>>(emptyList())
        private set

    var cargandoCatalogosVehiculo by mutableStateOf(false)
        private set

    var errorCatalogosVehiculo by mutableStateOf<String?>(null)
        private set

    private var catalogosVehiculoJob: Job? = null
    private var catalogosVehiculoSeq: Long = 0L

    var conductoresActivos by mutableStateOf<List<ConductorDto>>(emptyList())
        private set

    var pasajerosEncontrados by mutableStateOf<List<PasajeroDto>>(emptyList())
        private set

    private var pasajerosConocidos by mutableStateOf<Map<Long, String>>(emptyMap())

    var historial by mutableStateOf<List<HistorialTrasladoDto>>(emptyList())
        private set

    var historialTrasladoId by mutableStateOf<Long?>(null)
        private set

    var usandoCacheOffline by mutableStateOf(false)
        private set

    var rolUsuarioActual by mutableStateOf("")
        private set

    private var ownerUserIdActivo: Long = 0L

    var avisosNotificacion by mutableStateOf<List<AvisoNotificacion>>(emptyList())
        private set

    var avisosNoLeidos by mutableStateOf(0)
        private set

    var reconciliandoAvisos by mutableStateOf(false)
        private set

    private var avisosObserverJob: Job? = null
    private var avisosNoLeidosJob: Job? = null
    private var avisosObservadosOwnerId: Long = 0L
    private var reconciliacionesActivas: Int = 0
    private var trasladoPrioritarioPendienteId: Long? = null
    private var cargarDatosJob: Job? = null
    private var reconciliacionJob: Job? = null
    private var cargarDetalleJob: Job? = null
    private var hidratacionDetalleJob: Job? = null
    private var limpiezaPendienteJob: Job? = null

    var cargando by mutableStateOf(false)
        private set

    var pagoWebpayPendiente by mutableStateOf<PagoWebpayPendiente?>(null)
        private set

    var procesandoPagoWebpay by mutableStateOf(false)
        private set

    var errorPagoWebpay by mutableStateOf<String?>(null)
        private set

    var ultimoResultadoWebpay by mutableStateOf<ConfirmarWebpayResponse?>(null)
        private set

    var enviandoEvaluacion by mutableStateOf(false)
        private set

    var errorEvaluacion by mutableStateOf<String?>(null)
        private set

    var reputacionConductores by mutableStateOf<Map<Long, ReputacionConductor>>(emptyMap())
        private set

    private var pagosConfirmadosEnSesion by mutableStateOf<Map<Long, ConfirmarWebpayResponse>>(emptyMap())
    private var evaluacionesEnSesion by mutableStateOf<Map<Long, EvaluacionTrasladoResponse>>(emptyMap())

    private data class RutaCacheEntrada(
        val firma: String,
        val estimacion: EstimacionRuta
    )

    private var rutasCalculadasEnSesion by mutableStateOf<Map<Long, RutaCacheEntrada>>(emptyMap())

    var calculandoRutaTrasladoIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    var mensaje by mutableStateOf("")
        private set

    var mensajeEventId by mutableLongStateOf(0L)
        private set

    init {
        viewModelScope.launch {
            sessionManager.sessionState.collect { session ->
                if (session == null || !session.esActiva) {
                    if (ownerUserIdActivo != 0L || avisosNotificacion.isNotEmpty() || avisosNoLeidos > 0) {
                        limpiarEstadoEnMemoria()
                    }
                } else {
                    val cambioUsuario = ownerUserIdActivo != 0L && ownerUserIdActivo != session.idUsuario
                    if (cambioUsuario) {
                        cargarDatosJob?.cancel()
                        reconciliacionJob?.cancel()
                        cargarDetalleJob?.cancel()
                        hidratacionDetalleJob?.cancel()
                    }
                    asegurarAislamientoUsuario(session.idUsuario, session.rol)
                }
            }
        }
    }

    private fun iniciarTrackingReconciliacion() {
        reconciliacionesActivas += 1
        reconciliandoAvisos = true
    }

    private fun finalizarTrackingReconciliacion() {
        reconciliacionesActivas = (reconciliacionesActivas - 1).coerceAtLeast(0)
        reconciliandoAvisos = reconciliacionesActivas > 0
    }

    private fun publicarMensaje(texto: String) {
        mensaje = texto
        if (texto.isNotBlank()) {
            mensajeEventId += 1L
        }
    }

    fun limpiarMensaje() {
        mensaje = ""
    }

    private fun registrarPasajerosConocidos(lista: List<PasajeroDto>) {
        if (lista.isEmpty()) return
        val mapa = pasajerosConocidos.toMutableMap()
        lista.forEach { p ->
            val nombre = p.nombreCompleto?.trim()
            if (!nombre.isNullOrBlank()) {
                mapa[p.idPasajero] = nombre
            }
        }
        pasajerosConocidos = mapa
    }

    private fun esMismaSesionActiva(ownerId: Long): Boolean {
        if (ownerId <= 0L) return false
        val sesionActual = sessionManager.getCurrentSession() ?: return false
        return sesionActual.idUsuario == ownerId && ownerUserIdActivo == ownerId
    }

    private fun observarBandejaAvisos(ownerId: Long) {
        val repoNotif = notificacionesRepository ?: return
        if (ownerId <= 0L) return
        if (
            avisosObservadosOwnerId == ownerId &&
            avisosObserverJob?.isActive == true &&
            avisosNoLeidosJob?.isActive == true
        ) return

        avisosObserverJob?.cancel()
        avisosNoLeidosJob?.cancel()
        avisosObservadosOwnerId = ownerId

        avisosObserverJob = viewModelScope.launch {
            repoNotif.observarAvisos(ownerId).collect { lista ->
                if (ownerUserIdActivo == ownerId) {
                    avisosNotificacion = lista
                }
            }
        }
        avisosNoLeidosJob = viewModelScope.launch {
            repoNotif.observarNoLeidos(ownerId).collect { count ->
                if (ownerUserIdActivo == ownerId) {
                    avisosNoLeidos = count
                }
            }
        }
    }

    private fun asegurarAislamientoUsuario(ownerId: Long, rol: String) {
        rolUsuarioActual = TrasladoUiRules.normalizarRol(rol)
        if (ownerUserIdActivo != 0L && ownerId > 0L && ownerUserIdActivo != ownerId) {
            avisosObserverJob?.cancel()
            avisosNoLeidosJob?.cancel()
            avisosObserverJob = null
            avisosNoLeidosJob = null
            avisosObservadosOwnerId = 0L
            reconciliacionesActivas = 0
            reconciliandoAvisos = false
            trasladoPrioritarioPendienteId = null
            cargando = false
            traslados = emptyList()
            trasladoDetalle = null
            viajesLocales = emptyList()
            conductoresActivos = emptyList()
            pasajerosEncontrados = emptyList()
            pasajerosConocidos = emptyMap()
            historial = emptyList()
            historialTrasladoId = null
            usandoCacheOffline = false
            avisosNotificacion = emptyList()
            avisosNoLeidos = 0
            pagoWebpayPendiente = null
            procesandoPagoWebpay = false
            errorPagoWebpay = null
            ultimoResultadoWebpay = null
            enviandoEvaluacion = false
            errorEvaluacion = null
            reputacionConductores = emptyMap()
            pagosConfirmadosEnSesion = emptyMap()
            evaluacionesEnSesion = emptyMap()
            rutasCalculadasEnSesion = emptyMap()
            calculandoRutaTrasladoIds = emptySet()
        }
        val pagosPersistidos = sessionManager.obtenerPagosConfirmadosSnapshot()
        if (pagosPersistidos.isNotEmpty()) {
            pagosConfirmadosEnSesion = pagosPersistidos + pagosConfirmadosEnSesion
        }
        val evaluacionesPersistidas = sessionManager.obtenerEvaluacionesConfirmadasSnapshot()
        if (evaluacionesPersistidas.isNotEmpty()) {
            evaluacionesEnSesion = evaluacionesPersistidas + evaluacionesEnSesion
        }
        if (ownerId > 0L) {
            ownerUserIdActivo = ownerId
            observarBandejaAvisos(ownerId)
        }
    }

    private suspend fun hidratarResumenesConfirmados() {
        val pagosPersistidos = sessionManager.obtenerPagosConfirmados()
        if (pagosPersistidos.isNotEmpty()) {
            pagosConfirmadosEnSesion = pagosPersistidos + pagosConfirmadosEnSesion
        }
        val evaluacionesPersistidas = sessionManager.obtenerEvaluacionesConfirmadas()
        if (evaluacionesPersistidas.isNotEmpty()) {
            evaluacionesEnSesion = evaluacionesPersistidas + evaluacionesEnSesion
        }
    }

    private fun registrarResumenConfirmadoDesdeServidor(traslado: TrasladoResponse) {
        if (traslado.pagoAprobado) {
            val pagoServidor = ConfirmarWebpayResponse(
                pagoId = traslado.pagoIdEfectivo,
                trasladoId = traslado.id,
                monto = traslado.montoPagoEfectivo ?: traslado.montoCalculado,
                metodoPago = traslado.metodoPagoEfectivo ?: "WEBPAY",
                estadoPago = "APROBADO",
                numeroBoleta = traslado.numeroBoletaEfectivo,
                fechaPago = traslado.fechaPagoEfectiva
            )
            val previo = pagosConfirmadosEnSesion[traslado.id]
            if (previo == null || !previo.estaAprobado || (previo.numeroBoleta.isNullOrBlank() && !pagoServidor.numeroBoleta.isNullOrBlank())) {
                pagosConfirmadosEnSesion = pagosConfirmadosEnSesion + (traslado.id to pagoServidor)
                viewModelScope.launch {
                    sessionManager.guardarPagoConfirmado(pagoServidor)
                }
            }
        }
        if (traslado.estaEvaluado) {
            val calif = traslado.calificacionEfectiva ?: 0
            val evalServidor = EvaluacionTrasladoResponse(
                evaluacionId = traslado.evaluacionIdEfectivo ?: 0L,
                trasladoId = traslado.id,
                conductorId = traslado.conductorId,
                calificacion = calif,
                comentario = traslado.comentarioEvaluacionEfectivo,
                fechaCreacion = traslado.fechaEvaluacionEfectiva,
                promedioCalificacionConductor = traslado.promedioCalificacionConductor,
                totalEvaluacionesConductor = traslado.totalEvaluacionesConductor
            )
            val previa = evaluacionesEnSesion[traslado.id]
            if (previa == null || (previa.calificacion == 0 && calif in 1..5)) {
                evaluacionesEnSesion = evaluacionesEnSesion + (traslado.id to evalServidor)
                viewModelScope.launch {
                    sessionManager.guardarEvaluacionConfirmada(evalServidor)
                }
            }
        }
    }

    private fun registrarReputacionConductor(
        conductorId: Long?,
        promedio: Double?,
        total: Int?
    ) {
        if (conductorId == null || promedio == null || total == null || total <= 0) return
        val mapa = reputacionConductores.toMutableMap()
        mapa[conductorId] = ReputacionConductor(promedio = promedio, totalEvaluaciones = total)
        reputacionConductores = mapa
        conductoresActivos = conductoresActivos.map { conductor ->
            if (conductor.usuarioId == conductorId) {
                conductor.copy(
                    promedioCalificacionConductor = promedio,
                    totalEvaluacionesConductor = total
                )
            } else {
                conductor
            }
        }
    }

    private fun enriquecerTraslado(traslado: TrasladoResponse): TrasladoResponse {
        registrarReputacionConductor(
            conductorId = traslado.conductorId,
            promedio = traslado.promedioCalificacionConductor,
            total = traslado.totalEvaluacionesConductor
        )
        var resultado = traslado
        if (resultado.estadoPagoNormalizado == null) {
            val pagoLocal = pagosConfirmadosEnSesion[traslado.id]
                ?: sessionManager.obtenerPagosConfirmadosSnapshot()[traslado.id]
            if (pagoLocal != null) {
                resultado = TrasladoUiRules.aplicarPagoEnTraslado(resultado, pagoLocal)
            }
        } else if (resultado.pagoAprobado) {
            registrarResumenConfirmadoDesdeServidor(resultado)
        }
        if (!resultado.estaEvaluado) {
            val evalLocal = evaluacionesEnSesion[traslado.id]
                ?: sessionManager.obtenerEvaluacionesConfirmadasSnapshot()[traslado.id]
            if (evalLocal != null) {
                resultado = TrasladoUiRules.aplicarEvaluacionEnTraslado(resultado, evalLocal)
            }
        } else {
            registrarResumenConfirmadoDesdeServidor(resultado)
        }
        val rep = resultado.conductorId?.let { reputacionConductores[it] }
        if (rep != null &&
            (resultado.promedioCalificacionConductor == null || resultado.totalEvaluacionesConductor == null)
        ) {
            resultado = resultado.copy(
                promedioCalificacionConductor = resultado.promedioCalificacionConductor ?: rep.promedio,
                totalEvaluacionesConductor = resultado.totalEvaluacionesConductor ?: rep.totalEvaluaciones
            )
        }
        val firmaActual = firmaRutaTraslado(resultado, resultado.vehiculoId)
        val rutaCache = rutasCalculadasEnSesion[resultado.id]
        if (resultado.distanciaKm != null &&
            resultado.duracionEstimadaMinutos != null &&
            resultado.montoCalculado != null
        ) {
            if (resultado.fuenteRuta.isNullOrBlank()) {
                resultado = resultado.copy(fuenteRuta = FuenteEstimacionRuta.SERVIDOR.codigo)
            }
        } else if (rutaCache != null && rutaCache.firma == firmaActual) {
            resultado = TrasladoUiRules.aplicarEstimacionRutaEnTraslado(resultado, rutaCache.estimacion)
        } else {
            val estimacionRapida = estimarRutaSincrona(resultado, resultado.vehiculoId)
            resultado = TrasladoUiRules.aplicarEstimacionRutaEnTraslado(resultado, estimacionRapida)
        }
        return resultado
    }

    private fun enriquecerListaTraslados(lista: List<TrasladoResponse>): List<TrasladoResponse> =
        lista.map { enriquecerTraslado(it) }

    private suspend fun refrescarTrasladoTrasConflicto(
        trasladoId: Long,
        ownerId: Long,
        incluirFlotaInactiva: Boolean,
        cargarConductores: Boolean
    ) {
        if (!esMismaSesionActiva(ownerId)) return
        when (val res = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerId)) {
            is Resultado.Exito -> {
                if (!esMismaSesionActiva(ownerId)) return
                aplicarTrasladoActualizado(res.datos, ownerId)
            }
            is Resultado.ErrorNegocio -> {
                if (!esMismaSesionActiva(ownerId)) return
                if (res.codigo == 404) {
                    eliminarTrasladoDeEstado(trasladoId, ownerId)
                }
            }
            else -> Unit
        }
        cargarDatosInterno(
            ownerId = ownerId,
            incluirFlotaInactiva = incluirFlotaInactiva,
            cargarConductores = cargarConductores
        )
    }

    private suspend fun eliminarTrasladoDeEstado(trasladoId: Long, ownerId: Long) {
        if (!esMismaSesionActiva(ownerId)) return
        traslados = TrasladoUiRules.eliminarTrasladoDeLista(traslados, trasladoId)
        if (trasladoDetalle?.id == trasladoId) {
            trasladoDetalle = null
        }
        if (historialTrasladoId == trasladoId) {
            historial = emptyList()
            historialTrasladoId = null
        }
        viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
    }

    private suspend fun manejarErrorMutacionTraslado(
        trasladoId: Long?,
        ownerId: Long,
        res: Resultado.ErrorNegocio,
        incluirFlotaInactiva: Boolean = false,
        cargarConductores: Boolean = false
    ) {
        if (res.sesionExpirada) return
        val mensajeClaro = TrasladoUiRules.formatearMensajeErrorNegocio(
            codigoHttp = res.codigo,
            mensajeServidor = res.mensaje,
            esMutacionTraslado = true
        )
        publicarMensaje(mensajeClaro)
        if (trasladoId != null && esMismaSesionActiva(ownerId)) {
            when (res.codigo) {
                409 -> refrescarTrasladoTrasConflicto(
                    trasladoId = trasladoId,
                    ownerId = ownerId,
                    incluirFlotaInactiva = incluirFlotaInactiva,
                    cargarConductores = cargarConductores
                )
                404 -> eliminarTrasladoDeEstado(trasladoId, ownerId)
            }
        }
    }

    fun historialPara(trasladoId: Long): List<HistorialTrasladoDto> =
        if (historialTrasladoId == trasladoId) historial else emptyList()

    private fun limpiarEstadoEnMemoria() {
        cargarDatosJob?.cancel()
        cargarDatosJob = null
        reconciliacionJob?.cancel()
        reconciliacionJob = null
        cargarDetalleJob?.cancel()
        cargarDetalleJob = null
        hidratacionDetalleJob?.cancel()
        hidratacionDetalleJob = null
        avisosObserverJob?.cancel()
        avisosNoLeidosJob?.cancel()
        avisosObserverJob = null
        avisosNoLeidosJob = null
        avisosObservadosOwnerId = 0L
        ownerUserIdActivo = 0L
        rolUsuarioActual = ""
        traslados = emptyList()
        trasladoDetalle = null
        viajesLocales = emptyList()
        vehiculos = emptyList()
        comunasJob?.cancel()
        comunasJob = null
        comunasSeq++
        comunas = emptyList()
        cargandoComunas = false
        errorComunas = null
        empresas = emptyList()
        paises = emptyList()
        tiposDocumento = emptyList()
        catalogosVehiculoJob?.cancel()
        catalogosVehiculoJob = null
        catalogosVehiculoSeq++
        tiposVehiculo = emptyList()
        marcasVehiculo = emptyList()
        modelosVehiculo = emptyList()
        cargandoCatalogosVehiculo = false
        errorCatalogosVehiculo = null
        conductoresActivos = emptyList()
        pasajerosEncontrados = emptyList()
        pasajerosConocidos = emptyMap()
        historial = emptyList()
        historialTrasladoId = null
        usandoCacheOffline = false
        avisosNotificacion = emptyList()
        avisosNoLeidos = 0
        reconciliacionesActivas = 0
        reconciliandoAvisos = false
        trasladoPrioritarioPendienteId = null
        FcmNotificationEventBus.consumirNavegacionPendiente()
        pagoWebpayPendiente = null
        procesandoPagoWebpay = false
        errorPagoWebpay = null
        ultimoResultadoWebpay = null
        enviandoEvaluacion = false
        errorEvaluacion = null
        reputacionConductores = emptyMap()
        pagosConfirmadosEnSesion = emptyMap()
        evaluacionesEnSesion = emptyMap()
        rutasCalculadasEnSesion = emptyMap()
        calculandoRutaTrasladoIds = emptySet()
        cargando = false
        mensaje = ""
    }

    fun limpiarEstado() {
        val ownerAnterior = ownerUserIdActivo.takeIf { it > 0L }
            ?: sessionManager.getCurrentSession()?.idUsuario
            ?: 0L
        limpiarEstadoEnMemoria()
        limpiezaPendienteJob = viewModelScope.launch {
            if (ownerAnterior > 0L) {
                viajeRepository.limpiarCacheUsuario(ownerAnterior)
            } else {
                viajeRepository.limpiarCacheLocal()
            }
        }
    }

    fun cargarDatos(
        incluirFlotaInactiva: Boolean = false,
        cargarConductores: Boolean = false
    ) {
        cargarDatosJob?.cancel()
        cargarDatosJob = viewModelScope.launch {
            limpiezaPendienteJob?.join()
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) {
                return@launch
            }
            hidratarResumenesConfirmados()
            asegurarAislamientoUsuario(session.idUsuario, session.rol)
            cargando = true
            try {
                cargarDatosInterno(
                    ownerId = session.idUsuario,
                    incluirFlotaInactiva = incluirFlotaInactiva,
                    cargarConductores = cargarConductores
                )
            } finally {
                cargando = false
            }
        }
    }

    /**
     * Reconcilia en segundo plano el estado autoritativo de traslados (`GET /api/traslados`,
     * `GET /api/traslados/{id}` y `GET /api/traslados/{id}/historial`) al abrir la app,
     * volver a primer plano, cambiar de pantalla/pestaña, recuperar conectividad o recibir FCM.
     */
    fun reconciliarTrasladosEnSegundoPlano(
        trasladoPrioritarioId: Long? = null,
        mostrarMensajeSiError: Boolean = false
    ) {
        val prioridadEfectiva = trasladoPrioritarioId
            ?: if (reconciliacionJob?.isActive == true) trasladoPrioritarioPendienteId else null
        trasladoPrioritarioPendienteId = prioridadEfectiva
        reconciliacionJob?.cancel()
        reconciliacionJob = viewModelScope.launch {
            limpiezaPendienteJob?.join()
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) return@launch
            val ownerId = session.idUsuario
            hidratarResumenesConfirmados()
            asegurarAislamientoUsuario(ownerId, session.rol)
            iniciarTrackingReconciliacion()
            try {
                val repoNotif = notificacionesRepository
                if (repoNotif != null) {
                    val rec = repoNotif.reconciliarTraslados(
                        ownerUserId = ownerId,
                        trasladoPrioritarioId = prioridadEfectiva,
                        rolUsuario = session.rol
                    )
                    if (!esMismaSesionActiva(ownerId)) return@launch
                    when (val res = rec.resultadoLista) {
                        is Resultado.Exito -> {
                            val listaEnriquecida = enriquecerListaTraslados(rec.trasladosActualizados)
                            traslados = listaEnriquecida
                            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                            usandoCacheOffline = false
                            val detalleRef = rec.detallePrioritario?.let { enriquecerTraslado(it) }
                                ?: trasladoDetalle?.let { actual ->
                                    listaEnriquecida.find { it.id == actual.id }
                                }
                            if (detalleRef != null && (trasladoDetalle?.id == detalleRef.id || prioridadEfectiva == detalleRef.id)) {
                                trasladoDetalle = detalleRef
                            }
                            if (prioridadEfectiva != null && historialTrasladoId == prioridadEfectiva && rec.historialPrioritario.isNotEmpty()) {
                                historial = rec.historialPrioritario
                            }
                            hidratarDetallesTrasladosFinalizadosSinPago(ownerId, listaEnriquecida)
                        }
                        is Resultado.ErrorRed -> {
                            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                            usandoCacheOffline = viajesLocales.isNotEmpty() || traslados.isNotEmpty()
                            if (mostrarMensajeSiError) publicarMensaje(res.mensaje)
                        }
                        is Resultado.ErrorNegocio -> {
                            if (mostrarMensajeSiError && !res.sesionExpirada) {
                                publicarMensaje(
                                    TrasladoUiRules.formatearMensajeErrorNegocio(res.codigo, res.mensaje)
                                )
                            }
                        }
                        else -> Unit
                    }
                } else {
                    val esAdmin = session.rol.equals("ADMINISTRADOR", ignoreCase = true)
                    cargarDatosInterno(
                        ownerId = ownerId,
                        incluirFlotaInactiva = esAdmin,
                        cargarConductores = esAdmin
                    )
                }
            } finally {
                if (trasladoPrioritarioPendienteId == prioridadEfectiva) {
                    trasladoPrioritarioPendienteId = null
                }
                finalizarTrackingReconciliacion()
            }
        }
    }

    fun registrarAvisoDesdeIntentSiCorresponde(parsed: ParsedFcmNotification) {
        val repoNotif = notificacionesRepository ?: return
        viewModelScope.launch {
            limpiezaPendienteJob?.join()
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) return@launch
            asegurarAislamientoUsuario(session.idUsuario, session.rol)
            repoNotif.registrarAvisoFcmVerificado(
                ownerUserId = session.idUsuario,
                parsed = parsed,
                rolUsuario = session.rol
            )
        }
    }

    fun marcarAvisoLeido(avisoId: Long) {
        val repoNotif = notificacionesRepository ?: return
        viewModelScope.launch {
            val ownerId = sessionManager.getCurrentSession()?.idUsuario ?: ownerUserIdActivo
            if (ownerId > 0L) {
                repoNotif.marcarComoLeido(ownerId, avisoId)
            }
        }
    }

    fun marcarTodosAvisosLeidos() {
        val repoNotif = notificacionesRepository ?: return
        viewModelScope.launch {
            val ownerId = sessionManager.getCurrentSession()?.idUsuario ?: ownerUserIdActivo
            if (ownerId > 0L) {
                repoNotif.marcarTodosComoLeidos(ownerId)
            }
        }
    }

    private fun hidratarDetallesTrasladosFinalizadosSinPago(
        ownerId: Long,
        lista: List<TrasladoResponse>
    ) {
        val pendientesHidratar = lista
            .filter { t ->
                TrasladoUiRules.normalizarEstado(t.estadoSeguro) == "FINALIZADO" &&
                    (t.estadoPagoNormalizado == null || !t.estaEvaluado)
            }
            .take(10)
        if (pendientesHidratar.isEmpty()) return

        hidratacionDetalleJob?.cancel()
        hidratacionDetalleJob = viewModelScope.launch {
            val repoNotif = notificacionesRepository
            for (candidato in pendientesHidratar) {
                if (!esMismaSesionActiva(ownerId)) return@launch
                val detRes = if (repoNotif != null) {
                    repoNotif.reconciliarDetalleTraslado(
                        ownerUserId = ownerId,
                        trasladoId = candidato.id,
                        rolUsuario = rolUsuarioActual,
                        incluirHistorial = false,
                        marcarComoLeido = false
                    ).resultadoDetalle
                } else {
                    viajeRepository.obtenerTrasladoPorId(candidato.id, ownerId)
                }
                when (detRes) {
                    is Resultado.Exito -> {
                        if (!esMismaSesionActiva(ownerId)) return@launch
                        val enriquecido = enriquecerTraslado(detRes.datos)
                        if (enriquecido.estadoPagoNormalizado != null || enriquecido.estaEvaluado) {
                            viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerId)
                            traslados = TrasladoUiRules.reconciliarTrasladoEnLista(traslados, enriquecido)
                            if (trasladoDetalle?.id == enriquecido.id) {
                                trasladoDetalle = enriquecido
                            }
                            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                        }
                    }
                    is Resultado.ErrorRed -> return@launch
                    else -> Unit
                }
            }
        }
    }

    private suspend fun cargarDatosInterno(
        ownerId: Long,
        incluirFlotaInactiva: Boolean = false,
        cargarConductores: Boolean = false
    ) {
        if (!esMismaSesionActiva(ownerId)) return
        viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)

        val repoNotif = notificacionesRepository
        val resultadoLista = if (repoNotif != null) {
            iniciarTrackingReconciliacion()
            try {
                repoNotif.reconciliarTraslados(
                    ownerUserId = ownerId,
                    rolUsuario = rolUsuarioActual
                ).resultadoLista
            } finally {
                finalizarTrackingReconciliacion()
            }
        } else {
            viajeRepository.obtenerTrasladosRemotos(ownerId)
        }

        when (val res = resultadoLista) {
            is Resultado.Exito -> {
                if (!esMismaSesionActiva(ownerId)) return
                val listaEnriquecida = enriquecerListaTraslados(res.datos)
                traslados = listaEnriquecida
                viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                usandoCacheOffline = false
                trasladoDetalle?.let { actual ->
                    val actualizado = listaEnriquecida.find { it.id == actual.id }
                    if (actualizado != null) {
                        trasladoDetalle = actualizado
                    }
                }
                hidratarDetallesTrasladosFinalizadosSinPago(ownerId, listaEnriquecida)
            }
            is Resultado.ErrorRed -> {
                if (!esMismaSesionActiva(ownerId)) return
                publicarMensaje(res.mensaje)
                viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                usandoCacheOffline = viajesLocales.isNotEmpty() || traslados.isNotEmpty()
            }
            is Resultado.ErrorNegocio -> {
                if (!esMismaSesionActiva(ownerId)) return
                if (!res.sesionExpirada) {
                    publicarMensaje(
                        TrasladoUiRules.formatearMensajeErrorNegocio(res.codigo, res.mensaje)
                    )
                }
                usandoCacheOffline = traslados.isEmpty() && viajesLocales.isNotEmpty()
            }
            is Resultado.OperacionPendiente -> {
                if (esMismaSesionActiva(ownerId)) publicarMensaje(res.mensaje)
            }
            is Resultado.ResultadoIncierto -> {
                if (esMismaSesionActiva(ownerId)) publicarMensaje(res.mensaje)
            }
        }

        if (!esMismaSesionActiva(ownerId)) return
        cargarVehiculosInterno(soloActivos = !incluirFlotaInactiva)
        if (cargarConductores && esMismaSesionActiva(ownerId)) {
            cargarConductoresActivosInterno()
        }
    }

    private suspend fun aplicarTrasladoActualizado(
        actualizado: TrasladoResponse,
        ownerId: Long
    ) {
        if (!esMismaSesionActiva(ownerId)) return
        val enriquecido = enriquecerTraslado(actualizado)
        traslados = TrasladoUiRules.reconciliarTrasladoEnLista(traslados, enriquecido)
        if (trasladoDetalle?.id == enriquecido.id) {
            trasladoDetalle = enriquecido
        }
        if (ownerId > 0L) {
            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
        }
        usandoCacheOffline = false
        if (historialTrasladoId == actualizado.id) {
            when (val hist = viajeRepository.obtenerHistorial(actualizado.id)) {
                is Resultado.Exito -> {
                    if (esMismaSesionActiva(ownerId) && historialTrasladoId == actualizado.id) {
                        historial = hist.datos
                    }
                }
                else -> Unit
            }
        }
    }

    private suspend fun cargarVehiculosInterno(soloActivos: Boolean? = true) {
        vehiculoRepository?.let { repo ->
            when (val res = repo.obtenerVehiculos(soloActivos)) {
                is Resultado.Exito -> vehiculos = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
        }
    }

    private suspend fun cargarConductoresActivosInterno() {
        catalogoRepository?.let { repo ->
            when (val res = repo.obtenerConductoresActivos()) {
                is Resultado.Exito -> {
                    res.datos.forEach { c ->
                        registrarReputacionConductor(
                            conductorId = c.usuarioId,
                            promedio = c.promedioCalificacionConductor,
                            total = c.totalEvaluacionesConductor
                        )
                    }
                    conductoresActivos = res.datos.map { c ->
                        val rep = reputacionConductores[c.usuarioId]
                        if (rep != null) {
                            c.copy(
                                promedioCalificacionConductor = c.promedioCalificacionConductor ?: rep.promedio,
                                totalEvaluacionesConductor = c.totalEvaluacionesConductor ?: rep.totalEvaluaciones
                            )
                        } else {
                            c
                        }
                    }
                }
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
        }
    }

    fun cargarVehiculos(soloActivos: Boolean? = true) {
        viewModelScope.launch {
            cargarVehiculosInterno(soloActivos)
        }
    }

    fun cargarComunas() {
        val repo = catalogoRepository ?: run {
            cargandoComunas = false
            return
        }
        comunasJob?.cancel()
        val seq = ++comunasSeq
        cargandoComunas = true
        errorComunas = null
        comunasJob = viewModelScope.launch {
            try {
                when (val res = repo.obtenerComunas()) {
                    is Resultado.Exito -> {
                        if (seq == comunasSeq) {
                            comunas = res.datos
                            errorComunas = null
                        }
                    }
                    is Resultado.ErrorRed -> {
                        if (seq == comunasSeq) {
                            errorComunas = res.mensaje
                        }
                    }
                    is Resultado.ErrorNegocio -> {
                        if (seq == comunasSeq && !res.sesionExpirada) {
                            errorComunas = res.mensaje
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (seq == comunasSeq) {
                            errorComunas = res.mensaje
                        }
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (seq == comunasSeq) {
                            errorComunas = res.mensaje
                        }
                    }
                }
            } finally {
                if (seq == comunasSeq) {
                    cargandoComunas = false
                }
            }
        }
    }

    fun cargarEmpresas(soloActivas: Boolean? = true) {
        viewModelScope.launch {
            catalogoRepository?.let { repo ->
                when (val res = repo.obtenerEmpresas(soloActivas = soloActivas)) {
                    is Resultado.Exito -> empresas = res.datos
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            }
        }
    }

    fun cargarCatalogosPasajero() {
        viewModelScope.launch {
            val repo = catalogoRepository ?: return@launch
            when (val res = repo.obtenerPaises()) {
                is Resultado.Exito -> paises = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            when (val res = repo.obtenerTiposDocumento()) {
                is Resultado.Exito -> tiposDocumento = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            when (val res = repo.obtenerEmpresas(soloActivas = true)) {
                is Resultado.Exito -> empresas = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
        }
    }

    fun cargarCatalogosVehiculos() {
        val repo = vehiculoRepository ?: run {
            cargandoCatalogosVehiculo = false
            return
        }
        catalogosVehiculoJob?.cancel()
        val seq = ++catalogosVehiculoSeq
        cargandoCatalogosVehiculo = true
        errorCatalogosVehiculo = null
        catalogosVehiculoJob = viewModelScope.launch {
            try {
                coroutineScope {
                    val tiposDeferred = async { repo.obtenerTipos() }
                    val marcasDeferred = async { repo.obtenerMarcas() }
                    val modelosDeferred = async { repo.obtenerModelos() }

                    val resTipos = tiposDeferred.await()
                    val resMarcas = marcasDeferred.await()
                    val resModelos = modelosDeferred.await()

                    if (seq != catalogosVehiculoSeq) return@coroutineScope

                    val errores = mutableListOf<String>()

                    when (resTipos) {
                        is Resultado.Exito -> tiposVehiculo = resTipos.datos
                        is Resultado.ErrorRed -> errores.add(resTipos.mensaje)
                        is Resultado.ErrorNegocio -> if (!resTipos.sesionExpirada) errores.add(resTipos.mensaje)
                        is Resultado.OperacionPendiente -> errores.add(resTipos.mensaje)
                        is Resultado.ResultadoIncierto -> errores.add(resTipos.mensaje)
                    }
                    when (resMarcas) {
                        is Resultado.Exito -> marcasVehiculo = resMarcas.datos
                        is Resultado.ErrorRed -> errores.add(resMarcas.mensaje)
                        is Resultado.ErrorNegocio -> if (!resMarcas.sesionExpirada) errores.add(resMarcas.mensaje)
                        is Resultado.OperacionPendiente -> errores.add(resMarcas.mensaje)
                        is Resultado.ResultadoIncierto -> errores.add(resMarcas.mensaje)
                    }
                    when (resModelos) {
                        is Resultado.Exito -> modelosVehiculo = resModelos.datos
                        is Resultado.ErrorRed -> errores.add(resModelos.mensaje)
                        is Resultado.ErrorNegocio -> if (!resModelos.sesionExpirada) errores.add(resModelos.mensaje)
                        is Resultado.OperacionPendiente -> errores.add(resModelos.mensaje)
                        is Resultado.ResultadoIncierto -> errores.add(resModelos.mensaje)
                    }

                    errorCatalogosVehiculo = errores.firstOrNull()
                }
            } finally {
                if (seq == catalogosVehiculoSeq) {
                    cargandoCatalogosVehiculo = false
                }
            }
        }
    }

    fun crearPasajero(
        nombreCompleto: String,
        paisDocumentoId: Long,
        tipoDocumentoId: Long,
        numeroDocumento: String,
        email: String,
        telefono: String,
        empresaId: Long,
        onSuccess: (PasajeroDto) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val repo = catalogoRepository ?: return@launch
            cargando = true
            val req = CrearPasajeroRequest(
                nombreCompleto = nombreCompleto.trim(),
                paisDocumentoId = paisDocumentoId,
                tipoDocumentoId = tipoDocumentoId,
                numeroDocumento = numeroDocumento.trim(),
                email = email.trim(),
                telefono = telefono.trim(),
                empresaId = empresaId
            )
            when (val res = repo.crearPasajero(req)) {
                is Resultado.Exito -> {
                    registrarPasajerosConocidos(listOf(res.datos))
                    publicarMensaje("Pasajero creado: ${res.datos.nombreCompleto ?: "#${res.datos.idPasajero}"}")
                    onSuccess(res.datos)
                }
                is Resultado.ErrorRed -> {
                    publicarMensaje(res.mensaje)
                    onError(res.mensaje)
                }
                is Resultado.ErrorNegocio -> {
                    if (!res.sesionExpirada) {
                        val err = "Error (${res.codigo}): ${res.mensaje}"
                        publicarMensaje(err)
                        onError(err)
                    }
                }
                is Resultado.OperacionPendiente -> {
                    publicarMensaje(res.mensaje)
                    onError(res.mensaje)
                }
                is Resultado.ResultadoIncierto -> {
                    publicarMensaje(res.mensaje)
                    onError(res.mensaje)
                }
            }
            cargando = false
        }
    }

    fun cargarConductoresActivos() {
        viewModelScope.launch {
            cargarConductoresActivosInterno()
        }
    }

    fun buscarPasajeros(campo: String = "NOMBRE", texto: String) {
        if (texto.isBlank()) {
            pasajerosEncontrados = emptyList()
            return
        }
        viewModelScope.launch {
            catalogoRepository?.let { repo ->
                when (val res = repo.buscarPasajeros(campo = campo, texto = texto)) {
                    is Resultado.Exito -> {
                        val encontrados = res.datos.pasajeros ?: emptyList()
                        pasajerosEncontrados = encontrados
                        registrarPasajerosConocidos(encontrados)
                    }
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            }
        }
    }

    fun cargarDetalle(trasladoId: Long) {
        cargarDetalleJob?.cancel()
        cargarDetalleJob = viewModelScope.launch {
            limpiezaPendienteJob?.join()
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            val esAdmin = session?.rol.equals("ADMINISTRADOR", ignoreCase = true)
            if (session != null) {
                hidratarResumenesConfirmados()
                asegurarAislamientoUsuario(ownerId, session.rol)
            }

            if (trasladoDetalle?.id != trasladoId) {
                trasladoDetalle = traslados.find { it.id == trasladoId }
            }
            if (historialTrasladoId != trasladoId) {
                historial = emptyList()
                historialTrasladoId = trasladoId
            }

            cargando = true
            try {
                if (ownerId > 0L && viajesLocales.none { it.id == trasladoId }) {
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                }
                if (comunas.isEmpty()) {
                    cargarComunas()
                }
                if (vehiculos.isEmpty()) {
                    cargarVehiculosInterno(soloActivos = !esAdmin)
                }
                if (esAdmin && conductoresActivos.isEmpty()) {
                    cargarConductoresActivosInterno()
                }

                val repoNotif = notificacionesRepository
                val recDetalle = if (repoNotif != null && ownerId > 0L) {
                    repoNotif.reconciliarDetalleTraslado(
                        ownerUserId = ownerId,
                        trasladoId = trasladoId,
                        rolUsuario = session?.rol,
                        incluirHistorial = true,
                        marcarComoLeido = true
                    )
                } else {
                    null
                }

                val resDetalle = recDetalle?.resultadoDetalle
                    ?: viajeRepository.obtenerTrasladoPorId(trasladoId, ownerId)

                when (resDetalle) {
                    is Resultado.Exito -> {
                        if (!esMismaSesionActiva(ownerId)) return@launch
                        val enriquecido = enriquecerTraslado(resDetalle.datos)
                        viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerId)
                        trasladoDetalle = enriquecido
                        traslados = TrasladoUiRules.reconciliarTrasladoEnLista(traslados, enriquecido)
                        if (ownerId > 0L) {
                            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                        }
                        usandoCacheOffline = false
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesionActiva(ownerId)) return@launch
                        if (ownerId > 0L) {
                            notificacionesRepository?.marcarTrasladoComoLeido(ownerId, trasladoId)
                            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                        }
                        publicarMensaje(resDetalle.mensaje)
                        usandoCacheOffline = viajesLocales.any { it.id == trasladoId } || trasladoDetalle?.id == trasladoId
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesionActiva(ownerId)) return@launch
                        if ((resDetalle.codigo == 404 || resDetalle.codigo == 403) && ownerId > 0L) {
                            eliminarTrasladoDeEstado(trasladoId, ownerId)
                        }
                        if (!resDetalle.sesionExpirada) {
                            publicarMensaje(
                                TrasladoUiRules.formatearMensajeErrorNegocio(resDetalle.codigo, resDetalle.mensaje)
                            )
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (esMismaSesionActiva(ownerId)) publicarMensaje(resDetalle.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (esMismaSesionActiva(ownerId)) publicarMensaje(resDetalle.mensaje)
                    }
                }

                if (esMismaSesionActiva(ownerId)) {
                    val hist = recDetalle?.resultadoHistorial
                        ?: if (resDetalle is Resultado.Exito) viajeRepository.obtenerHistorial(trasladoId) else null
                    when (hist) {
                        is Resultado.Exito -> {
                            if (esMismaSesionActiva(ownerId)) {
                                historial = hist.datos
                                historialTrasladoId = trasladoId
                            }
                        }
                        is Resultado.ErrorRed -> {
                            if (trasladoDetalle != null) publicarMensaje(hist.mensaje)
                        }
                        is Resultado.ErrorNegocio -> {
                            if (!hist.sesionExpirada && hist.codigo != 404) {
                                publicarMensaje(
                                    TrasladoUiRules.formatearMensajeErrorNegocio(hist.codigo, hist.mensaje)
                                )
                            }
                        }
                        is Resultado.OperacionPendiente -> publicarMensaje(hist.mensaje)
                        is Resultado.ResultadoIncierto -> publicarMensaje(hist.mensaje)
                        null -> Unit
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cargarHistorial(trasladoId: Long) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> {
                    historial = res.datos
                    historialTrasladoId = trasladoId
                }
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
        }
    }

    // --- RESCATE AUTOMÁTICO DE RUTA (KM, MINUTOS) Y CÁLCULO DE TARIFA ---

    fun tipoVehiculoPara(vehiculoId: Long?): String? {
        if (vehiculoId == null) return null
        return vehiculos.find { it.id == vehiculoId }?.tipo?.trim()?.ifBlank { null }
    }

    private fun firmaRutaTraslado(traslado: TrasladoResponse, vehiculoIdOverride: Long? = traslado.vehiculoId): String {
        val tipoVeh = tipoVehiculoPara(vehiculoIdOverride).orEmpty()
        return listOf(
            traslado.origen?.comunaId?.toString().orEmpty(),
            traslado.origen?.direccionSegura.orEmpty().trim().lowercase(),
            traslado.origen?.latitud?.toString().orEmpty(),
            traslado.origen?.longitud?.toString().orEmpty(),
            traslado.destino?.comunaId?.toString().orEmpty(),
            traslado.destino?.direccionSegura.orEmpty().trim().lowercase(),
            traslado.destino?.latitud?.toString().orEmpty(),
            traslado.destino?.longitud?.toString().orEmpty(),
            tipoVeh.lowercase()
        ).joinToString("|")
    }

    private fun estimarRutaSincrona(
        traslado: TrasladoResponse,
        vehiculoIdOverride: Long? = traslado.vehiculoId
    ): EstimacionRuta {
        val tipoVeh = tipoVehiculoPara(vehiculoIdOverride)
        val origCoords = if (traslado.origen?.latitud != null && traslado.origen.longitud != null) {
            Coordenadas(traslado.origen.latitud, traslado.origen.longitud).takeIf { it.sonValidas }
        } else {
            null
        }
        val destCoords = if (traslado.destino?.latitud != null && traslado.destino.longitud != null) {
            Coordenadas(traslado.destino.latitud, traslado.destino.longitud).takeIf { it.sonValidas }
        } else {
            null
        }
        if (origCoords != null && destCoords != null) {
            return RutaTarifaCalculator.estimarRutaDesdeCoordenadas(origCoords, destCoords, tipoVeh)
        }
        if (traslado.distanciaKm != null && traslado.duracionEstimadaMinutos != null) {
            val monto = traslado.montoCalculado ?: RutaTarifaCalculator.calcularMontoClp(
                distanciaKm = traslado.distanciaKm,
                duracionMinutos = traslado.duracionEstimadaMinutos,
                tipoVehiculo = tipoVeh
            )
            return EstimacionRuta(
                distanciaKm = traslado.distanciaKm,
                duracionMinutos = traslado.duracionEstimadaMinutos,
                montoCalculado = monto,
                fuente = FuenteEstimacionRuta.desdeCodigo(traslado.fuenteRuta)
                    ?: FuenteEstimacionRuta.SERVIDOR,
                tipoVehiculoCodigo = tipoVeh
            )
        }
        return RutaTarifaCalculator.estimarRutaDesdeHorario(
            fechaHoraViaje = traslado.fechaHoraViaje,
            fechaHoraTerminoEstimado = traslado.fechaHoraTerminoEstimado,
            mismaComuna = traslado.origen?.comunaId != null &&
                traslado.origen.comunaId == traslado.destino?.comunaId,
            tipoVehiculo = tipoVeh
        )
    }

    /**
     * Calcula una vista previa síncrona de tarifa al cambiar el vehículo seleccionado
     * durante la asignación/reasignación administrativa (sin campo manual de monto).
     */
    fun previsualizarEstimacionParaVehiculo(
        traslado: TrasladoResponse,
        vehiculoId: Long?
    ): EstimacionRuta {
        val tipoVeh = tipoVehiculoPara(vehiculoId)
        val cached = rutasCalculadasEnSesion[traslado.id]?.estimacion
        if (cached != null) {
            return RutaTarifaCalculator.recalcularParaVehiculo(cached, tipoVeh)
        }
        if (traslado.distanciaKm != null && traslado.duracionEstimadaMinutos != null) {
            val base = EstimacionRuta(
                distanciaKm = traslado.distanciaKm,
                duracionMinutos = traslado.duracionEstimadaMinutos,
                montoCalculado = traslado.montoCalculado ?: RutaTarifaCalculator.calcularMontoClp(
                    distanciaKm = traslado.distanciaKm,
                    duracionMinutos = traslado.duracionEstimadaMinutos,
                    tipoVehiculo = tipoVeh
                ),
                fuente = FuenteEstimacionRuta.desdeCodigo(traslado.fuenteRuta)
                    ?: FuenteEstimacionRuta.COORDENADAS_ESTIMADAS,
                tipoVehiculoCodigo = tipoVeh
            )
            return RutaTarifaCalculator.recalcularParaVehiculo(base, tipoVeh)
        }
        return estimarRutaSincrona(traslado, vehiculoId)
    }

    /**
     * Estima coordenadas, distancia (km), tiempo (min) y monto CLP para un par origen/destino libre
     * (usado en creación de solicitud y edición de ruta).
     */
    suspend fun estimarRutaLibre(
        origenDireccion: String,
        origenComuna: String?,
        latOrigen: Double? = null,
        lngOrigen: Double? = null,
        destinoDireccion: String,
        destinoComuna: String?,
        latDestino: Double? = null,
        lngDestino: Double? = null,
        fechaHoraViaje: String? = null,
        fechaHoraTerminoEstimado: String? = null,
        tipoVehiculo: String? = null
    ): EstimacionRuta {
        val service = rutaEstimacionService
        if (service != null) {
            return service.resolverRuta(
                origenDireccion = origenDireccion,
                origenComuna = origenComuna,
                latOrigen = latOrigen,
                lngOrigen = lngOrigen,
                destinoDireccion = destinoDireccion,
                destinoComuna = destinoComuna,
                latDestino = latDestino,
                lngDestino = lngDestino,
                fechaHoraViaje = fechaHoraViaje,
                fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                tipoVehiculo = tipoVehiculo
            )
        }
        val orig = if (latOrigen != null && lngOrigen != null) Coordenadas(latOrigen, lngOrigen).takeIf { it.sonValidas } else null
        val dest = if (latDestino != null && lngDestino != null) Coordenadas(latDestino, lngDestino).takeIf { it.sonValidas } else null
        return if (orig != null && dest != null) {
            RutaTarifaCalculator.estimarRutaDesdeCoordenadas(orig, dest, tipoVehiculo)
        } else {
            val mismaComuna = !origenComuna.isNullOrBlank() &&
                !destinoComuna.isNullOrBlank() &&
                origenComuna.trim().equals(destinoComuna.trim(), ignoreCase = true)
            RutaTarifaCalculator.estimarRutaDesdeHorario(
                fechaHoraViaje = fechaHoraViaje,
                fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                mismaComuna = mismaComuna,
                tipoVehiculo = tipoVehiculo
            )
        }
    }

    private suspend fun resolverEstimacionParaTraslado(
        traslado: TrasladoResponse,
        vehiculoIdOverride: Long? = traslado.vehiculoId,
        forzar: Boolean = false
    ): EstimacionRuta {
        val firma = firmaRutaTraslado(traslado, vehiculoIdOverride)
        val enCache = rutasCalculadasEnSesion[traslado.id]
        if (!forzar &&
            enCache != null &&
            enCache.firma == firma &&
            enCache.estimacion.fuente == FuenteEstimacionRuta.RUTA_VIAL
        ) {
            return enCache.estimacion
        }
        if (!forzar &&
            traslado.distanciaKm != null &&
            traslado.duracionEstimadaMinutos != null &&
            traslado.montoCalculado != null &&
            FuenteEstimacionRuta.desdeCodigo(traslado.fuenteRuta) == FuenteEstimacionRuta.SERVIDOR
        ) {
            return EstimacionRuta(
                distanciaKm = traslado.distanciaKm,
                duracionMinutos = traslado.duracionEstimadaMinutos,
                montoCalculado = traslado.montoCalculado,
                fuente = FuenteEstimacionRuta.SERVIDOR,
                origenCoords = if (traslado.origen?.latitud != null && traslado.origen.longitud != null) {
                    Coordenadas(traslado.origen.latitud, traslado.origen.longitud)
                } else null,
                destinoCoords = if (traslado.destino?.latitud != null && traslado.destino.longitud != null) {
                    Coordenadas(traslado.destino.latitud, traslado.destino.longitud)
                } else null,
                tipoVehiculoCodigo = tipoVehiculoPara(vehiculoIdOverride)
            )
        }

        val estimacion = estimarRutaLibre(
            origenDireccion = traslado.origen?.direccionSegura.orEmpty(),
            origenComuna = nombreComuna(traslado.origen?.comunaId),
            latOrigen = traslado.origen?.latitud,
            lngOrigen = traslado.origen?.longitud,
            destinoDireccion = traslado.destino?.direccionSegura.orEmpty(),
            destinoComuna = nombreComuna(traslado.destino?.comunaId),
            latDestino = traslado.destino?.latitud,
            lngDestino = traslado.destino?.longitud,
            fechaHoraViaje = traslado.fechaHoraViaje,
            fechaHoraTerminoEstimado = traslado.fechaHoraTerminoEstimado,
            tipoVehiculo = tipoVehiculoPara(vehiculoIdOverride)
        )
        rutasCalculadasEnSesion = rutasCalculadasEnSesion + (
            traslado.id to RutaCacheEntrada(firma = firma, estimacion = estimacion)
        )
        return estimacion
    }

    /**
     * Dispara en segundo plano el rescate real de ruta (geocodificación + OSRM o respaldo)
     * para mostrar distancia (km), tiempo estimado (min) y tarifa calculada en la UI.
     */
    fun asegurarEstimacionRuta(
        traslado: TrasladoResponse,
        vehiculoIdOverride: Long? = traslado.vehiculoId,
        forzar: Boolean = false
    ) {
        val firma = firmaRutaTraslado(traslado, vehiculoIdOverride)
        val enCache = rutasCalculadasEnSesion[traslado.id]
        if (!forzar && enCache != null && enCache.firma == firma) return
        if (!forzar &&
            traslado.distanciaKm != null &&
            traslado.duracionEstimadaMinutos != null &&
            traslado.montoCalculado != null &&
            FuenteEstimacionRuta.desdeCodigo(traslado.fuenteRuta) == FuenteEstimacionRuta.SERVIDOR
        ) {
            return
        }
        if (calculandoRutaTrasladoIds.contains(traslado.id)) return

        calculandoRutaTrasladoIds = calculandoRutaTrasladoIds + traslado.id
        viewModelScope.launch {
            try {
                val ownerId = sessionManager.getCurrentSession()?.idUsuario ?: ownerUserIdActivo
                val estimacion = resolverEstimacionParaTraslado(
                    traslado = traslado,
                    vehiculoIdOverride = vehiculoIdOverride,
                    forzar = forzar
                )
                if (!esMismaSesionActiva(ownerId)) return@launch
                traslados = traslados.map { actual ->
                    if (actual.id == traslado.id) {
                        enriquecerTraslado(TrasladoUiRules.aplicarEstimacionRutaEnTraslado(actual, estimacion))
                    } else {
                        actual
                    }
                }
                trasladoDetalle?.takeIf { it.id == traslado.id }?.let { detalleActual ->
                    trasladoDetalle = enriquecerTraslado(
                        TrasladoUiRules.aplicarEstimacionRutaEnTraslado(detalleActual, estimacion)
                    )
                }
                if (ownerId > 0L) {
                    viajeRepository.actualizarEstimacionRutaLocal(traslado.id, estimacion, ownerId)
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                }
            } finally {
                calculandoRutaTrasladoIds = calculandoRutaTrasladoIds - traslado.id
            }
        }
    }

    fun estaCalculandoRuta(trasladoId: Long): Boolean =
        calculandoRutaTrasladoIds.contains(trasladoId)

    fun crearTraslado(
        comunaOrigenTexto: String,
        origenDireccion: String,
        latOrigen: Double?,
        lngOrigen: Double?,
        comunaDestinoTexto: String,
        destinoDireccion: String,
        latDestino: Double?,
        lngDestino: Double?,
        fechaHoraViaje: String,
        fechaHoraTerminoEstimado: String,
        pasajeroIds: List<Long>,
        numeroVuelo: String? = null,
        comunaOrigenIdPreferida: Long? = null,
        comunaDestinoIdPreferida: Long? = null,
        estimacionRutaPrevia: EstimacionRuta? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            cargando = true
            try {
                val estimacion = estimacionRutaPrevia ?: estimarRutaLibre(
                    origenDireccion = origenDireccion,
                    origenComuna = comunaOrigenTexto,
                    latOrigen = latOrigen,
                    lngOrigen = lngOrigen,
                    destinoDireccion = destinoDireccion,
                    destinoComuna = comunaDestinoTexto,
                    latDestino = latDestino,
                    lngDestino = lngDestino,
                    fechaHoraViaje = fechaHoraViaje,
                    fechaHoraTerminoEstimado = fechaHoraTerminoEstimado
                )
                val latOrigFinal = latOrigen ?: estimacion.origenCoords?.latitud
                val lngOrigFinal = lngOrigen ?: estimacion.origenCoords?.longitud
                val latDestFinal = latDestino ?: estimacion.destinoCoords?.latitud
                val lngDestFinal = lngDestino ?: estimacion.destinoCoords?.longitud

                val req = CrearTrasladoRequest(
                    origen = FormHelpers.construirUbicacionRequest(
                        comunaTexto = comunaOrigenTexto,
                        comunasDisponibles = comunas,
                        direccion = origenDireccion,
                        latitud = latOrigFinal,
                        longitud = lngOrigFinal,
                        comunaIdPreferida = comunaOrigenIdPreferida
                    ),
                    destino = FormHelpers.construirUbicacionRequest(
                        comunaTexto = comunaDestinoTexto,
                        comunasDisponibles = comunas,
                        direccion = destinoDireccion,
                        latitud = latDestFinal,
                        longitud = lngDestFinal,
                        comunaIdPreferida = comunaDestinoIdPreferida
                    ),
                    fechaHoraViaje = fechaHoraViaje,
                    fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                    numeroVuelo = numeroVuelo?.trim()?.ifBlank { null },
                    pasajeroIds = pasajeroIds.distinct(),
                    distanciaKm = estimacion.distanciaKm,
                    duracionEstimadaMinutos = estimacion.duracionMinutos,
                    montoEstimado = estimacion.montoCalculado
                )
                when (val res = viajeRepository.crearTraslado(req)) {
                    is Resultado.Exito -> {
                        val firma = firmaRutaTraslado(res.datos, res.datos.vehiculoId)
                        rutasCalculadasEnSesion = rutasCalculadasEnSesion + (
                            res.datos.id to RutaCacheEntrada(firma = firma, estimacion = estimacion)
                        )
                        if (ownerId > 0L) {
                            viajeRepository.actualizarEstimacionRutaLocal(res.datos.id, estimacion, ownerId)
                            notificacionesRepository?.registrarAccionPropiaTraslado(
                                ownerUserId = ownerId,
                                traslado = enriquecerTraslado(res.datos),
                                marcarAvisosComoLeidos = false
                            )
                        }
                        aplicarTrasladoActualizado(res.datos, ownerId)
                        publicarMensaje("Traslado creado exitosamente (#${res.datos.id})")
                        cargarComunas()
                        if (ownerId > 0L) {
                            cargarDatosInterno(ownerId = ownerId)
                        }
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> manejarErrorMutacionTraslado(
                        trasladoId = null,
                        ownerId = ownerId,
                        res = res
                    )
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            } finally {
                cargando = false
            }
        }
    }

    fun asignarConductor(
        trasladoId: Long,
        conductorId: Long,
        vehiculoId: Long,
        motivo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            cargando = true
            try {
                val trasladoActual = trasladoDetalle?.takeIf { it.id == trasladoId }
                    ?: traslados.find { it.id == trasladoId }
                val estimacion = trasladoActual?.let {
                    resolverEstimacionParaTraslado(
                        traslado = it,
                        vehiculoIdOverride = vehiculoId,
                        forzar = false
                    )
                }
                when (val res = viajeRepository.asignarTraslado(
                    trasladoId = trasladoId,
                    conductorId = conductorId,
                    vehiculoId = vehiculoId,
                    motivo = motivo,
                    distanciaKm = estimacion?.distanciaKm,
                    duracionEstimadaMinutos = estimacion?.duracionMinutos,
                    montoEstimado = estimacion?.montoCalculado
                )) {
                    is Resultado.Exito -> {
                        if (estimacion != null) {
                            val firma = firmaRutaTraslado(res.datos, vehiculoId)
                            rutasCalculadasEnSesion = rutasCalculadasEnSesion + (
                                res.datos.id to RutaCacheEntrada(firma = firma, estimacion = estimacion)
                            )
                            if (ownerId > 0L) {
                                viajeRepository.actualizarEstimacionRutaLocal(res.datos.id, estimacion, ownerId)
                            }
                        }
                        if (ownerId > 0L) {
                            notificacionesRepository?.registrarAccionPropiaTraslado(
                                ownerUserId = ownerId,
                                traslado = enriquecerTraslado(res.datos),
                                marcarAvisosComoLeidos = true
                            )
                        }
                        aplicarTrasladoActualizado(res.datos, ownerId)
                        publicarMensaje("Traslado asignado correctamente")
                        if (ownerId > 0L) {
                            cargarDatosInterno(
                                ownerId = ownerId,
                                incluirFlotaInactiva = true,
                                cargarConductores = true
                            )
                        }
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> manejarErrorMutacionTraslado(
                        trasladoId = trasladoId,
                        ownerId = ownerId,
                        res = res,
                        incluirFlotaInactiva = true,
                        cargarConductores = true
                    )
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            } finally {
                cargando = false
            }
        }
    }

    fun editarRuta(
        trasladoId: Long,
        origen: UbicacionRequestDto,
        destino: UbicacionRequestDto,
        fechaHoraViaje: String,
        fechaHoraTerminoEstimado: String,
        numeroVuelo: String? = null,
        motivo: String? = null,
        estimacionRutaPrevia: EstimacionRuta? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            val esAdmin = session?.rol.equals("ADMINISTRADOR", ignoreCase = true)
            cargando = true
            try {
                val trasladoActual = trasladoDetalle?.takeIf { it.id == trasladoId }
                    ?: traslados.find { it.id == trasladoId }
                val tipoVeh = tipoVehiculoPara(trasladoActual?.vehiculoId)
                val estimacion = estimacionRutaPrevia ?: estimarRutaLibre(
                    origenDireccion = origen.direccion,
                    origenComuna = origen.comuna ?: nombreComuna(origen.comunaId),
                    latOrigen = origen.latitud,
                    lngOrigen = origen.longitud,
                    destinoDireccion = destino.direccion,
                    destinoComuna = destino.comuna ?: nombreComuna(destino.comunaId),
                    latDestino = destino.latitud,
                    lngDestino = destino.longitud,
                    fechaHoraViaje = fechaHoraViaje,
                    fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                    tipoVehiculo = tipoVeh
                )
                val origenConCoords = if (origen.latitud == null && origen.longitud == null && estimacion.origenCoords != null) {
                    origen.copy(
                        latitud = estimacion.origenCoords.latitud,
                        longitud = estimacion.origenCoords.longitud
                    )
                } else {
                    origen
                }
                val destinoConCoords = if (destino.latitud == null && destino.longitud == null && estimacion.destinoCoords != null) {
                    destino.copy(
                        latitud = estimacion.destinoCoords.latitud,
                        longitud = estimacion.destinoCoords.longitud
                    )
                } else {
                    destino
                }

                val req = EditarTrasladoRequest(
                    origen = origenConCoords,
                    destino = destinoConCoords,
                    fechaHoraViaje = fechaHoraViaje,
                    fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                    numeroVuelo = numeroVuelo?.trim()?.ifBlank { null }?.take(30),
                    motivo = motivo?.trim()?.ifBlank { null },
                    distanciaKm = estimacion.distanciaKm,
                    duracionEstimadaMinutos = estimacion.duracionMinutos,
                    montoEstimado = estimacion.montoCalculado
                )
                when (val res = viajeRepository.editarRuta(trasladoId, req)) {
                    is Resultado.Exito -> {
                        val firma = firmaRutaTraslado(res.datos, res.datos.vehiculoId)
                        rutasCalculadasEnSesion = rutasCalculadasEnSesion + (
                            res.datos.id to RutaCacheEntrada(firma = firma, estimacion = estimacion)
                        )
                        if (ownerId > 0L) {
                            viajeRepository.actualizarEstimacionRutaLocal(res.datos.id, estimacion, ownerId)
                            notificacionesRepository?.registrarAccionPropiaTraslado(
                                ownerUserId = ownerId,
                                traslado = enriquecerTraslado(res.datos),
                                marcarAvisosComoLeidos = true
                            )
                        }
                        aplicarTrasladoActualizado(res.datos, ownerId)
                        publicarMensaje("Ruta editada y tarifa actualizada correctamente")
                        cargarComunas()
                        if (ownerId > 0L) {
                            cargarDatosInterno(
                                ownerId = ownerId,
                                incluirFlotaInactiva = esAdmin,
                                cargarConductores = esAdmin
                            )
                        }
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> manejarErrorMutacionTraslado(
                        trasladoId = trasladoId,
                        ownerId = ownerId,
                        res = res,
                        incluirFlotaInactiva = esAdmin,
                        cargarConductores = esAdmin
                    )
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cambiarEstado(
        trasladoId: Long,
        nuevoEstado: EstadoViaje,
        motivo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            val esAdmin = session?.rol.equals("ADMINISTRADOR", ignoreCase = true)
            cargando = true
            try {
                val trasladoActual = trasladoDetalle?.takeIf { it.id == trasladoId }
                    ?: traslados.find { it.id == trasladoId }
                val estimacionCierre = if (nuevoEstado == EstadoViaje.FINALIZADO && trasladoActual != null) {
                    resolverEstimacionParaTraslado(traslado = trasladoActual, forzar = false)
                } else {
                    null
                }
                when (val res = viajeRepository.cambiarEstado(
                    trasladoId = trasladoId,
                    nuevoEstado = nuevoEstado.name,
                    motivo = motivo,
                    distanciaKm = estimacionCierre?.distanciaKm,
                    duracionEstimadaMinutos = estimacionCierre?.duracionMinutos,
                    montoEstimado = estimacionCierre?.montoCalculado
                )) {
                    is Resultado.Exito -> {
                        if (estimacionCierre != null) {
                            val firma = firmaRutaTraslado(res.datos, res.datos.vehiculoId)
                            rutasCalculadasEnSesion = rutasCalculadasEnSesion + (
                                res.datos.id to RutaCacheEntrada(firma = firma, estimacion = estimacionCierre)
                            )
                            if (ownerId > 0L) {
                                viajeRepository.actualizarEstimacionRutaLocal(res.datos.id, estimacionCierre, ownerId)
                            }
                        }
                        if (ownerId > 0L) {
                            notificacionesRepository?.registrarAccionPropiaTraslado(
                                ownerUserId = ownerId,
                                traslado = enriquecerTraslado(res.datos),
                                marcarAvisosComoLeidos = true
                            )
                        }
                        aplicarTrasladoActualizado(res.datos, ownerId)
                        publicarMensaje("Estado actualizado a ${TrasladoUiRules.etiquetaEstado(res.datos.estadoSeguro)}")
                        if (ownerId > 0L) {
                            cargarDatosInterno(
                                ownerId = ownerId,
                                incluirFlotaInactiva = esAdmin,
                                cargarConductores = esAdmin
                            )
                        }
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        publicarMensaje("Se requiere conexión a internet para cambiar el estado: ${res.mensaje}")
                    }
                    is Resultado.ErrorNegocio -> manejarErrorMutacionTraslado(
                        trasladoId = trasladoId,
                        ownerId = ownerId,
                        res = res,
                        incluirFlotaInactiva = esAdmin,
                        cargarConductores = esAdmin
                    )
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cancelarTraslado(
        trasladoId: Long,
        motivo: String,
        incluirFlotaInactiva: Boolean = false,
        cargarConductores: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            val esAdmin = session?.rol.equals("ADMINISTRADOR", ignoreCase = true)
            cargando = true
            when (val res = viajeRepository.cancelarTraslado(trasladoId, motivo)) {
                is Resultado.Exito -> {
                    if (ownerId > 0L) {
                        notificacionesRepository?.registrarAccionPropiaTraslado(
                            ownerUserId = ownerId,
                            traslado = enriquecerTraslado(res.datos),
                            marcarAvisosComoLeidos = true
                        )
                    }
                    aplicarTrasladoActualizado(res.datos, ownerId)
                    publicarMensaje("Traslado cancelado")
                    if (ownerId > 0L) {
                        cargarDatosInterno(
                            ownerId = ownerId,
                            incluirFlotaInactiva = incluirFlotaInactiva || esAdmin,
                            cargarConductores = cargarConductores || esAdmin
                        )
                    }
                    onSuccess()
                }
                is Resultado.ErrorRed -> publicarMensaje("Se requiere conexión a internet para cancelar el traslado.")
                is Resultado.ErrorNegocio -> manejarErrorMutacionTraslado(
                    trasladoId = trasladoId,
                    ownerId = ownerId,
                    res = res,
                    incluirFlotaInactiva = incluirFlotaInactiva || esAdmin,
                    cargarConductores = cargarConductores || esAdmin
                )
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
        }
    }

    fun cambiarEstadoVehiculo(
        vehiculoId: Long,
        activo: Boolean
    ) {
        viewModelScope.launch {
            vehiculoRepository?.let { repo ->
                when (val res = repo.cambiarEstadoVehiculo(vehiculoId, activo)) {
                    is Resultado.Exito -> {
                        publicarMensaje("Vehículo ${if (activo) "activado" else "desactivado"}")
                        cargarVehiculos(soloActivos = false)
                    }
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            }
        }
    }

    fun crearVehiculo(
        tipoTexto: String,
        marcaTexto: String,
        modeloTexto: String,
        patente: String,
        anio: Int,
        color: String?,
        capacidadPasajeros: Int,
        activo: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val repo = vehiculoRepository ?: return@launch
            cargando = true
            try {
                val req = FormHelpers.construirVehiculoRequest(
                    tipoTexto = tipoTexto,
                    marcaTexto = marcaTexto,
                    modeloTexto = modeloTexto,
                    tiposDisponibles = tiposVehiculo,
                    marcasDisponibles = marcasVehiculo,
                    modelosDisponibles = modelosVehiculo,
                    patente = patente,
                    anio = anio,
                    color = color,
                    capacidadPasajeros = capacidadPasajeros,
                    activo = activo
                )
                when (val res = repo.crearVehiculo(req)) {
                    is Resultado.Exito -> {
                        publicarMensaje("Vehículo creado con éxito (${res.datos.patente.orEmpty()})")
                        cargarVehiculos(soloActivos = false)
                        cargarCatalogosVehiculos()
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!res.sesionExpirada) {
                            val err = "Error (${res.codigo}): ${res.mensaje}"
                            publicarMensaje(err)
                            onError(err)
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun nombreComuna(comunaId: Long?): String? {
        if (comunaId == null) return null
        return comunas.find { it.idComuna == comunaId }?.nombreComuna
    }

    fun direccionConComuna(direccion: String?, comunaId: Long?): String {
        val dir = direccion?.trim().orEmpty().ifBlank { "Dirección sin especificar" }
        val comuna = nombreComuna(comunaId)
        return if (!comuna.isNullOrBlank() && !dir.contains(comuna, ignoreCase = true)) {
            "$dir · $comuna"
        } else {
            dir
        }
    }

    fun descripcionPasajeros(pasajeroIds: List<Long>?): String {
        val ids = pasajeroIds ?: emptyList()
        if (ids.isEmpty()) return "Sin pasajeros"
        return ids.joinToString(", ") { id ->
            pasajerosConocidos[id]?.let { "$it (#$id)" } ?: "Pasajero #$id"
        }
    }

    fun descripcionConductor(conductorId: Long?): String {
        if (conductorId == null) return "Sin asignar"
        conductoresActivos.find { it.usuarioId == conductorId }?.nombreCompleto
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        val actual = sessionManager.getCurrentSession()
        if (actual != null && actual.idUsuario == conductorId && actual.nombreCompleto.isNotBlank()) {
            return actual.nombreCompleto
        }
        return "Conductor #$conductorId"
    }

    fun descripcionUsuario(usuarioId: Long?): String {
        if (usuarioId == null) return "Sistema"
        val actual = sessionManager.getCurrentSession()
        if (actual != null && actual.idUsuario == usuarioId && actual.nombreCompleto.isNotBlank()) {
            return "${actual.nombreCompleto} (Tú)"
        }
        conductoresActivos.find { it.usuarioId == usuarioId }?.nombreCompleto
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return "Usuario #$usuarioId"
    }

    // --- CU-13: PAGO WEBPAY INTEGRACIÓN Y BOLETA ---

    fun iniciarPagoWebpay(
        trasladoId: Long,
        monto: BigDecimal? = null,
        returnUrl: String? = null,
        onUrlLista: (String) -> Unit = {}
    ) {
        if (procesandoPagoWebpay) return
        val repo = pagoWebpayRepository ?: run {
            val msg = "Servicio de pagos Webpay no disponible."
            errorPagoWebpay = msg
            publicarMensaje(msg)
            return
        }
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) return@launch
            val ownerId = session.idUsuario
            asegurarAislamientoUsuario(ownerId, session.rol)

            val actual = trasladoDetalle?.takeIf { it.id == trasladoId }
                ?: traslados.find { it.id == trasladoId }
            if (actual != null && !TrasladoUiRules.puedePagarWebpay(
                    rol = session.rol,
                    estado = actual.estadoSeguro,
                    estadoPago = actual.estadoPagoNormalizado,
                    modoOffline = false
                )
            ) {
                val msg = when {
                    !session.rol.equals("ADMINISTRADOR", ignoreCase = true) ->
                        "Solo el administrador de empresa puede iniciar pagos Webpay."
                    actual.pagoAprobado ->
                        "Este traslado ya cuenta con un pago aprobado."
                    else ->
                        "Un traslado cancelado no admite pago con Webpay."
                }
                errorPagoWebpay = msg
                publicarMensaje(msg)
                return@launch
            }

            procesandoPagoWebpay = true
            errorPagoWebpay = null
            ultimoResultadoWebpay = null

            // El monto siempre proviene del cálculo del sistema/ruta (nunca de ingreso libre del admin)
            val montoSistema = when {
                actual != null -> {
                    val est = resolverEstimacionParaTraslado(actual, forzar = false)
                    actual.montoCalculado ?: est.montoCalculado
                }
                monto != null && monto > BigDecimal.ZERO -> monto
                else -> null
            }
            if (montoSistema == null || montoSistema <= BigDecimal.ZERO) {
                val msg = "No se pudo calcular el monto del viaje a partir de la ruta."
                errorPagoWebpay = msg
                publicarMensaje(msg)
                procesandoPagoWebpay = false
                return@launch
            }

            when (val res = repo.iniciarPagoWebpay(trasladoId = trasladoId, monto = montoSistema, returnUrl = returnUrl)) {
                is Resultado.Exito -> {
                    if (!esMismaSesionActiva(ownerId)) {
                        procesandoPagoWebpay = false
                        return@launch
                    }
                    val resp = res.datos
                    val url = resp.url.orEmpty().trim()
                    val token = resp.token.orEmpty().trim()
                    pagoWebpayPendiente = PagoWebpayPendiente(
                        trasladoId = resp.trasladoId,
                        monto = resp.monto ?: montoSistema,
                        buyOrder = resp.buyOrder.orEmpty(),
                        sessionId = resp.sessionId.orEmpty(),
                        url = url,
                        token = token,
                        ambiente = resp.ambienteSeguro,
                        navegadorAbierto = false,
                        confirmacionAutomaticaIntentada = false
                    )
                    onUrlLista(url)
                }
                is Resultado.ErrorRed -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ErrorNegocio -> {
                    if (esMismaSesionActiva(ownerId) && !res.sesionExpirada) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                        when (res.codigo) {
                            409 -> refrescarTrasladoTrasConflicto(
                                trasladoId = trasladoId,
                                ownerId = ownerId,
                                incluirFlotaInactiva = true,
                                cargarConductores = true
                            )
                            404 -> eliminarTrasladoDeEstado(trasladoId, ownerId)
                        }
                    }
                }
                is Resultado.OperacionPendiente -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ResultadoIncierto -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
            }
            procesandoPagoWebpay = false
        }
    }

    fun marcarWebpayNavegadorAbierto(trasladoId: Long) {
        val actual = pagoWebpayPendiente ?: return
        if (actual.trasladoId == trasladoId) {
            pagoWebpayPendiente = actual.copy(
                navegadorAbierto = true,
                confirmacionAutomaticaIntentada = false
            )
        }
    }

    fun confirmarPagoWebpay(
        trasladoId: Long,
        cancelado: Boolean = false
    ) {
        if (procesandoPagoWebpay) return
        val pendiente = pagoWebpayPendiente?.takeIf { it.trasladoId == trasladoId } ?: return
        val repo = pagoWebpayRepository ?: run {
            val msg = "Servicio de pagos Webpay no disponible."
            errorPagoWebpay = msg
            publicarMensaje(msg)
            return
        }
        pagoWebpayPendiente = pendiente.copy(confirmacionAutomaticaIntentada = true)

        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) return@launch
            val ownerId = session.idUsuario
            asegurarAislamientoUsuario(ownerId, session.rol)

            procesandoPagoWebpay = true
            errorPagoWebpay = null
            when (val res = repo.confirmarPagoWebpay(
                trasladoId = trasladoId,
                tokenWs = pendiente.token,
                cancelado = cancelado,
                monto = pendiente.monto,
                ownerUserId = ownerId
            )) {
                is Resultado.Exito -> {
                    if (!esMismaSesionActiva(ownerId)) {
                        procesandoPagoWebpay = false
                        return@launch
                    }
                    val confirmacion = res.datos
                    // El token transitorio se descarta de memoria inmediatamente al concluir la confirmación
                    pagoWebpayPendiente = null
                    ultimoResultadoWebpay = confirmacion
                    pagosConfirmadosEnSesion = pagosConfirmadosEnSesion + (trasladoId to confirmacion)
                    sessionManager.guardarPagoConfirmado(confirmacion)

                    traslados = traslados.map { t ->
                        if (t.id == trasladoId) TrasladoUiRules.aplicarPagoEnTraslado(t, confirmacion) else t
                    }
                    trasladoDetalle?.takeIf { it.id == trasladoId }?.let { det ->
                        trasladoDetalle = TrasladoUiRules.aplicarPagoEnTraslado(det, confirmacion)
                    }
                    val trasladoConPago = trasladoDetalle?.takeIf { it.id == trasladoId }
                        ?: traslados.find { it.id == trasladoId }
                    if (trasladoConPago != null) {
                        viajeRepository.sincronizarResumenPagoYEvaluacionLocal(trasladoConPago, ownerId)
                        notificacionesRepository?.registrarEstadoConocidoTraslado(ownerId, trasladoConPago)
                    }
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)

                    val aviso = if (confirmacion.estaAprobado) {
                        val boleta = confirmacion.numeroBoleta?.takeIf { it.isNotBlank() }
                        if (boleta != null) {
                            "Pago Webpay aprobado. Boleta emitida: $boleta."
                        } else {
                            "Pago Webpay aprobado correctamente."
                        }
                    } else {
                        "Pago Webpay rechazado o cancelado. Puedes reintentar el pago."
                    }
                    publicarMensaje(aviso)

                    // Refrescar estado autoritativo del traslado, su historial y la bandeja de avisos
                    when (val detRes = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerId)) {
                        is Resultado.Exito -> {
                            val enriquecido = enriquecerTraslado(detRes.datos)
                            viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerId)
                            notificacionesRepository?.registrarEstadoConocidoTraslado(ownerId, enriquecido)
                            aplicarTrasladoActualizado(enriquecido, ownerId)
                        }
                        else -> Unit
                    }
                    reconciliarTrasladosEnSegundoPlano(trasladoPrioritarioId = trasladoId)
                }
                is Resultado.ErrorRed -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ErrorNegocio -> {
                    if (esMismaSesionActiva(ownerId) && !res.sesionExpirada) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                        when (res.codigo) {
                            403, 404, 409 -> {
                                pagoWebpayPendiente = null
                                if (res.codigo == 409) {
                                    refrescarTrasladoTrasConflicto(
                                        trasladoId = trasladoId,
                                        ownerId = ownerId,
                                        incluirFlotaInactiva = true,
                                        cargarConductores = true
                                    )
                                } else if (res.codigo == 404) {
                                    eliminarTrasladoDeEstado(trasladoId, ownerId)
                                }
                            }
                        }
                    }
                }
                is Resultado.OperacionPendiente -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ResultadoIncierto -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorPagoWebpay = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
            }
            procesandoPagoWebpay = false
        }
    }

    fun cancelarFlujoWebpayLocal() {
        pagoWebpayPendiente = null
        errorPagoWebpay = null
    }

    fun limpiarErrorPagoWebpay() {
        errorPagoWebpay = null
    }

    // --- CU-14: CALIFICAR SERVICIO Y CONDUCTOR EN TRASLADOS FINALIZADOS ---

    fun evaluarTraslado(
        trasladoId: Long,
        calificacion: Int,
        comentario: String?,
        onSuccess: () -> Unit = {}
    ) {
        if (enviandoEvaluacion) return
        val errorValidacion = TrasladoUiRules.validarEvaluacion(calificacion, comentario)
        if (errorValidacion != null) {
            errorEvaluacion = errorValidacion
            publicarMensaje(errorValidacion)
            return
        }

        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) return@launch
            val ownerId = session.idUsuario
            val rolNorm = TrasladoUiRules.normalizarRol(session.rol)
            hidratarResumenesConfirmados()
            asegurarAislamientoUsuario(ownerId, session.rol)

            // Solo el pasajero (SOLICITANTE) puede calificar un traslado; ADMINISTRADOR y CONDUCTOR nunca.
            if (rolNorm != "SOLICITANTE") {
                val msg = "Solo el pasajero puede calificar este traslado."
                errorEvaluacion = msg
                publicarMensaje(msg)
                return@launch
            }

            val actual = trasladoDetalle?.takeIf { it.id == trasladoId }
                ?: traslados.find { it.id == trasladoId }
            val localPrevio = viajeRepository.obtenerViajeLocalPorId(trasladoId, ownerId)
            val yaEvaluado = actual?.estaEvaluado == true ||
                evaluacionesEnSesion.containsKey(trasladoId) ||
                sessionManager.obtenerEvaluacionesConfirmadas().containsKey(trasladoId) ||
                localPrevio?.let { it.evaluado || it.calificacion != null } == true

            if (yaEvaluado) {
                val msg = "Este traslado ya fue calificado. Solo se permite una calificación por traslado."
                errorEvaluacion = msg
                publicarMensaje(msg)
                actual?.let { t ->
                    if (!t.estaEvaluado) {
                        val bloqueado = t.copy(evaluado = true)
                        traslados = TrasladoUiRules.reconciliarTrasladoEnLista(traslados, bloqueado)
                        if (trasladoDetalle?.id == trasladoId) {
                            trasladoDetalle = bloqueado
                        }
                    }
                }
                return@launch
            }

            if (actual != null && !TrasladoUiRules.puedeEvaluarTraslado(
                    rol = session.rol,
                    estado = actual.estadoSeguro,
                    evaluado = false,
                    modoOffline = false
                )
            ) {
                val msg = "Solo puedes evaluar traslados en estado FINALIZADO."
                errorEvaluacion = msg
                publicarMensaje(msg)
                return@launch
            }

            enviandoEvaluacion = true
            errorEvaluacion = null
            when (val res = viajeRepository.evaluarTraslado(
                trasladoId = trasladoId,
                calificacion = calificacion,
                comentario = comentario,
                ownerUserId = ownerId
            )) {
                is Resultado.Exito -> {
                    if (!esMismaSesionActiva(ownerId)) {
                        enviandoEvaluacion = false
                        return@launch
                    }
                    val eval = res.datos
                    evaluacionesEnSesion = evaluacionesEnSesion + (trasladoId to eval)
                    sessionManager.guardarEvaluacionConfirmada(eval)
                    val conductorObjetivo = eval.conductorId ?: actual?.conductorId
                    registrarReputacionConductor(
                        conductorId = conductorObjetivo,
                        promedio = eval.promedioCalificacionConductor,
                        total = eval.totalEvaluacionesConductor
                    )

                    var listaActualizada = traslados.map { t ->
                        if (t.id == trasladoId) TrasladoUiRules.aplicarEvaluacionEnTraslado(t, eval) else t
                    }
                    if (conductorObjetivo != null) {
                        listaActualizada = TrasladoUiRules.aplicarReputacionConductorEnLista(
                            lista = listaActualizada,
                            conductorId = conductorObjetivo,
                            promedio = eval.promedioCalificacionConductor,
                            totalEvaluaciones = eval.totalEvaluacionesConductor
                        )
                    }
                    traslados = listaActualizada
                    trasladoDetalle?.takeIf { it.id == trasladoId }?.let { det ->
                        trasladoDetalle = TrasladoUiRules.aplicarEvaluacionEnTraslado(det, eval)
                    }
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)

                    val repTexto = TrasladoUiRules.formatearReputacionConductor(
                        eval.promedioCalificacionConductor,
                        eval.totalEvaluacionesConductor
                    )
                    val aviso = if (repTexto != null) {
                        "Evaluación registrada ($calificacion/5). Conductor: $repTexto."
                    } else {
                        "Evaluación registrada correctamente ($calificacion/5)."
                    }
                    publicarMensaje(aviso)
                    onSuccess()
                }
                is Resultado.ErrorRed -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorEvaluacion = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ErrorNegocio -> {
                    if (esMismaSesionActiva(ownerId) && !res.sesionExpirada) {
                        errorEvaluacion = res.mensaje
                        publicarMensaje(res.mensaje)
                        when (res.codigo) {
                            409 -> {
                                refrescarTrasladoTrasConflicto(
                                    trasladoId = trasladoId,
                                    ownerId = ownerId,
                                    incluirFlotaInactiva = false,
                                    cargarConductores = false
                                )
                                // Si el traslado sigue FINALIZADO y el backend devolvió 409 (ya evaluado)
                                // sin enviar `evaluado=true` en el DTO, bloqueamos la re-evaluación local.
                                val vigente = trasladoDetalle?.takeIf { it.id == trasladoId }
                                    ?: traslados.find { it.id == trasladoId }
                                if (vigente != null &&
                                    TrasladoUiRules.normalizarEstado(vigente.estadoSeguro) == "FINALIZADO" &&
                                    !vigente.estaEvaluado
                                ) {
                                    val marcaEvaluado = EvaluacionTrasladoResponse(
                                        evaluacionId = 0L,
                                        trasladoId = trasladoId,
                                        conductorId = vigente.conductorId,
                                        calificacion = 0,
                                        comentario = null
                                    )
                                    evaluacionesEnSesion = evaluacionesEnSesion + (trasladoId to marcaEvaluado)
                                    sessionManager.guardarEvaluacionConfirmada(marcaEvaluado)
                                    val bloqueado = vigente.copy(evaluado = true)
                                    viajeRepository.sincronizarResumenPagoYEvaluacionLocal(bloqueado, ownerId)
                                    traslados = TrasladoUiRules.reconciliarTrasladoEnLista(traslados, bloqueado)
                                    if (trasladoDetalle?.id == trasladoId) {
                                        trasladoDetalle = bloqueado
                                    }
                                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                                }
                            }
                            404 -> eliminarTrasladoDeEstado(trasladoId, ownerId)
                        }
                    }
                }
                is Resultado.OperacionPendiente -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorEvaluacion = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
                is Resultado.ResultadoIncierto -> {
                    if (esMismaSesionActiva(ownerId)) {
                        errorEvaluacion = res.mensaje
                        publicarMensaje(res.mensaje)
                    }
                }
            }
            enviandoEvaluacion = false
        }
    }

    fun limpiarErrorEvaluacion() {
        errorEvaluacion = null
    }

    fun reputacionConductorPara(
        conductorId: Long?,
        promedioFallback: Double? = null,
        totalFallback: Int? = null
    ): ReputacionConductor? {
        if (conductorId != null) {
            reputacionConductores[conductorId]?.let { return it }
            conductoresActivos.find { it.usuarioId == conductorId }?.let { c ->
                val p = c.promedioCalificacionConductor
                val t = c.totalEvaluacionesConductor
                if (p != null && t != null && t > 0) {
                    return ReputacionConductor(p, t)
                }
            }
        }
        if (promedioFallback != null && totalFallback != null && totalFallback > 0) {
            return ReputacionConductor(promedioFallback, totalFallback)
        }
        return null
    }

    fun descripcionConductorConReputacion(
        conductorId: Long?,
        promedioFallback: Double? = null,
        totalFallback: Int? = null
    ): String {
        val base = descripcionConductor(conductorId)
        if (conductorId == null) return base
        val rep = reputacionConductorPara(conductorId, promedioFallback, totalFallback)
        val badge = TrasladoUiRules.formatearReputacionConductor(rep?.promedio, rep?.totalEvaluaciones)
        return if (badge != null) "$base · $badge" else base
    }

    fun descripcionVehiculo(vehiculoId: Long?): String {
        if (vehiculoId == null) return "Sin asignar"
        val v = vehiculos.find { it.id == vehiculoId }
        return if (v != null) {
            listOfNotNull(v.marca, v.modelo, v.patente).joinToString(" · ")
        } else {
            "Vehículo #$vehiculoId"
        }
    }
}
