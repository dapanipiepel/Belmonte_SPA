package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearVehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoDto
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Vehiculo
import com.example.proyectobelmonte1.model.Viaje
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class ViajeViewModel(application: Application) : AndroidViewModel(application) {

    private val viajeRepository: ViajeRepository
    private val vehiculoRepository: VehiculoRepository?

    private val _notificaciones = MutableSharedFlow<String>()
    val notificaciones: SharedFlow<String> = _notificaciones.asSharedFlow()

    var traslados by mutableStateOf<List<TrasladoResponse>>(emptyList())
        private set

    var viajesLocales by mutableStateOf<List<Viaje>>(emptyList())
        private set

    var viajes by mutableStateOf<List<Viaje>>(emptyList())
        private set

    var vehiculos by mutableStateOf<List<VehiculoDto>>(emptyList())
        private set

    var vehiculosDisponibles by mutableStateOf<List<Vehiculo>>(
        listOf(
            Vehiculo(1, "Toyota", "HiAce (VAN)", "AB-123-CD", 12, true),
            Vehiculo(2, "Hyundai", "H1 (VAN)", "EF-456-GH", 8, true),
            Vehiculo(3, "Mercedes", "Sprinter (Minibús)", "IJ-789-KL", 19, true),
            Vehiculo(4, "Chevrolet", "Suburban (SUV)", "MN-012-OP", 6, false)
        )
    )

    var historial by mutableStateOf<List<HistorialTrasladoDto>>(emptyList())
        private set

    var cargando by mutableStateOf(false)
        private set

    var mensaje by mutableStateOf("")
        private set

    init {
        val viajeDao = AppDatabase.getDatabase(application).viajeDao()
        val apiService = try {
            RetrofitClient.apiService
        } catch (e: Exception) {
            null
        }
        viajeRepository = ViajeRepository(viajeDao, apiService)
        vehiculoRepository = apiService?.let { VehiculoRepository(it) }

        cargarDatos()
    }

    fun cargarDatos() {
        viewModelScope.launch {
            cargando = true
            viajesLocales = viajeRepository.obtenerViajesLocales()
            viajes = viajesLocales

            when (val res = viajeRepository.obtenerTrasladosRemotos()) {
                is Resultado.Exito -> {
                    traslados = res.datos
                    viajesLocales = viajeRepository.obtenerViajesLocales()
                    viajes = viajesLocales
                }
                is Resultado.ErrorRed -> {
                    mensaje = res.mensaje
                    viajesLocales = viajeRepository.obtenerViajesLocales()
                    viajes = viajesLocales
                }
                is Resultado.ErrorNegocio -> {
                    mensaje = "Error servidor (${res.codigo}): ${res.mensaje}"
                }
                Resultado.PendienteConfirmacion -> {
                    mensaje = "Operación previa en proceso de confirmación"
                }
            }

            cargarVehiculos()
            cargando = false
        }
    }

    fun cargarVehiculos() {
        viewModelScope.launch {
            vehiculoRepository?.let { repo ->
                when (val res = repo.obtenerVehiculos()) {
                    is Resultado.Exito -> vehiculos = res.datos
                    is Resultado.ErrorRed -> mensaje = "Error de red al cargar vehículos"
                    is Resultado.ErrorNegocio -> mensaje = res.mensaje
                    Resultado.PendienteConfirmacion -> {}
                }
            }
        }
    }

    fun cargarHistorial(trasladoId: Long) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> historial = res.datos
                is Resultado.ErrorRed -> mensaje = res.mensaje
                is Resultado.ErrorNegocio -> mensaje = res.mensaje
                Resultado.PendienteConfirmacion -> {}
            }
            cargando = false
        }
    }

    fun crearTraslado(
        pasajero: String,
        origenDireccion: String,
        latOrigen: Double?,
        lngOrigen: Double?,
        destinoDireccion: String,
        latDestino: Double?,
        lngDestino: Double?,
        fechaHoraViaje: String,
        numeroVuelo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            val req = CrearTrasladoRequest(
                pasajero = pasajero,
                origen = UbicacionDto(direccion = origenDireccion, latitud = latOrigen, longitud = lngOrigen),
                destino = UbicacionDto(direccion = destinoDireccion, latitud = latDestino, longitud = lngDestino),
                fechaHoraViaje = fechaHoraViaje,
                numeroVuelo = numeroVuelo
            )
            when (val res = viajeRepository.crearTraslado(req)) {
                is Resultado.Exito -> {
                    mensaje = "Traslado creado exitosamente"
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> mensaje = res.mensaje
                is Resultado.ErrorNegocio -> mensaje = "Error (${res.codigo}): ${res.mensaje}"
                Resultado.PendienteConfirmacion -> mensaje = "Creación registrada, pendiente confirmación."
            }
            cargando = false
        }
    }

    fun asignarConductor(
        trasladoId: Long,
        conductorId: Long,
        vehiculoId: Long? = null,
        motivo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.asignarTraslado(trasladoId, conductorId, vehiculoId, motivo)) {
                is Resultado.Exito -> {
                    mensaje = "Traslado asignado correctamente"
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> mensaje = res.mensaje
                is Resultado.ErrorNegocio -> mensaje = res.mensaje
                Resultado.PendienteConfirmacion -> mensaje = "Asignación enviada, confirmando red."
            }
            cargando = false
        }
    }

    fun asignarConductor(
        viaje: Viaje,
        conductor: String,
        vehiculo: Vehiculo
    ) {
        viewModelScope.launch {
            val viajeActualizado = viaje.copy(
                conductor = conductor,
                vehiculoId = vehiculo.id,
                estado = EstadoViaje.ASIGNADO
            )
            viajeRepository.guardarViajeLocal(viajeActualizado)
            cargarDatos()
            _notificaciones.emit("Viaje asignado a $conductor")
        }
    }

    fun editarRuta(
        trasladoId: Long,
        origen: UbicacionDto?,
        destino: UbicacionDto?,
        fechaHoraViaje: String?,
        motivo: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            val req = EditarTrasladoRequest(
                origen = origen,
                destino = destino,
                fechaHoraViaje = fechaHoraViaje,
                motivo = motivo
            )
            when (val res = viajeRepository.editarRuta(trasladoId, req)) {
                is Resultado.Exito -> {
                    mensaje = "Ruta editada correctamente"
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> mensaje = res.mensaje
                is Resultado.ErrorNegocio -> mensaje = res.mensaje
                Resultado.PendienteConfirmacion -> mensaje = "Edición enviada, confirmando red."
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
                    mensaje = "Estado actualizado a ${nuevoEstado.name}"
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> {
                    mensaje = "Se requiere conexión a internet para cambiar el estado de un viaje: ${res.mensaje}"
                }
                is Resultado.ErrorNegocio -> mensaje = res.mensaje
                Resultado.PendienteConfirmacion -> mensaje = "Cambio de estado en proceso."
            }
            cargando = false
        }
    }

    fun actualizarEstado(viaje: Viaje, nuevoEstado: EstadoViaje) {
        cambiarEstado(viaje.id, nuevoEstado)
    }

    fun cancelarTraslado(
        trasladoId: Long,
        motivo: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            cargando = true
            when (val res = viajeRepository.cancelarTraslado(trasladoId, motivo)) {
                is Resultado.Exito -> {
                    mensaje = "Traslado cancelado"
                    cargarDatos()
                    onSuccess()
                }
                is Resultado.ErrorRed -> mensaje = "Se requiere conexión a internet para cancelar el traslado."
                is Resultado.ErrorNegocio -> mensaje = res.mensaje
                Resultado.PendienteConfirmacion -> mensaje = "Cancelación registrada, confirmando red."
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
                        mensaje = "Vehículo ${if (activo) "activado" else "desactivado"}"
                        cargarVehiculos()
                    }
                    is Resultado.ErrorRed -> mensaje = res.mensaje
                    is Resultado.ErrorNegocio -> mensaje = res.mensaje
                    Resultado.PendienteConfirmacion -> mensaje = "Cambio de estado de vehículo pendiente."
                }
            }
        }
    }

    fun crearVehiculo(
        patente: String,
        marca: String,
        modelo: String,
        tipo: String,
        capacidad: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            vehiculoRepository?.let { repo ->
                val req = CrearVehiculoRequest(
                    patente = patente,
                    marca = marca,
                    modelo = modelo,
                    tipo = tipo,
                    capacidadPasajeros = capacidad
                )
                when (val res = repo.crearVehiculo(req)) {
                    is Resultado.Exito -> {
                        mensaje = "Vehículo creado con éxito"
                        cargarVehiculos()
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> mensaje = res.mensaje
                    is Resultado.ErrorNegocio -> mensaje = res.mensaje
                    Resultado.PendienteConfirmacion -> {}
                }
            }
        }
    }

    fun insertarViaje(viaje: Viaje) {
        viewModelScope.launch {
            viajeRepository.guardarViajeLocal(viaje)
            cargarDatos()
            mensaje = "Viaje guardado correctamente"
        }
    }

    fun obtenerVehiculo(id: Long?): Vehiculo? {
        return vehiculosDisponibles.find { it.id == id }
    }
}
