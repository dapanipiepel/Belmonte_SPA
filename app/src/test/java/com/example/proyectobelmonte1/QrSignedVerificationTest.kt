package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeQrRepository
import com.example.proyectobelmonte1.data.qr.EstadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.qr.InMemoryQrJwksCacheStore
import com.example.proyectobelmonte1.data.qr.QrFormatHelpers
import com.example.proyectobelmonte1.data.qr.QrTokenVerifier
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoEmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarRolUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaRequest
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.QrJwkDto
import com.example.proyectobelmonte1.data.remote.dto.QrJwksCacheSnapshot
import com.example.proyectobelmonte1.data.remote.dto.QrJwksResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionesPersonaResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionesUsuarioResponse
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrRequest
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

class QrSignedVerificationTest {

    private val gson = Gson()
    private val verifier = QrTokenVerifier()

    @Test
    fun verificacionLocalEs256ValidaOfflineConFirmaRaw64Bytes() {
        val nowSeconds = 1_800_000_000L
        val keyPair = generarParP256()
        val jwk = crearJwk("belmonte-qr-v1", keyPair)
        val token = firmarQrJws(
            keyPair = keyPair,
            kid = "belmonte-qr-v1",
            trasladoId = 42L,
            conductorId = 9L,
            iat = nowSeconds - 30L,
            exp = nowSeconds + 900L
        )

        val res = verifier.verificar(
            qrToken = token,
            jwks = listOf(jwk),
            expectedTrasladoId = 42L,
            expectedConductorId = 9L,
            nowEpochSeconds = nowSeconds
        )

        assertTrue(res.esValido)
        assertEquals(EstadoVerificacionQrLocal.VALIDO_OFFLINE, res.estado)
        assertEquals("VÁLIDO (OFFLINE)", res.estado.etiquetaUi)
        assertEquals("belmonte-qr-v1", res.kid)
        assertNotNull(res.claims)
        assertEquals(42L, res.claims?.trasladoId)
        assertEquals(9L, res.claims?.conductorId)
        assertEquals(1, res.claims?.ver)
        assertEquals(QrTokenVerifier.DEFAULT_ISSUER, res.claims?.iss)
        assertEquals(QrTokenVerifier.DEFAULT_AUDIENCE, res.claims?.aud)
    }

    @Test
    fun verificacionLocalDetectaExpiradoYRespetaToleranciaDeClockSkew() {
        val nowSeconds = 1_800_000_000L
        val keyPair = generarParP256()
        val jwk = crearJwk("belmonte-qr-v1", keyPair)

        // Dentro de la tolerancia de 60s de clock skew -> todavía válido
        val tokenDentroSkew = firmarQrJws(
            keyPair = keyPair,
            kid = "belmonte-qr-v1",
            trasladoId = 10L,
            conductorId = 5L,
            iat = nowSeconds - 900L,
            exp = nowSeconds - 30L
        )
        val resDentroSkew = verifier.verificar(
            qrToken = tokenDentroSkew,
            jwks = listOf(jwk),
            expectedTrasladoId = 10L,
            expectedConductorId = 5L,
            nowEpochSeconds = nowSeconds
        )
        assertEquals(EstadoVerificacionQrLocal.VALIDO_OFFLINE, resDentroSkew.estado)

        // Fuera de tolerancia de 60s -> EXPIRADO
        val tokenExpirado = firmarQrJws(
            keyPair = keyPair,
            kid = "belmonte-qr-v1",
            trasladoId = 10L,
            conductorId = 5L,
            iat = nowSeconds - 1_000L,
            exp = nowSeconds - 61L
        )
        val resExpirado = verifier.verificar(
            qrToken = tokenExpirado,
            jwks = listOf(jwk),
            expectedTrasladoId = 10L,
            expectedConductorId = 5L,
            nowEpochSeconds = nowSeconds
        )
        assertFalse(resExpirado.esValido)
        assertEquals(EstadoVerificacionQrLocal.EXPIRADO, resExpirado.estado)
        assertEquals("EXPIRADO", resExpirado.estado.etiquetaUi)
    }

