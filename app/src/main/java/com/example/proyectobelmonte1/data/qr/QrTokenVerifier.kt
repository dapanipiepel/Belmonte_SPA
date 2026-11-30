package com.example.proyectobelmonte1.data.qr

import com.example.proyectobelmonte1.data.remote.dto.QrJwkDto
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64

enum class EstadoVerificacionQrLocal(val etiquetaUi: String) {
    VALIDO_OFFLINE("VÁLIDO (OFFLINE)"),
    EXPIRADO("EXPIRADO"),
    FIRMA_INVALIDA("FIRMA INVÁLIDA"),
    CLAVE_DESCONOCIDA("CLAVE DESCONOCIDA"),
    TRASLADO_DISTINTO("TRASLADO DISTINTO"),
    CONDUCTOR_DISTINTO("CONDUCTOR DISTINTO"),
    TOKEN_INVALIDO("TOKEN INVÁLIDO")
}

data class QrTokenClaims(
    val alg: String,
    val typ: String?,
    val kid: String,
    val iss: String?,
    val aud: String?,
    val sub: String?,
    val jti: String?,
    val iat: Long?,
    val exp: Long,
    val ver: Int,
    val trasladoId: Long,
    val conductorId: Long?,
    val usuarioId: Long?
)

data class ResultadoVerificacionQrLocal(
    val estado: EstadoVerificacionQrLocal,
    val detalle: String,
    val claims: QrTokenClaims? = null,
    val kid: String? = null
) {
    val esValido: Boolean
        get() = estado == EstadoVerificacionQrLocal.VALIDO_OFFLINE
}

/**
 * Verificador criptográfico local (100% offline) para códigos QR firmados en formato JWS compacto
 * con algoritmo ES256 (ECDSA P-256 / secp256r1 + SHA-256) usando exclusivamente APIs nativas JDK/Android.
 */
