package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Clave pública EC (P-256 / ES256) expuesta en formato JWKS RFC 7517 por GET /api/traslados/qr/keys.
 */
data class QrJwkDto(
    @SerializedName("kty") val kty: String? = null,
    @SerializedName("crv") val crv: String? = null,
    @SerializedName("use") val use: String? = null,
    @SerializedName("alg") val alg: String? = null,
    @SerializedName("kid") val kid: String? = null,
    @SerializedName("x") val x: String? = null,
    @SerializedName("y") val y: String? = null
)

/**
 * Respuesta de GET /api/traslados/qr/keys (RFC 7517 JWKS).
 */
data class QrJwksResponse(
    @SerializedName("keys") val keys: List<QrJwkDto>? = null
)

/**
 * Instantánea de claves públicas JWKS persistida en caché local cifrada.
 */
data class QrJwksCacheSnapshot(
    @SerializedName("keys") val keys: List<QrJwkDto> = emptyList(),
    @SerializedName("fetchedAtEpochMillis") val fetchedAtEpochMillis: Long = 0L,
    @SerializedName("expiresAtEpochMillis") val expiresAtEpochMillis: Long = 0L
) {
    fun estaExpirada(ahoraMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtEpochMillis <= ahoraMillis

    fun buscarPorKid(kid: String): QrJwkDto? =
        keys.firstOrNull { !it.kid.isNullOrBlank() && it.kid == kid }
}

/**
 * Respuesta de POST /api/traslados/{id}/qr (Cache-Control: no-store).
 */
data class EmitirQrResponse(
    @SerializedName("qrToken") val qrToken: String,
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("conductorId") val conductorId: Long? = null,
    @SerializedName("kid") val kid: String? = null,
    @SerializedName("jti") val jti: String? = null,
    @SerializedName("issuedAt") val issuedAt: String? = null,
    @SerializedName("expiresAt") val expiresAt: String? = null,
    @SerializedName("ttlSeconds") val ttlSeconds: Long? = null,
    @SerializedName("schemaVersion") val schemaVersion: Int? = null
)

/**
 * Cuerpo de solicitud para POST /api/traslados/{id}/qr/verificar.
 */
data class VerificarQrRequest(
    @SerializedName("qrToken") val qrToken: String
)

/**
 * Respuesta de POST /api/traslados/{id}/qr/verificar (Cache-Control: no-store).
 */
data class VerificarQrResponse(
    @SerializedName("valid") val valid: Boolean,
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("trasladoId") val trasladoId: Long? = null,
    @SerializedName("estadoActual") val estadoActual: String? = null,
    @SerializedName("conductorId") val conductorId: Long? = null,
    @SerializedName("vehiculoId") val vehiculoId: Long? = null,
    @SerializedName("kid") val kid: String? = null,
    @SerializedName("jti") val jti: String? = null,
    @SerializedName("expiresAt") val expiresAt: String? = null,
    @SerializedName("verificadoEn") val verificadoEn: String? = null
) {
    val motivoNormalizado: String
        get() = motivo?.trim()?.uppercase().orEmpty()
}