    @Test
    fun verificacionLocalDetectaFirmaAlteradaPayloadAlteradoYLongitudInvalida() {
        val nowSeconds = 1_800_000_000L
        val keyPair = generarParP256()
        val jwk = crearJwk("belmonte-qr-v1", keyPair)
        val token = firmarQrJws(
            keyPair = keyPair,
            kid = "belmonte-qr-v1",
            trasladoId = 77L,
            conductorId = 12L,
            iat = nowSeconds - 10L,
            exp = nowSeconds + 600L
        )
        val parts = token.split(".")

        // 1) Alterar 1 byte de la firma
        val sigBytes = Base64.getUrlDecoder().decode(parts[2])
        assertEquals(64, sigBytes.size)
        sigBytes[0] = (sigBytes[0].toInt() xor 0xFF).toByte()
        val tokenFirmaAlterada = "${parts[0]}.${parts[1]}.${b64Url(sigBytes)}"
        val resFirmaAlterada = verifier.verificar(tokenFirmaAlterada, listOf(jwk), 77L, 12L, nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.FIRMA_INVALIDA, resFirmaAlterada.estado)
        assertEquals("FIRMA INVÁLIDA", resFirmaAlterada.estado.etiquetaUi)

        // 2) Alterar payload conservando firma original
        val payloadAlteradoJson = String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
            .replace("\"trasladoId\":77", "\"trasladoId\":78")
        val tokenPayloadAlterado = "${parts[0]}.${b64Url(payloadAlteradoJson.toByteArray(StandardCharsets.UTF_8))}.${parts[2]}"
        val resPayloadAlterado = verifier.verificar(tokenPayloadAlterado, listOf(jwk), 78L, 12L, nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.FIRMA_INVALIDA, resPayloadAlterado.estado)

        // 3) Firma truncada (no cumple 64 bytes R||S)
        val tokenFirmaCorta = "${parts[0]}.${parts[1]}.${b64Url(sigBytes.copyOf(32))}"
        val resFirmaCorta = verifier.verificar(tokenFirmaCorta, listOf(jwk), 77L, 12L, nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.FIRMA_INVALIDA, resFirmaCorta.estado)
    }

    @Test
    fun verificacionLocalDetectaClaveDesconocidaTrasladoDistintoConductorDistintoYTokenInvalido() {
        val nowSeconds = 1_800_000_000L
        val keyPair = generarParP256()
        val jwk = crearJwk("belmonte-qr-v1", keyPair)
        val token = firmarQrJws(
            keyPair = keyPair,
            kid = "belmonte-qr-v1",
            trasladoId = 55L,
            conductorId = 3L,
            iat = nowSeconds - 10L,
            exp = nowSeconds + 600L
        )

        // Clave desconocida
        val resSinClave = verifier.verificar(token, emptyList(), 55L, 3L, nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA, resSinClave.estado)
        assertEquals("CLAVE DESCONOCIDA", resSinClave.estado.etiquetaUi)

        // Traslado distinto
        val resTrasladoDistinto = verifier.verificar(token, listOf(jwk), expectedTrasladoId = 99L, expectedConductorId = 3L, nowEpochSeconds = nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.TRASLADO_DISTINTO, resTrasladoDistinto.estado)
        assertEquals("TRASLADO DISTINTO", resTrasladoDistinto.estado.etiquetaUi)

        // Conductor distinto
        val resConductorDistinto = verifier.verificar(token, listOf(jwk), expectedTrasladoId = 55L, expectedConductorId = 88L, nowEpochSeconds = nowSeconds)
        assertEquals(EstadoVerificacionQrLocal.CONDUCTOR_DISTINTO, resConductorDistinto.estado)

        // Token inválido (no es JWS / alg distinto / iss distinto / ver distinto)
        assertEquals(EstadoVerificacionQrLocal.TOKEN_INVALIDO, verifier.verificar("BELMONTE-TRSLD-55", listOf(jwk), 55L, 3L, nowSeconds).estado)
        assertEquals("TOKEN INVÁLIDO", EstadoVerificacionQrLocal.TOKEN_INVALIDO.etiquetaUi)

        val tokenAlgInvalido = firmarQrJws(keyPair, "belmonte-qr-v1", 55L, 3L, nowSeconds, nowSeconds + 300L, alg = "HS256")
        assertEquals(EstadoVerificacionQrLocal.TOKEN_INVALIDO, verifier.verificar(tokenAlgInvalido, listOf(jwk), 55L, 3L, nowSeconds).estado)

        val tokenIssInvalido = firmarQrJws(keyPair, "belmonte-qr-v1", 55L, 3L, nowSeconds, nowSeconds + 300L, iss = "otro-emisor")
        assertEquals(EstadoVerificacionQrLocal.TOKEN_INVALIDO, verifier.verificar(tokenIssInvalido, listOf(jwk), 55L, 3L, nowSeconds).estado)

        val tokenAudInvalida = firmarQrJws(keyPair, "belmonte-qr-v1", 55L, 3L, nowSeconds, nowSeconds + 300L, aud = "otra-audiencia")
        assertEquals(EstadoVerificacionQrLocal.TOKEN_INVALIDO, verifier.verificar(tokenAudInvalida, listOf(jwk), 55L, 3L, nowSeconds).estado)

        val tokenVerInvalida = firmarQrJws(keyPair, "belmonte-qr-v1", 55L, 3L, nowSeconds, nowSeconds + 300L, ver = 2)
        assertEquals(EstadoVerificacionQrLocal.TOKEN_INVALIDO, verifier.verificar(tokenVerInvalida, listOf(jwk), 55L, 3L, nowSeconds).estado)
    }