class QrTokenVerifier(
    private val expectedIssuer: String = DEFAULT_ISSUER,
    private val expectedAudience: String = DEFAULT_AUDIENCE,
    private val expectedTyp: String? = DEFAULT_TYP,
    private val expectedSchemaVersion: Int = DEFAULT_SCHEMA_VERSION,
    private val clockSkewSeconds: Long = DEFAULT_CLOCK_SKEW_SECONDS
) {

    companion object {
        const val EXPECTED_ALG = "ES256"
        const val DEFAULT_TYP = "belmonte-qr+jwt"
        const val DEFAULT_ISSUER = "belmonte-viajes-service"
        const val DEFAULT_AUDIENCE = "belmonte-qr-verifier"
        const val DEFAULT_SCHEMA_VERSION = 1
        const val DEFAULT_CLOCK_SKEW_SECONDS = 60L

        private const val P256_COORDINATE_BYTES = 32
        private const val ES256_RAW_SIGNATURE_BYTES = 64
        private val BASE64_URL_SEGMENT_REGEX = Regex("^[A-Za-z0-9_-]+$")

        // Parámetros NIST P-256 (secp256r1) para validación explícita de punto en curva y orden
        private val P256_PRIME = BigInteger(
            "ffffffff00000001000000000000000000000000ffffffffffffffffffffffff",
            16
        )
        private val P256_A = P256_PRIME.subtract(BigInteger.valueOf(3))
        private val P256_B = BigInteger(
            "5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b",
            16
        )
        private val P256_ORDER = BigInteger(
            "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551",
            16
        )

        private val p256ParameterSpec: ECParameterSpec by lazy {
            val params = AlgorithmParameters.getInstance("EC")
            params.init(ECGenParameterSpec("secp256r1"))
            params.getParameterSpec(ECParameterSpec::class.java)
        }

        /**
         * Convierte una firma JWS ES256 cruda IEEE P1363 (R || S de 64 bytes) a formato ASN.1 DER
         * requerido por Signature.getInstance("SHA256withECDSA").
         */
        fun rawEs256SignatureToDer(rawSignature: ByteArray): ByteArray? {
            if (rawSignature.size != ES256_RAW_SIGNATURE_BYTES) return null
            val r = BigInteger(1, rawSignature.copyOfRange(0, P256_COORDINATE_BYTES))
            val s = BigInteger(1, rawSignature.copyOfRange(P256_COORDINATE_BYTES, ES256_RAW_SIGNATURE_BYTES))
            if (r <= BigInteger.ZERO || r >= P256_ORDER) return null
            if (s <= BigInteger.ZERO || s >= P256_ORDER) return null

            val rDer = r.toByteArray()
            val sDer = s.toByteArray()
            val sequenceLength = 2 + rDer.size + 2 + sDer.size
            if (sequenceLength > 127) return null

            val der = ByteArray(2 + sequenceLength)
            var offset = 0
            der[offset++] = 0x30.toByte()
            der[offset++] = sequenceLength.toByte()
            der[offset++] = 0x02.toByte()
            der[offset++] = rDer.size.toByte()
            System.arraycopy(rDer, 0, der, offset, rDer.size)
            offset += rDer.size
            der[offset++] = 0x02.toByte()
            der[offset++] = sDer.size.toByte()
            System.arraycopy(sDer, 0, der, offset, sDer.size)
            return der
        }

        /**
         * Reconstruye una clave pública EC P-256 desde un objeto JWK RFC 7517.
         */
        fun buildEcPublicKeyFromJwk(jwk: QrJwkDto): PublicKey? {
            if (jwk.kty != "EC" || jwk.crv != "P-256") return null
            if (!jwk.alg.isNullOrBlank() && jwk.alg != EXPECTED_ALG) return null
            if (!jwk.use.isNullOrBlank() && jwk.use != "sig") return null
            val xRaw = jwk.x?.trim().orEmpty()
            val yRaw = jwk.y?.trim().orEmpty()
            if (xRaw.isEmpty() || yRaw.isEmpty()) return null
            if (!BASE64_URL_SEGMENT_REGEX.matches(xRaw) || !BASE64_URL_SEGMENT_REGEX.matches(yRaw)) {
                return null
            }

            return try {
                val xBytes = Base64.getUrlDecoder().decode(xRaw)
                val yBytes = Base64.getUrlDecoder().decode(yRaw)
                if (xBytes.isEmpty() || xBytes.size > P256_COORDINATE_BYTES) return null
                if (yBytes.isEmpty() || yBytes.size > P256_COORDINATE_BYTES) return null

                val x = BigInteger(1, xBytes)
                val y = BigInteger(1, yBytes)
                if (!estaEnCurvaP256(x, y)) return null

                val keySpec = ECPublicKeySpec(ECPoint(x, y), p256ParameterSpec)
                KeyFactory.getInstance("EC").generatePublic(keySpec)
            } catch (_: Exception) {
                null
            }
        }

        private fun estaEnCurvaP256(x: BigInteger, y: BigInteger): Boolean {
            if (x < BigInteger.ZERO || x >= P256_PRIME) return false
            if (y < BigInteger.ZERO || y >= P256_PRIME) return false
            val lhs = y.multiply(y).mod(P256_PRIME)
            val rhs = x.pow(3).add(P256_A.multiply(x)).add(P256_B).mod(P256_PRIME)
            return lhs == rhs
        }
    }

    /**
     * Extrae el `kid` del encabezado JWS sin verificar firma, útil para decidir si refrescar JWKS.
     */
    fun extraerKid(qrToken: String?): String? {
        val raw = qrToken?.trim().orEmpty()
        val parts = raw.split(".")
        if (parts.size != 3) return null
        val headerObj = decodeJsonObjectSegment(parts[0]) ?: return null
        if (headerObj.stringOrNull("alg") != EXPECTED_ALG) return null
        return headerObj.stringOrNull("kid")?.takeIf { it.isNotBlank() }
    }

    /**
     * Verifica localmente un `qrToken` JWS ES256 contra las claves públicas `jwks` disponibles.
     */
    fun verificar(
        qrToken: String?,
        jwks: List<QrJwkDto>,
        expectedTrasladoId: Long? = null,
        expectedConductorId: Long? = null,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1_000L
    ): ResultadoVerificacionQrLocal {
        val token = qrToken?.trim().orEmpty()
        if (token.isEmpty()) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El token QR está vacío."
            )
        }

        val parts = token.split(".")
        if (parts.size != 3 || parts.any { it.isEmpty() || !BASE64_URL_SEGMENT_REGEX.matches(it) }) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El QR no corresponde a un token JWS compacto válido (se esperan 3 segmentos Base64URL)."
            )
        }

        val headerB64 = parts[0]
        val payloadB64 = parts[1]
        val signatureB64 = parts[2]

        val headerObj = decodeJsonObjectSegment(headerB64)
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El encabezado JWS del QR no es un JSON válido."
            )

        val alg = headerObj.stringOrNull("alg")
        if (alg != EXPECTED_ALG) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Algoritmo de firma no admitido (${alg ?: "ausente"}); se requiere ES256."
            )
        }

        val typ = headerObj.stringOrNull("typ")
        if (expectedTyp != null && typ != expectedTyp) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Tipo de token QR incompatible (${typ ?: "ausente"})."
            )
        }

        val kid = headerObj.stringOrNull("kid")
        if (kid.isNullOrBlank()) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El encabezado JWS no incluye identificador de clave (kid)."
            )
        }

        val payloadObj = decodeJsonObjectSegment(payloadB64)
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El payload JWS del QR no es un JSON válido.",
                kid = kid
            )

        val rawSignature = try {
            Base64.getUrlDecoder().decode(signatureB64)
        } catch (_: Exception) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "La firma del QR no tiene codificación Base64URL válida.",
                kid = kid
            )
        }

        val jwk = jwks.firstOrNull { !it.kid.isNullOrBlank() && it.kid == kid }
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA,
                detalle = "No existe clave pública local para kid '$kid'. Sincroniza las claves JWKS con conexión.",
                kid = kid
            )

        val publicKey = buildEcPublicKeyFromJwk(jwk)
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA,
                detalle = "La clave pública JWKS para kid '$kid' es inválida o incompatible con EC P-256.",
                kid = kid
            )

        val derSignature = rawEs256SignatureToDer(rawSignature)
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.FIRMA_INVALIDA,
                detalle = "La firma ES256 del código QR tiene un formato o longitud inválida.",
                kid = kid
            )

        val signingInput = "$headerB64.$payloadB64".toByteArray(StandardCharsets.US_ASCII)
        val firmaValida = try {
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(publicKey)
            sig.update(signingInput)
            sig.verify(derSignature)
        } catch (_: Exception) {
            false
        }

        if (!firmaValida) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.FIRMA_INVALIDA,
                detalle = "La firma criptográfica ES256 no coincide con la clave pública '$kid'.",
                kid = kid
            )
        }

        val claims = extraerClaims(payloadObj, alg, typ, kid)
            ?: return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Faltan claims obligatorios en el token QR o tienen un tipo inválido.",
                kid = kid
            )

        if (claims.iss != expectedIssuer) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Emisor del token inválido (${claims.iss ?: "ausente"}).",
                claims = claims,
                kid = kid
            )
        }

        if (claims.aud != expectedAudience) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Audiencia del token inválida (${claims.aud ?: "ausente"}).",
                claims = claims,
                kid = kid
            )
        }

        if (claims.ver != expectedSchemaVersion) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "Versión de esquema QR no soportada (v${claims.ver}).",
                claims = claims,
                kid = kid
            )
        }

        if (claims.jti.isNullOrBlank()) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El token QR no contiene identificador único (jti).",
                claims = claims,
                kid = kid
            )
        }

        val expectedSub = "traslado:${claims.trasladoId}"
        if (claims.sub != null && claims.sub != expectedSub) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El sujeto (sub) del token no coincide con el traslado #${claims.trasladoId}.",
                claims = claims,
                kid = kid
            )
        }

        val skew = clockSkewSeconds.coerceAtLeast(0L)
        if (claims.exp + skew <= nowEpochSeconds) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.EXPIRADO,
                detalle = "El código QR expiró (${QrFormatHelpers.formatearEpochSeconds(claims.exp)}). Solicita uno nuevo.",
                claims = claims,
                kid = kid
            )
        }

        if (claims.iat != null && claims.iat - skew > nowEpochSeconds) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TOKEN_INVALIDO,
                detalle = "El token QR presenta una fecha de emisión futura fuera de tolerancia.",
                claims = claims,
                kid = kid
            )
        }

        if (expectedTrasladoId != null && expectedTrasladoId > 0L && claims.trasladoId != expectedTrasladoId) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.TRASLADO_DISTINTO,
                detalle = "El QR corresponde al traslado #${claims.trasladoId} y no al traslado #$expectedTrasladoId.",
                claims = claims,
                kid = kid
            )
        }

        if (expectedConductorId != null && expectedConductorId > 0L && claims.conductorId != expectedConductorId) {
            return ResultadoVerificacionQrLocal(
                estado = EstadoVerificacionQrLocal.CONDUCTOR_DISTINTO,
                detalle = "El conductor del QR (${claims.conductorId?.let { "#$it" } ?: "sin asignar"}) no coincide con el conductor asignado (#$expectedConductorId).",
                claims = claims,
                kid = kid
            )
        }

        return ResultadoVerificacionQrLocal(
            estado = EstadoVerificacionQrLocal.VALIDO_OFFLINE,
            detalle = "Firma ES256 verificada localmente con clave '$kid' (vigente hasta ${QrFormatHelpers.formatearEpochSeconds(claims.exp)}).",
            claims = claims,
            kid = kid
        )
    }

    private fun decodeJsonObjectSegment(segment: String): JsonObject? {
        return try {
            val bytes = Base64.getUrlDecoder().decode(segment)
            val text = String(bytes, StandardCharsets.UTF_8)
            val parsed = JsonParser.parseString(text)
            if (parsed.isJsonObject) parsed.asJsonObject else null
        } catch (_: Exception) {
            null
        }
    }

    private fun extraerClaims(
        payload: JsonObject,
        alg: String,
        typ: String?,
        kid: String
    ): QrTokenClaims? {
        val trasladoId = payload.longOrNull("trasladoId")?.takeIf { it > 0L } ?: return null
        val exp = payload.longOrNull("exp")?.takeIf { it > 0L } ?: return null
        val ver = payload.intOrNull("ver") ?: return null

        val aud = extractAudience(payload.get("aud"), expectedAudience)
        val conductorId = payload.longOrNull("conductorId")
        val usuarioId = payload.longOrNull("usuarioId")

        return QrTokenClaims(
            alg = alg,
            typ = typ,
            kid = kid,
            iss = payload.stringOrNull("iss"),
            aud = aud,
            sub = payload.stringOrNull("sub"),
            jti = payload.stringOrNull("jti"),
            iat = payload.longOrNull("iat"),
            exp = exp,
            ver = ver,
            trasladoId = trasladoId,
            conductorId = conductorId,
            usuarioId = usuarioId
        )
    }

    private fun extractAudience(element: JsonElement?, expected: String): String? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
            return element.asString.trim().takeIf { it.isNotEmpty() }
        }
        if (element.isJsonArray) {
            val values = element.asJsonArray.mapNotNull { item ->
                if (item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                    item.asString.trim().takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
            return values.firstOrNull { it == expected } ?: values.firstOrNull()
        }
        return null
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isString) return null
        return el.asString.trim().takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
        return try {
            val bd = el.asBigDecimal
            bd.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
        return try {
            val bd = el.asBigDecimal
            bd.intValueExact()
        } catch (_: Exception) {
            null
        }
    }
}

