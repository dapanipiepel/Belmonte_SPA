package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class ViajeViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager.getInstance(application)
    private val viajeRepository: ViajeRepository
    private val vehiculoRepository: VehiculoRepository?
    private val catalogoRepository: CatalogoRepository?

    private val _notificaciones = MutableSharedFlow<String>()
    val notificaciones: SharedFlow<String> = _notificaciones.asSharedFlow()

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

    var conductoresActivos by mutableStateOf<List<UsuarioAuthDto>>(emptyList())
        private set

    var pasajerosEncontrados by mutableStateOf<List<PasajeroDto>>(emptyList())
        private set

    private var pasajerosConocidos by mutableStateOf<Map<Long, String>>(emptyMap())

    var historial by mutableStateOf<List<HistorialTrasladoDto>>(emptyList())
        private set

    var cargando by mutableStateOf(false)
        private set

    var mensaje by mutableStateOf("")
        private set

    var mensajeEventId by mutableLongStateOf(0L)
        private set

    init {
        val viajeDao = AppDatabase.getDatabase(application).viajeDao()
        val apiService = try {
            RetrofitClient.apiService
        } catch (_: Exception) {
            null
        }
        viajeRepository = ViajeRepository(
            viajeDao = viajeDao,
            apiService = apiService,
            ownerUserIdProvider = { sessionManager.getCurrentSession()?.idUsuario ?: 0L }
        )
        vehiculoRepository = apiService?.let { VehiculoRepository(it) }
        catalogoRepository = apiService?.let { CatalogoRepository(it) }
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

    fun limpiarEstado() {
        traslados = emptyList()
        trasladoDetalle = null
        viajesLocales = emptyList()
        vehiculos = emptyList()
        comunas = emptyList()
        empresas = emptyList()
        paises = emptyList()
        tiposDocumento = emptyList()
        tiposVehiculo = emptyList()
        marcasVehiculo = emptyList()
        modelosVehiculo = emptyList()
        conductoresActivos = emptyList()
        pasajerosEncontrados = emptyList()
        pasajerosConocidos = emptyMap()
        historial = emptyList()
        cargando = false
        mensaje = ""
        viewModelScope.launch {
            viajeRepository.limpiarCacheLocal()
        }
    }

    fun cargarDatos(
        incluirFlotaInactiva: Boolean = false,
        cargarConductores: Boolean = false
    ) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            if (session == null || !session.esActiva) {
                return@launch
            }
            val ownerId = session.idUsuario

            cargando = true
            viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)

            when (val res = viajeRepository.obtenerTrasladosRemotos(ownerId)) {
                is Resultado.Exito -> {
                    traslados = res.datos
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                }
                is Resultado.ErrorRed -> {
                    publicarMensaje(res.mensaje)
                    viajesLocales = viajeRepository.obtenerViajesLocales(ownerId)
                }
                is Resultado.ErrorNegocio -> {
                    if (!res.sesionExpirada) {
                        publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                    }
                }
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }

            cargarVehiculos(soloActivos = !incluirFlotaInactiva)
            if (cargarConductores) {
                cargarConductoresActivos()
            }
            cargando = false
        }
    }

    fun cargarVehiculos(soloActivos: Boolean? = true) {
        viewModelScope.launch {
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
    }

    fun cargarComunas() {
        viewModelScope.launch {
            catalogoRepository?.let { repo ->
                when (val res = repo.obtenerComunas()) {
                    is Resultado.Exito -> comunas = res.datos
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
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
        viewModelScope.launch {
            val repo = vehiculoRepository ?: return@launch
            when (val res = repo.obtenerTipos()) {
                is Resultado.Exito -> tiposVehiculo = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            when (val res = repo.obtenerMarcas()) {
                is Resultado.Exito -> marcasVehiculo = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            when (val res = repo.obtenerModelos()) {
                is Resultado.Exito -> modelosVehiculo = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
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
            catalogoRepository?.let { repo ->
                when (val res = repo.obtenerConductoresActivos()) {
                    is Resultado.Exito -> conductoresActivos = res.datos
                    is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                    is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                    is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                    is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
                }
            }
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
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            cargando = true
            if (comunas.isEmpty()) {
                cargarComunas()
            }
            if (vehiculos.isEmpty()) {
                cargarVehiculos(soloActivos = session?.rol.equals("ADMINISTRADOR", ignoreCase = true).not())
            }
            when (val res = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerId)) {
                is Resultado.Exito -> trasladoDetalle = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            when (val hist = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> historial = hist.datos
                is Resultado.ErrorRed -> publicarMensaje(hist.mensaje)
                is Resultado.ErrorNegocio -> if (!hist.sesionExpirada) publicarMensaje(hist.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(hist.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(hist.mensaje)
            }
            cargando = false
        }
    }

    fun cargarHistorial(trasladoId: Long) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> historial = res.datos
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje(res.mensaje)
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
        }
    }

    fun crearTraslado(
        comunaOrigenId: Long,
        origenDireccion: String,
        latOrigen: Double?,
        lngOrigen: Double?,
        comunaDestinoId: Long,
        destinoDireccion: String,
        latDestino: Double?,
        lngDestino: Double?,
        fechaHoraViaje: String,
        fechaHoraTerminoEstimado: String,
        pasajeroIds: List<Long>,
        numeroVuelo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            val req = CrearTrasladoRequest(
                origen = UbicacionRequestDto(
                    comunaId = comunaOrigenId,
                    direccion = origenDireccion,
                    latitud = if (latOrigen != null && lngOrigen != null) latOrigen else null,
                    longitud = if (latOrigen != null && lngOrigen != null) lngOrigen else null
                ),
                destino = UbicacionRequestDto(
                    comunaId = comunaDestinoId,
                    direccion = destinoDireccion,
                    latitud = if (latDestino != null && lngDestino != null) latDestino else null,
                    longitud = if (latDestino != null && lngDestino != null) lngDestino else null
                ),
                fechaHoraViaje = fechaHoraViaje,
                fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                numeroVuelo = numeroVuelo?.trim()?.ifBlank { null },
                pasajeroIds = pasajeroIds.distinct()
            )
            when (val res = viajeRepository.crearTraslado(req)) {
                is Resultado.Exito -> {
                    publicarMensaje("Traslado creado exitosamente (#${res.datos.id})")
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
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
            cargando = true
            when (val res = viajeRepository.asignarTraslado(trasladoId, conductorId, vehiculoId, motivo)) {
                is Resultado.Exito -> {
                    publicarMensaje("Traslado asignado correctamente")
                    cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
                    onSuccess()
                }
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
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
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            val req = EditarTrasladoRequest(
                origen = origen,
                destino = destino,
                fechaHoraViaje = fechaHoraViaje,
                fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
                numeroVuelo = numeroVuelo?.trim()?.ifBlank { null }?.take(30),
                motivo = motivo?.trim()?.ifBlank { null }
            )
            when (val res = viajeRepository.editarRuta(trasladoId, req)) {
                is Resultado.Exito -> {
                    publicarMensaje("Ruta editada correctamente")
                    cargarDatos(incluirFlotaInactiva = true, cargarConductores = true)
                    onSuccess()
                }
                is Resultado.ErrorRed -> publicarMensaje(res.mensaje)
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
        }
    }

    fun cambiarEstado(
        trasladoId: Long,
        nuevoEstado: EstadoViaje,
        motivo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.cambiarEstado(trasladoId, nuevoEstado.name, motivo)) {
                is Resultado.Exito -> {
                    publicarMensaje("Estado actualizado a ${nuevoEstado.name}")
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> {
                    publicarMensaje("Se requiere conexión a internet para cambiar el estado: ${res.mensaje}")
                }
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
                is Resultado.OperacionPendiente -> publicarMensaje(res.mensaje)
                is Resultado.ResultadoIncierto -> publicarMensaje(res.mensaje)
            }
            cargando = false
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
            cargando = true
            when (val res = viajeRepository.cancelarTraslado(trasladoId, motivo)) {
                is Resultado.Exito -> {
                    publicarMensaje("Traslado cancelado")
                    cargarDatos(
                        incluirFlotaInactiva = incluirFlotaInactiva,
                        cargarConductores = cargarConductores
                    )
                    onSuccess()
                }
                is Resultado.ErrorRed -> publicarMensaje("Se requiere conexión a internet para cancelar el traslado.")
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) publicarMensaje("Error (${res.codigo}): ${res.mensaje}")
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
        tipoId: Long,
        modeloId: Long,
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
            val req = VehiculoRequest(
                tipoId = tipoId,
                modeloId = modeloId,
                patente = patente.trim().uppercase(),
                anio = anio,
                color = color?.trim()?.ifBlank { null },
                capacidadPasajeros = capacidadPasajeros,
                activo = activo
            )
            when (val res = repo.crearVehiculo(req)) {
                is Resultado.Exito -> {
                    publicarMensaje("Vehículo creado con éxito (${res.datos.patente.orEmpty()})")
                    cargarVehiculos(soloActivos = false)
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
            cargando = false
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
        conductoresActivos.find { it.idUsuario == conductorId }?.nombreCompleto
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
        conductoresActivos.find { it.idUsuario == usuarioId }?.nombreCompleto
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return "Usuario #$usuarioId"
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