    @Test
    fun rotacionDeKidRefrescaJwksAutomaticamenteYFuncionaOfflineConClavesCacheadas() = runBlocking {
        var relojMillis = 1_800_000_000_000L
        val keyV1 = generarParP256()
        val keyV2 = generarParP256()
        val keyV3 = generarParP256()
        val jwkV1 = crearJwk("belmonte-qr-v1", keyV1)
        val jwkV2 = crearJwk("belmonte-qr-v2", keyV2)

        val cacheStore = InMemoryQrJwksCacheStore(
            QrJwksCacheSnapshot(
                keys = listOf(jwkV1),
                fetchedAtEpochMillis = relojMillis,
                expiresAtEpochMillis = relojMillis + 300_000L
            )
        )

        var llamadasKeys = 0
        var offline = false
        val api = object : StubQrApiService() {
            override suspend fun obtenerClavesQr(): Response<QrJwksResponse> {
                llamadasKeys++
                if (offline) throw IOException("Sin red")
                val okHttpResp = okhttp3.Response.Builder()
                    .request(Request.Builder().url("http://10.0.2.2:8080/api/traslados/qr/keys").build())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .headers(Headers.headersOf("Cache-Control", "public, max-age=300"))
                    .build()
                return Response.success(QrJwksResponse(keys = listOf(jwkV2, jwkV1)), okHttpResp)
            }
        }

        val repo = ViajeQrRepository(
            apiService = api,
            jwksCacheStore = cacheStore,
            verifier = verifier,
            clockMillisProvider = { relojMillis }
        )

        val nowSec = relojMillis / 1_000L
        val tokenV1 = firmarQrJws(keyV1, "belmonte-qr-v1", 21L, 7L, nowSec - 10, nowSec + 900)
        val tokenV2 = firmarQrJws(keyV2, "belmonte-qr-v2", 21L, 7L, nowSec - 10, nowSec + 900)
        val tokenV3 = firmarQrJws(keyV3, "belmonte-qr-v3", 21L, 7L, nowSec - 10, nowSec + 900)

        // 1) Token v1 ya está en caché vigente -> verifica sin llamar a red
        val res1 = repo.verificarQrLocal(tokenV1, expectedTrasladoId = 21L, expectedConductorId = 7L)
        assertEquals(EstadoVerificacionQrLocal.VALIDO_OFFLINE, res1.estado)
        assertEquals(0, llamadasKeys)

        // 2) Token v2 (clave rotada) no está en caché -> refresca automáticamente JWKS y valida
        val res2 = repo.verificarQrLocal(tokenV2, expectedTrasladoId = 21L, expectedConductorId = 7L)
        assertEquals(EstadoVerificacionQrLocal.VALIDO_OFFLINE, res2.estado)
        assertEquals("belmonte-qr-v2", res2.kid)
        assertEquals(1, llamadasKeys)
        assertEquals(2, cacheStore.obtenerSnapshot()?.keys?.size)

        // 3) Avanza reloj tras expirar caché (301s) y se cae la red -> sigue verificando offline con caché persistida
        relojMillis += 301_000L
        offline = true
        val resOfflineV2 = repo.verificarQrLocal(tokenV2, expectedTrasladoId = 21L, expectedConductorId = 7L)
        assertEquals(EstadoVerificacionQrLocal.VALIDO_OFFLINE, resOfflineV2.estado)
        assertEquals(2, llamadasKeys)

        // 4) Offline con clave v3 nunca vista -> CLAVE_DESCONOCIDA
        val resOfflineV3 = repo.verificarQrLocal(tokenV3, expectedTrasladoId = 21L, expectedConductorId = 7L)
        assertEquals(EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA, resOfflineV3.estado)
    }

