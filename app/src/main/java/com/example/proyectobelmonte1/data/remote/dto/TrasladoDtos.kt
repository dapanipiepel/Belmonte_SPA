package com.example.proyectobelmonte1.data.remote.dto

data class UbicacionDto(
    val comunaId: Long? = null,
    val direccion: String,
    val latitud: Double? = null,
    val longitud: Double? = null
)

data class CrearTrasladoRequest(
    val pasajero: String,
    val origen: UbicacionDto,
    val destino: UbicacionDto,
    val fechaHoraViaje: String,
    val numeroVuelo: String? = null,
    val motivo: String? = null
)

data class TrasladoResponse(
    val id: Long,
    val pasajero: String,
    val solicitanteId: Long? = null,
    val solicitanteNombre: String? = null,
    val conductorId: Long? = null,
    val conductorNombre: String? = null,
    val vehiculoId: Long? = null,
    val vehiculoPatente: String? = null,
    val origen: UbicacionDto,
    val destino: UbicacionDto,
    val fechaHoraViaje: String,
    val fechaHoraTerminoEstimado: String? = null,
    val numeroVuelo: String? = null,
    val estado: String,
    val motivo: String? = null
)

data class AsignarTrasladoRequest(
    val conductorId: Long,
    val vehiculoId: Long? = null,
    val motivo: String? = null
)

data class EditarTrasladoRequest(
    val origen: UbicacionDto? = null,
    val destino: UbicacionDto? = null,
    val fechaHoraViaje: String? = null,
    val fechaHoraTerminoEstimado: String? = null,
    val numeroVuelo: String? = null,
    val motivo: String? = null
)

data class CambiarEstadoTrasladoRequest(
    val estado: String,
    val motivo: String? = null
)

data class CancelarTrasladoRequest(
    val motivo: String
)

data class HistorialTrasladoDto(
    val id: Long,
    val trasladoId: Long,
    val estadoAnterior: String? = null,
    val estadoNuevo: String,
    val usuarioAccion: String? = null,
    val motivo: String? = null,
    val fechaHora: String
)

data class OperacionEstadoResponse(
    val estado: String, // PENDIENTE, COMPLETADA, NO_DISPONIBLE
    val codigo: Int? = null,
    val resultado: Any? = null
)
