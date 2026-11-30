package com.example.proyectobelmonte1

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.proyectobelmonte1.data.qr.EstadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.qr.QrTokenClaims
import com.example.proyectobelmonte1.data.qr.ResultadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.qr.SecureQrJwksCacheStore
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.QrJwkDto
import com.example.proyectobelmonte1.data.remote.dto.QrJwksCacheSnapshot
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme
import com.example.proyectobelmonte1.view.TarjetaErrorEmisionQr
import com.example.proyectobelmonte1.view.TarjetaMetadatosQrEmitido
import com.example.proyectobelmonte1.view.TarjetaResultadoVerificacionLocal
import com.example.proyectobelmonte1.view.TarjetaResultadoVerificacionOnline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConductorQrUiInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tarjetaMetadatosQrEmitidoMuestraVigenciaTtlYPermiteRenovar() {
        var renovaciones = 0
        val emitido = EmitirQrResponse(
            qrToken = "eyJhbGciOiJFUzI1NiJ9.eyJ0cmFzbGFkb0lkIjoxMn0.firma",
            trasladoId = 12L,
            conductorId = 4L,
            kid = "belmonte-qr-v1",
            jti = "abcdef12-3456-4789-8012-abcdef123456",
            issuedAt = "2026-11-30T03:00:00Z",
            expiresAt = "2026-11-30T03:15:00Z",
            ttlSeconds = 900L,
            schemaVersion = 1
        )

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaMetadatosQrEmitido(
                    emitido = emitido,
                    onRenovar = { renovaciones++ }
                )
            }
        }

        composeRule.onNodeWithText("Vigencia del QR firmado").assertIsDisplayed()
        composeRule.onNodeWithText("TTL: 900s (15 min) · Esquema v1").assertIsDisplayed()
        composeRule.onNodeWithText("Renovar QR").assertIsDisplayed().performClick()
        assertEquals(1, renovaciones)
    }

    @Test
    fun tarjetasVerificacionLocalReflejanLosSeisEstadosRequeridos() {
        val estados = listOf(
            EstadoVerificacionQrLocal.VALIDO_OFFLINE,
            EstadoVerificacionQrLocal.EXPIRADO,
            EstadoVerificacionQrLocal.FIRMA_INVALIDA,
            EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA,
            EstadoVerificacionQrLocal.TRASLADO_DISTINTO,
            EstadoVerificacionQrLocal.TOKEN_INVALIDO
        )

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    estados.forEach { estado ->
                        TarjetaResultadoVerificacionLocal(
                            resultado = ResultadoVerificacionQrLocal(
                                estado = estado,
                                detalle = "Detalle ${estado.name}",
                                claims = if (estado == EstadoVerificacionQrLocal.VALIDO_OFFLINE) {
                                    QrTokenClaims(
                                        alg = "ES256",
                                        typ = "belmonte-qr+jwt",
                                        kid = "belmonte-qr-v1",
                                        iss = "belmonte-viajes-service",
                                        aud = "belmonte-qr-verifier",
                                        sub = "traslado:12",
                                        jti = "jti-1",
                                        iat = 1_800_000_000L,
                                        exp = 1_800_000_900L,
                                        ver = 1,
                                        trasladoId = 12L,
                                        conductorId = 4L,
                                        usuarioId = 1L
                                    )
                                } else {
                                    null
                                }
                            )
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("VÁLIDO (OFFLINE)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("EXPIRADO").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("FIRMA INVÁLIDA").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CLAVE DESCONOCIDA").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TRASLADO DISTINTO").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TOKEN INVÁLIDO").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tarjetaVerificacionOnlineYError409MuestranMotivoYEstadoActual() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                Column {
                    TarjetaResultadoVerificacionOnline(
                        respuesta = VerificarQrResponse(
                            valid = false,
                            motivo = "ESTADO_TRASLADO_INVALIDO",
                            trasladoId = 12L,
                            estadoActual = "FINALIZADO",
                            conductorId = 4L,
                            vehiculoId = 2L,
                            kid = "belmonte-qr-v1"
                        )
                    )
                    TarjetaErrorEmisionQr(
                        codigoHttp = 409,
                        mensaje = "El QR firmado solo puede emitirse en estado ASIGNADO o EN_CURSO."
                    )
                }
            }
        }

        composeRule.onNodeWithText("Confirmación online: RECHAZADO").assertIsDisplayed()
        composeRule.onNodeWithText("Motivo: ESTADO_TRASLADO_INVALIDO").assertIsDisplayed()
        composeRule.onNodeWithText("Estado actual del traslado: Finalizado (FINALIZADO)").assertIsDisplayed()
        composeRule.onNodeWithText("Estado no habilitado para QR (HTTP 409)").assertIsDisplayed()
    }

    @Test
    fun secureQrJwksCacheStorePersisteYRecuperaClavesCifradas() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = SecureQrJwksCacheStore(context)
        val snapshot = QrJwksCacheSnapshot(
            keys = listOf(
                QrJwkDto(
                    kty = "EC",
                    crv = "P-256",
                    use = "sig",
                    alg = "ES256",
                    kid = "belmonte-qr-test",
                    x = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                    y = "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB"
                )
            ),
            fetchedAtEpochMillis = 1_800_000_000_000L,
            expiresAtEpochMillis = 1_800_000_300_000L
        )

        store.limpiar()
        store.guardarSnapshot(snapshot)

        val reloadedStore = SecureQrJwksCacheStore(context)
        val restored = reloadedStore.obtenerSnapshot()
        assertNotNull(restored)
        assertEquals(1, restored?.keys?.size)
        assertEquals("belmonte-qr-test", restored?.keys?.first()?.kid)
        store.limpiar()
    }
}