    @Test
    fun emisionQrMapeaRespuestaExitosaYErrores403_404_409YRed() = runBlocking {
        var modo = "OK"
        val api = object : StubQrApiService() {
            override suspend fun emitirQrTraslado(id: Long): Response<EmitirQrResponse> {
                return when (modo) {
                    "OK" -> Response.success(
                        EmitirQrResponse(
                            qrToken = "hdr.pay.sig",
                            trasladoId = id,
                            conductorId = 15L,
                            kid = "belmonte-qr-v1",
                            jti = "uuid-jti-1",
                            issuedAt = "2026-11-30T03:00:00Z",
                            expiresAt = "2026-11-30T03:15:00Z",
                            ttlSeconds = 900L,
                            schemaVersion = 1
                        )
                    )
                    "403" -> Response.error(403, """{"error":"Forbidden"}""".toResponseBody("application/json".toMediaType()))
                    "404" -> Response.error(404, """{"error":"Traslado no encontrado"}""".toResponseBody("application/json".toMediaType()))
                    "409_MSG" -> Response.error(409, """{"error":"Solo se puede emitir QR en estado ASIGNADO o EN_CURSO"}""".toResponseBody("application/json".toMediaType()))
                    "409_EMPTY" -> Response.error(409, "".toResponseBody("text/plain".toMediaType()))
                    else -> throw IOException("Timeout de red")
                }
            }
        }

        val repo = ViajeQrRepository(apiService = api)

        val ok = repo.emitirQr(105L)
        assertTrue(ok is Resultado.Exito)
        val dto = (ok as Resultado.Exito).datos
        assertEquals("hdr.pay.sig", dto.qrToken)
        assertEquals(105L, dto.trasladoId)
        assertEquals(15L, dto.conductorId)
        assertEquals("belmonte-qr-v1", dto.kid)
        assertEquals("uuid-jti-1", dto.jti)
        assertEquals(900L, dto.ttlSeconds)
        assertEquals(1, dto.schemaVersion)

        modo = "403"
        val err403 = repo.emitirQr(105L) as Resultado.ErrorNegocio
        assertEquals(403, err403.codigo)
        assertTrue(err403.mensaje.contains("permisos", ignoreCase = true))

        modo = "404"
        val err404 = repo.emitirQr(105L) as Resultado.ErrorNegocio
        assertEquals(404, err404.codigo)
        assertTrue(err404.mensaje.contains("no encontrado", ignoreCase = true))

        modo = "409_MSG"
        val err409Msg = repo.emitirQr(105L) as Resultado.ErrorNegocio
        assertEquals(409, err409Msg.codigo)
        assertTrue(err409Msg.mensaje.contains("ASIGNADO o EN_CURSO"))

        modo = "409_EMPTY"
        val err409Fallback = repo.emitirQr(105L) as Resultado.ErrorNegocio
        assertEquals(409, err409Fallback.codigo)
        assertTrue(err409Fallback.mensaje.contains("ASIGNADO o EN_CURSO"))

        modo = "IO"
        val errRed = repo.emitirQr(105L)
        assertTrue(errRed is Resultado.ErrorRed)
    }

