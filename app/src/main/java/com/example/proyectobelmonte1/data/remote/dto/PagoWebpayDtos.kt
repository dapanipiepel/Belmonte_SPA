package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

/**
 * Solicitud para iniciar una transacción de pago Webpay en ambiente de integración (CU-13).
 * Endpoint: POST /api/pagos/webpay/iniciar
 */
data class IniciarWebpayRequest(
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("monto") val monto: BigDecimal,
    @SerializedName("returnUrl") val returnUrl: String? = null
)

/**
 * Respuesta al iniciar Webpay integración.
 * El campo [token] es estrictamente transitorio y no debe persistirse en Room ni exponerse en logs.
 */
data class IniciarWebpayResponse(
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("monto") val monto: BigDecimal? = null,
    @SerializedName("buyOrder") val buyOrder: String? = null,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("token") val token: String? = null,
    @SerializedName("ambiente") val ambiente: String? = null
) {
    val ambienteSeguro: String
        get() = ambiente?.trim()?.uppercase()?.ifBlank { null } ?: "INTEGRACION"

    override fun toString(): String {
        return "IniciarWebpayResponse(trasladoId=$trasladoId, monto=$monto, buyOrder=$buyOrder, " +
            "sessionId=[REDACTED], url=${url?.substringBefore('?')}, token=[REDACTED], ambiente=$ambienteSeguro)"
    }
}

/**
 * Solicitud para confirmar o informar cancelación/rechazo de un pago Webpay (CU-13).
 * Endpoint: POST /api/pagos/webpay/confirmar
 */
data class ConfirmarWebpayRequest(
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("tokenWs") val tokenWs: String,
    @SerializedName("cancelado") val cancelado: Boolean = false,
    @SerializedName("monto") val monto: BigDecimal
) {
    override fun toString(): String {
        return "ConfirmarWebpayRequest(trasladoId=$trasladoId, tokenWs=[REDACTED], cancelado=$cancelado, monto=$monto)"
    }
}

/**
 * Resultado de la confirmación de pago Webpay y emisión de boleta (cuando estadoPago == APROBADO).
 */
data class ConfirmarWebpayResponse(
    @SerializedName("pagoId") val pagoId: Long? = null,
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("monto") val monto: BigDecimal? = null,
    @SerializedName("metodoPago") val metodoPago: String? = null,
    @SerializedName("estadoPago") val estadoPago: String? = null,
    @SerializedName("numeroBoleta") val numeroBoleta: String? = null,
    @SerializedName("fechaPago") val fechaPago: String? = null
) {
    val estadoPagoNormalizado: String
        get() = normalizarEstadoPagoDto(
            estadoRaw = estadoPago,
            numeroBoleta = numeroBoleta
        ) ?: "DESCONOCIDO"

    val metodoPagoSeguro: String
        get() = metodoPago?.trim()?.uppercase()?.ifBlank { null } ?: "WEBPAY"

    val estaAprobado: Boolean
        get() = estadoPagoNormalizado == "APROBADO"

    val estaRechazado: Boolean
        get() = estadoPagoNormalizado == "RECHAZADO"
}
