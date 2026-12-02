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

data class PagoResumenTrasladoDto(
    @SerializedName(value = "pagoId", alternate = ["id", "pago_id"]) val pagoId: Long? = null,
    @SerializedName(value = "monto", alternate = ["montoPago", "monto_pago", "montoPagado"]) val monto: BigDecimal? = null,
    @SerializedName(value = "metodoPago", alternate = ["metodo_pago", "metodo"]) val metodoPago: String? = null,
    @SerializedName(value = "estadoPago", alternate = ["estado", "estado_pago", "estadoCobro", "status"]) val estadoPago: String? = null,
    @SerializedName(value = "pagado", alternate = ["aprobado", "pagoAprobado", "cobrado"]) val pagado: Boolean? = null,
    @SerializedName(value = "numeroBoleta", alternate = ["numero_boleta", "boleta", "folioBoleta"]) val numeroBoleta: String? = null,
    @SerializedName(value = "fechaPago", alternate = ["fecha_pago", "fechaConfirmacion"]) val fechaPago: String? = null
)

data class EvaluacionResumenTrasladoDto(
    @SerializedName(value = "evaluacionId", alternate = ["id", "evaluacion_id"]) val evaluacionId: Long? = null,
    @SerializedName(value = "calificacion", alternate = ["puntuacion", "puntaje", "estrellas"]) val calificacion: Int? = null,
    @SerializedName(value = "comentario", alternate = ["comentarioEvaluacion", "comentario_evaluacion"]) val comentario: String? = null,
    @SerializedName(value = "fechaCreacion", alternate = ["fechaEvaluacion", "fecha_creacion", "fecha_evaluacion"]) val fechaCreacion: String? = null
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
    @SerializedName(value = "pagoId", alternate = ["pago_id"]) val pagoId: Long? = null,
    @SerializedName(value = "montoPago", alternate = ["monto", "monto_pago", "montoPagado", "montoCobrado"]) val montoPago: BigDecimal? = null,
    @SerializedName(value = "metodoPago", alternate = ["metodo_pago"]) val metodoPago: String? = null,
    @SerializedName(value = "estadoPago", alternate = ["estado_pago", "estadoCobro", "estado_cobro"]) val estadoPago: String? = null,
    @SerializedName(value = "numeroBoleta", alternate = ["numero_boleta", "boleta", "folioBoleta"]) val numeroBoleta: String? = null,
    @SerializedName(value = "fechaPago", alternate = ["fecha_pago"]) val fechaPago: String? = null,
    @SerializedName(value = "evaluado", alternate = ["yaEvaluado", "calificado", "tieneEvaluacion"]) val evaluado: Boolean? = null,
    @SerializedName(value = "evaluacionId", alternate = ["evaluacion_id"]) val evaluacionId: Long? = null,
    @SerializedName(value = "calificacion", alternate = ["puntuacion", "puntaje", "estrellas"]) val calificacion: Int? = null,
    @SerializedName(value = "comentarioEvaluacion", alternate = ["comentario", "comentario_evaluacion"]) val comentarioEvaluacion: String? = null,
    @SerializedName(value = "fechaEvaluacion", alternate = ["fechaCreacionEvaluacion", "fecha_evaluacion"]) val fechaEvaluacion: String? = null,
    @SerializedName("promedioCalificacionConductor") val promedioCalificacionConductor: Double? = null,
    @SerializedName("totalEvaluacionesConductor") val totalEvaluacionesConductor: Int? = null,
    @SerializedName(value = "pagado", alternate = ["pagoAprobado", "estaPagado", "cobrado"]) val pagado: Boolean? = null,
    @SerializedName(value = "pago", alternate = ["pagoWebpay", "ultimoPago"]) val pago: PagoResumenTrasladoDto? = null,
    @SerializedName(value = "evaluacion", alternate = ["evaluacionTraslado"]) val evaluacion: EvaluacionResumenTrasladoDto? = null
) {
    val estadoSeguro: String
        get() = estado ?: "PENDIENTE"

    val pasajerosSeguros: List<Long>
        get() = pasajeroIds ?: emptyList()

    val pagoIdEfectivo: Long?
        get() = pagoId ?: pago?.pagoId

    val montoPagoEfectivo: BigDecimal?
        get() = montoPago ?: pago?.monto

    val metodoPagoEfectivo: String?
        get() = (metodoPago ?: pago?.metodoPago)?.trim()?.ifBlank { null }

    val numeroBoletaEfectivo: String?
        get() = (numeroBoleta ?: pago?.numeroBoleta)?.trim()?.ifBlank { null }

    val fechaPagoEfectiva: String?
        get() = (fechaPago ?: pago?.fechaPago)?.trim()?.ifBlank { null }

    val estadoPagoNormalizado: String?
        get() = normalizarEstadoPagoDto(
            estadoRaw = estadoPago ?: pago?.estadoPago,
            pagadoFlag = pagado ?: pago?.pagado,
            numeroBoleta = numeroBoletaEfectivo
        )

    val pagoAprobado: Boolean
        get() = estadoPagoNormalizado == "APROBADO"

    val montoVigente: BigDecimal?
        get() = montoPagoEfectivo ?: montoCalculado

    val evaluacionIdEfectivo: Long?
        get() = evaluacionId ?: evaluacion?.evaluacionId

    val calificacionEfectiva: Int?
        get() = (calificacion ?: evaluacion?.calificacion)?.takeIf { it in 1..5 }

    val comentarioEvaluacionEfectivo: String?
        get() = (comentarioEvaluacion ?: evaluacion?.comentario)?.trim()?.ifBlank { null }

    val fechaEvaluacionEfectiva: String?
        get() = (fechaEvaluacion ?: evaluacion?.fechaCreacion)?.trim()?.ifBlank { null }

    val estaEvaluado: Boolean
        get() = evaluado == true || evaluacionIdEfectivo != null || calificacionEfectiva != null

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

internal fun normalizarEstadoPagoDto(
    estadoRaw: String?,
    pagadoFlag: Boolean? = null,
    numeroBoleta: String? = null
): String? {
    val norm = estadoRaw?.trim()?.uppercase()?.ifBlank { null }
    return when (norm) {
        "APROBADO", "PAGADO", "COMPLETADO", "CONFIRMADO", "AUTHORIZED", "PAID", "APPROVED" -> "APROBADO"
        "RECHAZADO", "FALLIDO", "ANULADO", "CANCELADO_PAGO", "REJECTED", "FAILED" -> "RECHAZADO"
        "PENDIENTE", "SIN_PAGO", "NO_PAGADO", "IMPAGO", "PENDING", "UNPAID" -> {
            if (pagadoFlag == true || !numeroBoleta.isNullOrBlank()) "APROBADO" else null
        }
        null -> if (pagadoFlag == true || !numeroBoleta.isNullOrBlank()) "APROBADO" else null
        else -> if (pagadoFlag == true || !numeroBoleta.isNullOrBlank()) "APROBADO" else norm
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