    @Test
    fun verificacionOnlineMapeaTodosLosMotivosYErroresHttpYRed() = runBlocking {
        val motivos = listOf(
            "OK" to true,
            "TOKEN_INVALIDO" to false,
            "CLAVE_DESCONOCIDA" to false,
            "FIRMA_INVALIDA" to false,
            "TOKEN_EXPIRADO" to false,
            "TRASLADO_NO_COINCIDE" to false,
            "ESTADO_TRASLADO_INVALIDO" to false,
            "CONDUCTOR_NO_COINCIDE" to false
        )

        var currentMotivo = "OK"
        var currentValid = true
        var httpErrorCode: Int? = null
        var throwIo = false

        val api = object : StubQrApiService() {
            override suspend fun verificarQrTraslado(
                id: Long,
                request: VerificarQrRequest
            ): Response<VerificarQrResponse> {
                if (throwIo) throw IOException("Sin internet")
                httpErrorCode?.let { code ->
                    return Response.error(code, """{"error":"Error $code"}""".toResponseBody("application/json".toMediaType()))
                }
                return Response.success(
                    VerificarQrResponse(
                        valid = currentValid,
                        motivo = currentMotivo,
                        trasladoId = id,
                        estadoActual = if (currentMotivo == "ESTADO_TRASLADO_INVALIDO") "FINALIZADO" else "EN_CURSO",
                        conductorId = 15L,
                        vehiculoId = 3L,
                        kid = "belmonte-qr-v1",
                        jti = "jti-99",
                        expiresAt = "2026-11-30T03:15:00Z",
                        verificadoEn = "2026-11-30T03:05:00Z"
                    )
                )
            }
        }

        val repo = ViajeQrRepository(apiService = api)

        motivos.forEach { (motivo, expectedValid) ->
            currentMotivo = motivo
            currentValid = expectedValid
            val res = repo.verificarQrOnline(105L, "hdr.pay.sig")
            assertTrue("Motivo $motivo debe retornar Exito HTTP 200", res is Resultado.Exito)
            val body = (res as Resultado.Exito).datos
            assertEquals(expectedValid, body.valid)
            assertEquals(motivo, body.motivoNormalizado)
            assertTrue(QrFormatHelpers.descripcionMotivoOnline(motivo).isNotBlank())
        }

        httpErrorCode = 403
        val err403 = repo.verificarQrOnline(105L, "hdr.pay.sig") as Resultado.ErrorNegocio
        assertEquals(403, err403.codigo)

        httpErrorCode = 404
        val err404 = repo.verificarQrOnline(105L, "hdr.pay.sig") as Resultado.ErrorNegocio
        assertEquals(404, err404.codigo)

        httpErrorCode = null
        throwIo = true
        val errRed = repo.verificarQrOnline(105L, "hdr.pay.sig")
        assertTrue(errRed is Resultado.ErrorRed)
    }

    @Test
    fun authInterceptorTrataJwksComoPublicoYEmisionVerificacionComoProtegidos() {
        var unauthorizedCalls = 0
        val interceptor = AuthInterceptor(
            tokenProvider = { "jwt-activo" },
            onUnauthorized = { unauthorizedCalls++ }
        )

        val keysChain = FakeChain(
            Request.Builder().url("http://10.0.2.2:8080/api/traslados/qr/keys").build(),
            responseCode = 401
        )
        interceptor.intercept(keysChain)
        assertNull("GET /api/traslados/qr/keys no debe enviar Authorization", keysChain.proceededRequest?.header("Authorization"))
        assertEquals(0, unauthorizedCalls)

        val emitChain = FakeChain(
            Request.Builder().url("http://10.0.2.2:8080/api/traslados/15/qr").build(),
            responseCode = 401
        )
        interceptor.intercept(emitChain)
        assertEquals("Bearer jwt-activo", emitChain.proceededRequest?.header("Authorization"))
        assertEquals(1, unauthorizedCalls)

        val verifyChain = FakeChain(
            Request.Builder().url("http://10.0.2.2:8080/api/traslados/15/qr/verificar").build(),
            responseCode = 200
        )
        interceptor.intercept(verifyChain)
        assertEquals("Bearer jwt-activo", verifyChain.proceededRequest?.header("Authorization"))
        assertEquals(1, unauthorizedCalls)
    }

