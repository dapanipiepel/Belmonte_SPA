package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayRequest
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayRequest
import com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayResponse
import java.io.IOException
import java.math.BigDecimal

/**
 * Repositorio de pagos con Webpay en ambiente de integración y emisión de boleta (CU-13).
 *
 * Reglas de seguridad:
 * - Usa endpoints protegidos con Bearer <JWT> y Cache-Control: no-store.
 * - El token devuelto por `/api/pagos/webpay/iniciar` es estrictamente transitorio:
 *   NUNCA se persiste en Room ni se imprime en logs sensibles.
 * - Solo el resumen no sensible del resultado confirmado (estadoPago, numeroBoleta,
 *   fechaPago, montoPago, metodoPago) se sincroniza en la caché local aislada por ownerUserId.
 */
class PagoWebpayRepository(
    private val apiService: ApiService? = null,
    private val viajeDao: ViajeDao? = null,
    private val ownerUserIdProvider: () -> Long = { 0L }
) {

    suspend fun iniciarPagoWebpay(
        trasladoId: Long,
        monto: BigDecimal,
        returnUrl: String? = null
    ): Resultado<IniciarWebpayResponse> {
        if (trasladoId <= 0L) {
            return Resultado.ErrorNegocio(400, "Identificador de traslado inválido para iniciar el pago.")
        }
        if (monto <= BigDecimal.ZERO) {
            return Resultado.ErrorNegocio(400, "El monto a pagar debe ser mayor a 0.")
        }
        val api = apiService ?: return Resultado.ErrorRed(
            "Servicio de pagos no disponible. Se requiere conexión a internet."
        )
        val returnUrlLimpia = returnUrl?.trim()?.ifBlank { null }

        return try {
            val response = api.iniciarPagoWebpay(
                IniciarWebpayRequest(
                    trasladoId = trasladoId,
                    monto = monto,
                    returnUrl = returnUrlLimpia
                )
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val urlLimpia = body.url?.trim().orEmpty()
                val tokenLimpio = body.token?.trim().orEmpty()
                if (urlLimpia.isBlank() || tokenLimpio.isBlank()) {
                    Resultado.ErrorNegocio(
                        502,
                        "El servidor no entregó una URL o token válido de Webpay integración."
                    )
                } else {
                    Resultado.Exito(body)
                }
            } else {
                val parsed = ApiErrorParser.parse(response)
                Resultado.ErrorNegocio(
                    response.code(),
                    mapearErrorIniciar(response.code(), parsed, trasladoId)
                )
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para iniciar el pago con Webpay.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al iniciar el pago Webpay.")
        }
    }

    suspend fun confirmarPagoWebpay(
        trasladoId: Long,
        tokenWs: String,
        cancelado: Boolean,
        monto: BigDecimal,
        ownerUserId: Long = ownerUserIdProvider()
    ): Resultado<ConfirmarWebpayResponse> {
        if (trasladoId <= 0L) {
            return Resultado.ErrorNegocio(400, "Identificador de traslado inválido para confirmar el pago.")
        }
        val tokenLimpio = tokenWs.trim()
        if (tokenLimpio.isBlank()) {
            return Resultado.ErrorNegocio(400, "No existe un token de transacción Webpay activo para confirmar.")
        }
        if (monto <= BigDecimal.ZERO) {
            return Resultado.ErrorNegocio(400, "El monto del pago debe ser mayor a 0.")
        }
        val api = apiService ?: return Resultado.ErrorRed(
            "Servicio de pagos no disponible. Se requiere conexión a internet."
        )

        return try {
            val response = api.confirmarPagoWebpay(
                ConfirmarWebpayRequest(
                    trasladoId = trasladoId,
                    tokenWs = tokenLimpio,
                    cancelado = cancelado,
                    monto = monto
                )
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                sincronizarResumenPagoLocal(body, ownerUserId)
                Resultado.Exito(body)
            } else {
                val parsed = ApiErrorParser.parse(response)
                Resultado.ErrorNegocio(
                    response.code(),
                    mapearErrorConfirmar(response.code(), parsed, trasladoId)
                )
            }
        } catch (_: IOException) {
            Resultado.ErrorRed(
                "Sin conexión a internet al confirmar el pago Webpay. Puedes reintentar la confirmación."
            )
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al confirmar el pago Webpay.")
        }
    }

    private suspend fun sincronizarResumenPagoLocal(
        confirmacion: ConfirmarWebpayResponse,
        ownerUserId: Long
    ) {
        val dao = viajeDao ?: return
        if (ownerUserId <= 0L) return
        val existente = dao.obtenerViajePorId(ownerUserId, confirmacion.trasladoId) ?: return
        dao.insertarViaje(
            existente.copy(
                estadoPago = confirmacion.estadoPagoNormalizado,
                numeroBoleta = if (confirmacion.estaAprobado) confirmacion.numeroBoleta else null,
                fechaPago = confirmacion.fechaPago,
                montoPago = confirmacion.monto?.toDouble() ?: existente.montoPago,
                metodoPago = confirmacion.metodoPagoSeguro
            )
        )
    }

    private fun mapearErrorIniciar(code: Int, parsed: String, trasladoId: Long): String {
        val fallback = ApiErrorParser.fallbackMessage(code)
        val esFallback = parsed.isBlank() || parsed == fallback
        return when (code) {
            400 -> if (esFallback) {
                "Datos inválidos para iniciar el pago Webpay (verifica monto y traslado)."
            } else {
                parsed
            }
            403 -> if (esFallback) {
                "No tienes permisos para pagar el traslado #$trasladoId (solo administradores de la empresa asociada)."
            } else {
                parsed
            }
            404 -> if (esFallback) {
                "No se encontró el traslado #$trasladoId para iniciar el pago."
            } else {
                parsed
            }
            409 -> if (esFallback) {
                "El traslado #$trasladoId ya cuenta con un pago aprobado o su estado no permite el pago."
            } else {
                parsed
            }
            502, 503, 504 -> if (esFallback) {
                "Webpay o el servicio de pagos no está disponible temporalmente. Intenta nuevamente."
            } else {
                parsed
            }
            else -> parsed.ifBlank { fallback }
        }
    }

    private fun mapearErrorConfirmar(code: Int, parsed: String, trasladoId: Long): String {
        val fallback = ApiErrorParser.fallbackMessage(code)
        val esFallback = parsed.isBlank() || parsed == fallback
        return when (code) {
            400 -> if (esFallback) {
                "Los datos de confirmación del pago Webpay son inválidos."
            } else {
                parsed
            }
            403 -> if (esFallback) {
                "No tienes permisos para confirmar el pago del traslado #$trasladoId."
            } else {
                parsed
            }
            404 -> if (esFallback) {
                "No se encontró el traslado #$trasladoId o la transacción Webpay."
            } else {
                parsed
            }
            409 -> if (esFallback) {
                "El pago del traslado #$trasladoId ya fue procesado o el estado cambió en el servidor."
            } else {
                parsed
            }
            502, 503, 504 -> if (esFallback) {
                "Webpay o el servicio de pagos no está disponible temporalmente. Puedes reintentar la confirmación."
            } else {
                parsed
            }
            else -> parsed.ifBlank { fallback }
        }
    }
}
