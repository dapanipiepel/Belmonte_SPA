package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class UbicacionRequestDto(
    @SerializedName("comunaId") val comunaId: Long,
    @SerializedName("direccion") val direccion: String,
    @SerializedName("latitud") val latitud: Double? = null,
    @SerializedName("longitud") val longitud: Double? = null
)

data class UbicacionResponseDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("comunaId") val comunaId: Long? = null,
    @SerializedName("direccion") val direccion: String? = null,
    @SerializedName("latitud") val latitud: Double? = null,
    @SerializedName("longitud") val longitud: Double? = null
) {
    val direccionSegura: String
        get() = direccion.orEmpty()
}

data class CrearTrasladoRequest(
    @SerializedName("origen") val origen: UbicacionRequestDto,
    @SerializedName("destino") val destino: UbicacionRequestDto,
    @SerializedName("fechaHoraViaje") val fechaHoraViaje: String,
    @SerializedName("fechaHoraTerminoEstimado") val fechaHoraTerminoEstimado: String,
    @SerializedName("numeroVuelo") val numeroVuelo: String? = null,
    @SerializedName("pasajeroIds") val pasajeroIds: List<Long>
)

data class TrasladoResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("solicitanteId") val solicitanteId: Long? = null,
    @SerializedName("conductorId") val conductorId: Long? = null,
    @SerializedName("vehiculoId") val vehiculoId: Long? = null,
    @SerializedName("origen") val origen: UbicacionResponseDto? = null,
    @SerializedName("destino") val destino: UbicacionResponseDto? = null,
    @SerializedName("fechaHoraViaje") val fechaHoraViaje: String? = null,
    @SerializedName("fechaHoraTerminoEstimado") val fechaHoraTerminoEstimado: String? = null,
    @SerializedName("numeroVuelo") val numeroVuelo: String? = null,
    @SerializedName("pasajeroIds") val pasajeroIds: List<Long>? = null,
    @SerializedName("estado") val estado: String? = null
) {
    val estadoSeguro: String
        get() = estado ?: "PENDIENTE"

    val pasajerosSeguros: List<Long>
        get() = pasajeroIds ?: emptyList()

    val resumenPasajeros: String
        get() {
            val ids = pasajerosSeguros
            return when {
                ids.isEmpty() -> "Sin pasajeros"
                ids.size == 1 -> "Pasajero #${ids.first()}"
                else -> "${ids.size} pasajeros (${ids.joinToString(", ") { "#$it" }})"
            }
        }
}

data class AsignarTrasladoRequest(
    @SerializedName("conductorId") val conductorId: Long,
    @SerializedName("vehiculoId") val vehiculoId: Long,
    @SerializedName("motivo") val motivo: String? = null
)

data class EditarTrasladoRequest(
    @SerializedName("origen") val origen: UbicacionRequestDto,
    @SerializedName("destino") val destino: UbicacionRequestDto,
    @SerializedName("fechaHoraViaje") val fechaHoraViaje: String,
    @SerializedName("fechaHoraTerminoEstimado") val fechaHoraTerminoEstimado: String,
    @SerializedName("numeroVuelo") val numeroVuelo: String? = null,
    @SerializedName("motivo") val motivo: String? = null
)

data class CambiarEstadoTrasladoRequest(
    @SerializedName("estado") val estado: String,
    @SerializedName("motivo") val motivo: String? = null
)

data class CancelarTrasladoRequest(
    @SerializedName("motivo") val motivo: String
)

data class HistorialTrasladoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("tipo") val tipo: String? = null,
    @SerializedName("estado") val estado: String? = null,
    @SerializedName("usuarioId") val usuarioId: Long? = null,
    @SerializedName("fechaHora") val fechaHora: String? = null,
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("conductorAnteriorId") val conductorAnteriorId: Long? = null,
    @SerializedName("conductorNuevoId") val conductorNuevoId: Long? = null,
    @SerializedName("vehiculoAnteriorId") val vehiculoAnteriorId: Long? = null,
    @SerializedName("vehiculoNuevoId") val vehiculoNuevoId: Long? = null
)

data class OperacionEstadoResponse(
    @SerializedName("estado") val estado: String? = null, // PENDIENTE, COMPLETADA, NO_DISPONIBLE
    @SerializedName("codigo") val codigo: Int? = null,
    @SerializedName("resultado") val resultado: JsonElement? = null
)