    @Test
    fun deserializaDtosQrYParseaCacheControlMaxAge() {
        val emitJson = """
            {
              "qrToken": "a.b.c",
              "trasladoId": 88,
              "conductorId": 14,
              "kid": "belmonte-qr-v1",
              "jti": "11111111-2222-4333-8444-555555555555",
              "issuedAt": "2026-11-30T03:00:00Z",
              "expiresAt": "2026-11-30T03:15:00Z",
              "ttlSeconds": 900,
              "schemaVersion": 1
            }
        """.trimIndent()
        val emit = gson.fromJson(emitJson, EmitirQrResponse::class.java)
        assertEquals("a.b.c", emit.qrToken)
        assertEquals(88L, emit.trasladoId)
        assertEquals(900L, emit.ttlSeconds)
        assertEquals(1, emit.schemaVersion)

        val verifyJson = """
            {
              "valid": true,
              "motivo": "OK",
              "trasladoId": 88,
              "estadoActual": "EN_CURSO",
              "conductorId": 14,
              "vehiculoId": 5,
              "kid": "belmonte-qr-v1",
              "jti": "11111111-2222-4333-8444-555555555555",
              "expiresAt": "2026-11-30T03:15:00Z",
              "verificadoEn": "2026-11-30T03:02:00Z"
            }
        """.trimIndent()
        val verify = gson.fromJson(verifyJson, VerificarQrResponse::class.java)
        assertTrue(verify.valid)
        assertEquals("OK", verify.motivoNormalizado)
        assertEquals("EN_CURSO", verify.estadoActual)

        assertEquals(300L, ViajeQrRepository.parseCacheMaxAgeSeconds("public, max-age=300"))
        assertEquals(60L, ViajeQrRepository.parseCacheMaxAgeSeconds("public, max-age=5"))
        assertEquals(300L, ViajeQrRepository.parseCacheMaxAgeSeconds(null))
        assertEquals("900s (15 min)", QrFormatHelpers.formatearTtl(900L))

        // Verifica que emisión y verificación online declaran Cache-Control: no-store en ApiService
        val emitHeaders = ApiService::class.java.declaredMethods
            .first { it.name == "emitirQrTraslado" }
            .getAnnotation(retrofit2.http.Headers::class.java)
            ?.value
            ?.toList()
            .orEmpty()
        assertTrue(emitHeaders.contains("Cache-Control: no-store"))

        val verifyHeaders = ApiService::class.java.declaredMethods
            .first { it.name == "verificarQrTraslado" }
            .getAnnotation(retrofit2.http.Headers::class.java)
            ?.value
            ?.toList()
            .orEmpty()
        assertTrue(verifyHeaders.contains("Cache-Control: no-store"))
    }

    // --- Helpers criptográficos reales ES256 (ECDSA P-256) ---

    private fun generarParP256(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        return kpg.generateKeyPair()
    }

    private fun crearJwk(kid: String, keyPair: KeyPair): QrJwkDto {
        val pub = keyPair.public as ECPublicKey
        return QrJwkDto(
            kty = "EC",
            crv = "P-256",
            use = "sig",
            alg = "ES256",
            kid = kid,
            x = b64Url(toFixed32UnsignedBytes(pub.w.affineX)),
            y = b64Url(toFixed32UnsignedBytes(pub.w.affineY))
        )
    }

    private fun firmarQrJws(
        keyPair: KeyPair,
        kid: String,
        trasladoId: Long,
        conductorId: Long?,
        iat: Long,
        exp: Long,
        alg: String = "ES256",
        typ: String = "belmonte-qr+jwt",
        iss: String = QrTokenVerifier.DEFAULT_ISSUER,
        aud: String = QrTokenVerifier.DEFAULT_AUDIENCE,
        ver: Int = 1
    ): String {
        val headerMap = linkedMapOf(
            "alg" to alg,
            "typ" to typ,
            "kid" to kid
        )
        val payloadMap = linkedMapOf<String, Any?>(
            "iss" to iss,
            "aud" to aud,
            "sub" to "traslado:$trasladoId",
            "jti" to UUID.randomUUID().toString(),
            "iat" to iat,
            "exp" to exp,
            "ver" to ver,
            "trasladoId" to trasladoId,
            "conductorId" to conductorId,
            "usuarioId" to 1L
        )

        val headerB64 = b64Url(gson.toJson(headerMap).toByteArray(StandardCharsets.UTF_8))
        val payloadB64 = b64Url(gson.toJson(payloadMap).toByteArray(StandardCharsets.UTF_8))
        val signingInput = "$headerB64.$payloadB64"

        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(keyPair.private)
        sig.update(signingInput.toByteArray(StandardCharsets.US_ASCII))
        val derSignature = sig.sign()
        val rawSignature = derToRawEs256(derSignature)
        return "$signingInput.${b64Url(rawSignature)}"
    }