object QrFormatHelpers {

    private val FORMATTER_LOCAL: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")

    fun formatearIsoTimestamp(rawIso: String?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val trimmed = rawIso?.trim().orEmpty()
        if (trimmed.isEmpty()) return "Sin fecha"
        return try {
            val instant = runCatching { Instant.parse(trimmed) }
                .getOrElse { OffsetDateTime.parse(trimmed).toInstant() }
            FORMATTER_LOCAL.format(instant.atZone(zoneId))
        } catch (_: Exception) {
            trimmed
        }
    }

    fun formatearEpochSeconds(epochSeconds: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return try {
            FORMATTER_LOCAL.format(Instant.ofEpochSecond(epochSeconds).atZone(zoneId))
        } catch (_: Exception) {
            epochSeconds.toString()
        }
    }

    fun formatearTtl(ttlSeconds: Long?): String {
        if (ttlSeconds == null || ttlSeconds <= 0L) return "No especificado"
        val minutos = ttlSeconds / 60L
        val segundos = ttlSeconds % 60L
        return when {
            minutos == 0L -> "${segundos}s"
            segundos == 0L -> "${ttlSeconds}s ($minutos min)"
            else -> "${ttlSeconds}s ($minutos min ${segundos}s)"
        }
    }

    fun descripcionMotivoOnline(motivo: String?): String = when (motivo?.trim()?.uppercase()) {
        "OK" -> "QR confirmado y vigente para este traslado."
        "TOKEN_INVALIDO" -> "El formato o los claims del token QR son inválidos."
        "CLAVE_DESCONOCIDA" -> "El servidor no reconoce la clave (kid) con la que se firmó el QR."
        "FIRMA_INVALIDA" -> "La firma criptográfica ES256 fue rechazada por el servidor."
        "TOKEN_EXPIRADO" -> "El código QR venció y debe emitirse nuevamente."
        "TRASLADO_NO_COINCIDE" -> "El QR pertenece a un traslado distinto al consultado."
        "ESTADO_TRASLADO_INVALIDO" -> "El traslado ya no está en estado ASIGNADO o EN_CURSO."
        "CONDUCTOR_NO_COINCIDE" -> "El conductor asignado actualmente al traslado ya cambió."
        null, "" -> "Sin motivo reportado por el servidor."
        else -> motivo.trim()
    }
}
