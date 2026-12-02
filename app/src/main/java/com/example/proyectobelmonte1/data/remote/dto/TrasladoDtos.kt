package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class UbicacionRequestDto(
    @SerializedName("comunaId") val comunaId: Long? = null,
    @SerializedName("comuna") val comuna: String? = null,
    @SerializedName("regionId") val regionId: Long? = null,
    @SerializedName("region") val region: String? = null,
    @SerializedName("pais") val pais: String? = null,
    @SerializedName("direccion") val direccion: String,
    @SerializedName("latitud") val latitud: Double? = null,
    @SerializedName("longitud") val longitud: Double? = null
) {
    constructor(
        comunaId: Long,
        direccion: String,
        latitud: Double? = null,
        longitud: Double? = null
    ) : this(
        comunaId = comunaId,
        comuna = null,
        regionId = null,
        region = null,
        pais = null,
        direccion = direccion,
        latitud = latitud,
        longitud = longitud
    )
}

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
    @SerializedName("pasajeroIds") val pasajeroIds: List<Long>,
    @SerializedName("distanciaKm") val distanciaKm: Double? = null,
    @SerializedName("duracionEstimadaMinutos") val duracionEstimadaMinutos: Int? = null,
    @SerializedName("montoEstimado") val montoEstimado: BigDecimal? = null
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
    @SerializedName("estado") val estado: String? = null,
    @SerializedName(value = "distanciaKm", alternate = ["distanciaEstimadaKm", "kilometros"]) val distanciaKm: Double? = null,
    @SerializedName(value = "duracionEstimadaMinutos", alternate = ["duracionMinutos", "tiempoEstimadoMinutos"]) val duracionEstimadaMinutos: Int? = null,
    @SerializedName(value = "montoCalculado", alternate = ["montoEstimado", "tarifaCalculada", "tarifa", "montoViaje"]) val montoCalculado: BigDecimal? = null,
    @SerializedName("fuenteRuta") val fuenteRuta: String? = null,
    @SerializedName("pagoId") val pagoId: Long? = null,
    @SerializedName(value = "montoPago", alternate = ["monto"]) val montoPago: BigDecimal? = null,
    @SerializedName("metodoPago") val metodoPago: String? = null,
    @SerializedName("estadoPago") val estadoPago: String? = null,
    @SerializedName("numeroBoleta") val numeroBoleta: String? = null,
    @SerializedName("fechaPago") val fechaPago: String? = null,
    @SerializedName("evaluado") val evaluado: Boolean? = null,
    @SerializedName("evaluacionId") val evaluacionId: Long? = null,
    @SerializedName("calificacion") val calificacion: Int? = null,
    @SerializedName(value = "comentarioEvaluacion", alternate = ["comentario"]) val comentarioEvaluacion: String? = null,
    @SerializedName(value = "fechaEvaluacion", alternate = ["fechaCreacionEvaluacion"]) val fechaEvaluacion: String? = null,
    @SerializedName("promedioCalificacionConductor") val promedioCalificacionConductor: Double? = null,
    @SerializedName("totalEvaluacionesConductor") val totalEvaluacionesConductor: Int? = null
) {
    val estadoSeguro: String
        get() = estado ?: "PENDIENTE"

    val pasajerosSeguros: List<Long>
        get() = pasajeroIds ?: emptyList()

    val estadoPagoNormalizado: String?
        get() = estadoPago?.trim()?.uppercase()?.ifBlank { null }

    val pagoAprobado: Boolean
        get() = estadoPagoNormalizado == "APROBADO"

    val montoVigente: BigDecimal?
        get() = montoPago ?: montoCalculado

    val estaEvaluado: Boolean
        get() = evaluado == true || evaluacionId != null || calificacion != null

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
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("distanciaKm") val distanciaKm: Double? = null,
    @SerializedName("duracionEstimadaMinutos") val duracionEstimadaMinutos: Int? = null,
    @SerializedName("montoEstimado") val montoEstimado: BigDecimal? = null
)

data class EditarTrasladoRequest(
    @SerializedName("origen") val origen: UbicacionRequestDto,
    @SerializedName("destino") val destino: UbicacionRequestDto,
    @SerializedName("fechaHoraViaje") val fechaHoraViaje: String,
    @SerializedName("fechaHoraTerminoEstimado") val fechaHoraTerminoEstimado: String,
    @SerializedName("numeroVuelo") val numeroVuelo: String? = null,
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("distanciaKm") val distanciaKm: Double? = null,
    @SerializedName("duracionEstimadaMinutos") val duracionEstimadaMinutos: Int? = null,
    @SerializedName("montoEstimado") val montoEstimado: BigDecimal? = null
)

data class CambiarEstadoTrasladoRequest(
    @SerializedName("estado") val estado: String,
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("distanciaKm") val distanciaKm: Double? = null,
    @SerializedName("duracionEstimadaMinutos") val duracionEstimadaMinutos: Int? = null,
    @SerializedName("montoEstimado") val montoEstimado: BigDecimal? = null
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
