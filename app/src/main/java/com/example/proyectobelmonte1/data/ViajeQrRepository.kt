package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.qr.InMemoryQrJwksCacheStore
import com.example.proyectobelmonte1.data.qr.QrJwksCacheStore
import com.example.proyectobelmonte1.data.qr.QrTokenVerifier
import com.example.proyectobelmonte1.data.qr.ResultadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.QrJwksCacheSnapshot
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrRequest
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import java.io.IOException

/**
 * Repositorio para el ciclo completo del QR firmado (ES256):
 * - Emisión: POST /api/traslados/{id}/qr (Cache-Control: no-store)
 * - Claves públicas JWKS: GET /api/traslados/qr/keys con caché local segura
 * - Verificación local offline: ECDSA P-256 (ES256)
 * - Confirmación online: POST /api/traslados/{id}/qr/verificar (Cache-Control: no-store)
 */
class ViajeQrRepository(
    private val apiService: ApiService? = null,
    private val jwksCacheStore: QrJwksCacheStore = InMemoryQrJwksCacheStore(),
    private val verifier: QrTokenVerifier = QrTokenVerifier(),
    private val clockMillisProvider: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        const val DEFAULT_JWKS_CACHE_TTL_SECONDS: Long = 300L
        private const val MIN_JWKS_CACHE_TTL_SECONDS: Long = 60L
        private const val MAX_JWKS_CACHE_TTL_SECONDS: Long = 86_400L
        private val MAX_AGE_REGEX = Regex("max-age\\s*=\\s*(\\d+)", RegexOption.IGNORE_CASE)

        internal fun parseCacheMaxAgeSeconds(cacheControlHeader: String?): Long {
            val raw = cacheControlHeader?.trim().orEmpty()
            if (raw.isEmpty()) return DEFAULT_JWKS_CACHE_TTL_SECONDS
            val match = MAX_AGE_REGEX.find(raw) ?: return DEFAULT_JWKS_CACHE_TTL_SECONDS
            val parsed = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return DEFAULT_JWKS_CACHE_TTL_SECONDS
            return parsed.coerceIn(MIN_JWKS_CACHE_TTL_SECONDS, MAX_JWKS_CACHE_TTL_SECONDS)
        }
    }

    suspend fun emitirQr(trasladoId: Long): Resultado<EmitirQrResponse> {
        val api = apiService ?: return Resultado.ErrorRed(
            "Sin conexión al servidor para emitir el código QR firmado."
        )
        return try {
            val response = api.emitirQrTraslado(trasladoId)
            val body = response.body()
            if (response.isSuccessful && body != null && body.qrToken.isNotBlank()) {
                Resultado.Exito(body)
            } else {
                val parsed = ApiErrorParser.parse(response)
                val mensaje = mapearErrorEmisionQr(response.code(), parsed, trasladoId)
                Resultado.ErrorNegocio(response.code(), mensaje)
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para emitir el código QR firmado.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al emitir el código QR.")
        }
    }

    suspend fun obtenerClavesEnCache(): QrJwksCacheSnapshot? = jwksCacheStore.obtenerSnapshot()

    suspend fun refrescarClavesPublicas(forzar: Boolean = false): Resultado<QrJwksCacheSnapshot> {
        val ahora = clockMillisProvider()
        val cacheActual = jwksCacheStore.obtenerSnapshot()
        if (!forzar && cacheActual != null && cacheActual.keys.isNotEmpty() && !cacheActual.estaExpirada(ahora)) {
            return Resultado.Exito(cacheActual)
        }

        val api = apiService ?: return Resultado.ErrorRed(
            "Sin servicio disponible para actualizar las claves JWKS."
        )
        return try {
            val response = api.obtenerClavesQr()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val keys = body.keys.orEmpty().filter {
                    it.kty == "EC" &&
                        it.crv == "P-256" &&
                        !it.kid.isNullOrBlank() &&
                        !it.x.isNullOrBlank() &&
                        !it.y.isNullOrBlank()
                }
                val ttlSeconds = parseCacheMaxAgeSeconds(response.headers()["Cache-Control"])
                val snapshot = QrJwksCacheSnapshot(
                    keys = keys,
                    fetchedAtEpochMillis = ahora,
                    expiresAtEpochMillis = ahora + ttlSeconds * 1_000L
                )
                jwksCacheStore.guardarSnapshot(snapshot)
                Resultado.Exito(snapshot)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para actualizar claves públicas JWKS.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al consultar claves JWKS.")
        }
    }

    /**
     * Verifica localmente un token QR firmado con ES256.
     * - Si `permitirRefrescoRed` es `true`, refresca JWKS automáticamente cuando la caché no existe,
     *   está expirada o no contiene el `kid` del token (soporte a rotación de claves).
     * - Si falla la red (modo offline), utiliza las claves públicas previamente cacheadas.
     */
    suspend fun verificarQrLocal(
        qrToken: String,
        expectedTrasladoId: Long? = null,
        expectedConductorId: Long? = null,
        permitirRefrescoRed: Boolean = true
    ): ResultadoVerificacionQrLocal {
        val ahoraMillis = clockMillisProvider()
        val kid = verifier.extraerKid(qrToken)
        var snapshot = jwksCacheStore.obtenerSnapshot()

        val requiereRefresco = snapshot == null ||
            snapshot.keys.isEmpty() ||
            snapshot.estaExpirada(ahoraMillis) ||
            (kid != null && snapshot.buscarPorKid(kid) == null)

        if (permitirRefrescoRed && requiereRefresco && apiService != null) {
            val refresco = refrescarClavesPublicas(forzar = true)
            if (refresco is Resultado.Exito) {
                snapshot = refresco.datos
            }
        }

        return verifier.verificar(
            qrToken = qrToken,
            jwks = snapshot?.keys.orEmpty(),
            expectedTrasladoId = expectedTrasladoId,
            expectedConductorId = expectedConductorId,
            nowEpochSeconds = ahoraMillis / 1_000L
        )
    }

    suspend fun verificarQrOnline(
        trasladoId: Long,
        qrToken: String
    ): Resultado<VerificarQrResponse> {
        val tokenLimpio = qrToken.trim()
        if (tokenLimpio.isEmpty()) {
            return Resultado.ErrorNegocio(400, "Debes proporcionar un token QR para verificar en línea.")
        }
        val api = apiService ?: return Resultado.ErrorRed(
            "Sin servicio disponible para confirmar el QR en línea."
        )
        return try {
            val response = api.verificarQrTraslado(
                id = trasladoId,
                request = VerificarQrRequest(qrToken = tokenLimpio)
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resultado.Exito(body)
            } else {
                val parsed = ApiErrorParser.parse(response)
                val mensaje = mapearErrorVerificacionOnline(response.code(), parsed, trasladoId)
                Resultado.ErrorNegocio(response.code(), mensaje)
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para confirmar el código QR en línea.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al confirmar el QR en línea.")
        }
    }

    private fun mapearErrorEmisionQr(code: Int, parsed: String, trasladoId: Long): String {
        val fallbackGenerico = ApiErrorParser.fallbackMessage(code)
        val esFallback = parsed.isBlank() || parsed == fallbackGenerico
        return when (code) {
            403 -> if (esFallback) {
                "No tienes permisos para emitir el código QR del traslado #$trasladoId."
            } else {
                parsed
            }
            404 -> if (esFallback) {
                "El traslado #$trasladoId no existe o ya no está disponible."
            } else {
                parsed
            }
            409 -> if (esFallback) {
                "El código QR firmado solo puede emitirse para traslados en estado ASIGNADO o EN_CURSO."
            } else {
                parsed
            }
            else -> parsed.ifBlank { fallbackGenerico }
        }
    }

    private fun mapearErrorVerificacionOnline(code: Int, parsed: String, trasladoId: Long): String {
        val fallbackGenerico = ApiErrorParser.fallbackMessage(code)
        val esFallback = parsed.isBlank() || parsed == fallbackGenerico
        return when (code) {
            400 -> if (esFallback) "Solicitud de verificación QR inválida." else parsed
            403 -> if (esFallback) {
                "No tienes permisos para verificar códigos QR del traslado #$trasladoId."
            } else {
                parsed
            }
            404 -> if (esFallback) {
                "No se encontró el traslado #$trasladoId para verificar el QR."
            } else {
                parsed
            }
            else -> parsed.ifBlank { fallbackGenerico }
        }
    }
}