    private fun derToRawEs256(der: ByteArray): ByteArray {
        require(der.isNotEmpty() && der[0] == 0x30.toByte()) { "Firma DER inválida" }
        var idx = 2
        if ((der[1].toInt() and 0x80) != 0) {
            idx = 2 + (der[1].toInt() and 0x7F)
        }
        require(der[idx] == 0x02.toByte()) { "Falta tag INTEGER para R" }
        val rLen = der[idx + 1].toInt() and 0xFF
        val rBytes = der.copyOfRange(idx + 2, idx + 2 + rLen)
        idx += 2 + rLen

        require(der[idx] == 0x02.toByte()) { "Falta tag INTEGER para S" }
        val sLen = der[idx + 1].toInt() and 0xFF
        val sBytes = der.copyOfRange(idx + 2, idx + 2 + sLen)

        val raw = ByteArray(64)
        val rFixed = toFixed32UnsignedBytes(BigInteger(1, rBytes))
        val sFixed = toFixed32UnsignedBytes(BigInteger(1, sBytes))
        System.arraycopy(rFixed, 0, raw, 0, 32)
        System.arraycopy(sFixed, 0, raw, 32, 32)
        return raw
    }

    private fun toFixed32UnsignedBytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(32)
        val start = if (raw.size > 32 && raw[0] == 0.toByte()) 1 else 0
        val copyLen = raw.size - start
        System.arraycopy(raw, start, out, 32 - copyLen, copyLen)
        return out
    }

    private fun b64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private class FakeChain(
        private val initialRequest: Request,
        private val responseCode: Int
    ) : Interceptor.Chain {
        var proceededRequest: Request? = null
        override fun request(): Request = initialRequest
        override fun proceed(request: Request): okhttp3.Response {
            proceededRequest = request
            return okhttp3.Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message("Test")
                .body("""{"error":"Test"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 1000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 1000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 1000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }

    private open class StubQrApiService : ApiService {
        override suspend fun obtenerConductores(): Response<List<ConductorDto>> = TODO()
        override suspend fun login(request: LoginRequest): Response<AuthResponse> = TODO()
        override suspend fun renovarSesion(): Response<AuthResponse> = TODO()
        override suspend fun logout(): Response<MensajeResponse> = TODO()
        override suspend fun obtenerSesionesPropias(): Response<SesionesResponse> = TODO()
        override suspend fun revocarOtrasSesiones(): Response<RevocarOtrasSesionesResponse> = TODO()
        override suspend fun revocarSesionPropia(sesionId: String): Response<RevocarSesionResponse> = TODO()
        override suspend fun activarCuenta(request: ActivarCuentaRequest): Response<MensajeResponse> = TODO()
        override suspend fun solicitarRecuperacion(request: SolicitarRecuperacionRequest): Response<MensajeResponse> = TODO()
        override suspend fun cambiarPasswordRecuperacion(request: CambiarPasswordRecuperacionRequest): Response<MensajeResponse> = TODO()
        override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> = TODO()
        override suspend fun obtenerRoles(): Response<List<RolDto>> = TODO()
        override suspend fun crearUsuarioDirecto(request: CrearUsuarioDirectoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarEstadoUsuario(id: Long, idempotencyKey: String, request: CambiarEstadoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarRolUsuario(id: Long, idempotencyKey: String, request: CambiarRolUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun asignarEmpresaUsuario(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun consultarOperacionCambioUsuario(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerSesionesUsuarioAdmin(id: Long): Response<SesionesUsuarioAdminResponse> = TODO()
        override suspend fun revocarSesionUsuarioAdmin(id: Long, sesionId: String): Response<RevocarSesionUsuarioAdminResponse> = TODO()
        override suspend fun revocarTodasSesionesUsuarioAdmin(id: Long): Response<RevocarSesionesUsuarioResponse> = TODO()
        override suspend fun enviarCorreoPrueba(request: CorreoPruebaRequest): Response<CorreoPruebaResponse> = TODO()
        override suspend fun obtenerPersonas(q: String?, nombre: String?, email: String?, documento: String?, paisDocumentoId: Long?, tipoDocumentoId: Long?, conUsuario: Boolean?, pagina: Int?, tamano: Int?): Response<JsonElement> = TODO()
        override suspend fun obtenerPersonaPorId(id: Long): Response<PersonaDetalleDto> = TODO()
        override suspend fun crearPersona(request: CrearPersonaRequest): Response<PersonaDetalleDto> = TODO()
        override suspend fun obtenerInvitaciones(personaId: Long?): Response<List<InvitacionDto>> = TODO()
        override suspend fun crearInvitacion(request: CrearInvitacionRequest): Response<CrearInvitacionResponse> = TODO()
        override suspend fun revocarInvitacion(id: Long): Response<RevocarInvitacionResponse> = TODO()
        override suspend fun revocarInvitacionesPersona(personaId: Long): Response<RevocarInvitacionesPersonaResponse> = TODO()
        override suspend fun obtenerComunas(): Response<List<ComunaDto>> = TODO()
        override suspend fun obtenerPaises(): Response<List<PaisDto>> = TODO()
        override suspend fun obtenerTiposDocumento(): Response<List<TipoDocumentoDto>> = TODO()
        override suspend fun obtenerEmpresas(q: String?, soloActivas: Boolean?): Response<List<EmpresaResumenDto>> = TODO()
        override suspend fun obtenerEmpresasAdmin(q: String?, rut: String?, razonSocial: String?, soloActivas: Boolean?, pagina: Int?, tamano: Int?): Response<JsonElement> = TODO()
        override suspend fun obtenerEmpresaPorId(id: Long): Response<EmpresaDetalleDto> = TODO()
        override suspend fun crearEmpresa(idempotencyKey: String, request: EmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun actualizarEmpresa(id: Long, idempotencyKey: String, request: EmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun cambiarEstadoEmpresa(id: Long, idempotencyKey: String, request: CambiarEstadoEmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun consultarOperacionEmpresa(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun crearPasajero(idempotencyKey: String, request: CrearPasajeroRequest): Response<PasajeroDto> = TODO()
        override suspend fun consultarOperacionPasajero(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun buscarPasajeros(request: BusquedaPasajeroRequest): Response<BusquedaPasajeroResponse> = TODO()
        override suspend fun obtenerVehiculos(soloActivos: Boolean?): Response<List<VehiculoResponse>> = TODO()
        override suspend fun obtenerVehiculoPorId(id: Long): Response<VehiculoResponse> = TODO()
        override suspend fun crearVehiculo(request: VehiculoRequest): Response<VehiculoResponse> = TODO()
        override suspend fun cambiarEstadoVehiculo(id: Long, idempotencyKey: String, request: CambiarEstadoRequest): Response<VehiculoResponse> = TODO()
        override suspend fun consultarEstadoOperacionVehiculo(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerTiposVehiculo(): Response<List<TipoVehiculoDto>> = TODO()
        override suspend fun obtenerMarcasVehiculo(): Response<List<MarcaVehiculoDto>> = TODO()
        override suspend fun obtenerModelosVehiculo(): Response<List<ModeloVehiculoDto>> = TODO()
        override suspend fun crearTraslado(idempotencyKey: String, request: CrearTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> = TODO()
        override suspend fun obtenerTrasladosPendientes(): Response<List<TrasladoResponse>> = TODO()
        override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> = TODO()
        override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> = TODO()
        override suspend fun asignarTraslado(id: Long, idempotencyKey: String, request: AsignarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun editarRutaTraslado(id: Long, idempotencyKey: String, request: EditarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun cambiarEstadoTraslado(id: Long, idempotencyKey: String, request: CambiarEstadoTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun cancelarTraslado(id: Long, idempotencyKey: String, request: CancelarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun consultarOperacionTraslado(tipo: String, clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerClavesQr(): Response<QrJwksResponse> = TODO()
        override suspend fun emitirQrTraslado(id: Long): Response<EmitirQrResponse> = TODO()
        override suspend fun verificarQrTraslado(id: Long, request: VerificarQrRequest): Response<VerificarQrResponse> = TODO()
        override suspend fun registrarDispositivo(request: com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest): Response<MensajeResponse> = Response.success(MensajeResponse("OK"))
        override suspend fun desregistrarDispositivo(request: com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest): Response<MensajeResponse> = Response.success(MensajeResponse("OK"))
        override suspend fun iniciarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayResponse> = TODO()
        override suspend fun confirmarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse> = TODO()
        override suspend fun evaluarTraslado(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.EvaluarTrasladoRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse> = TODO()
    }
}
