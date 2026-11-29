package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import com.example.proyectobelmonte1.data.session.SessionManager
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class AuthInterceptorTest {

    @Test
    fun noEnviaBearerEnRutasPublicasNiDisparaUnauthorizedEnLogin401() {
        var unauthorizedCalls = 0
        val interceptor = AuthInterceptor(
            tokenProvider = TokenProvider { "jwt-existente" },
            onUnauthorized = { unauthorizedCalls++ }
        )

        val rutasPublicas = listOf(
            "http://10.0.2.2:8080/api/auth/login",
            "http://10.0.2.2:8080/api/auth/activar",
            "http://10.0.2.2:8080/api/auth/recuperacion",
            "http://10.0.2.2:8080/api/auth/recuperacion/cambiar"
        )

        rutasPublicas.forEach { url ->
            val chain = FakeChain(
                initialRequest = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer viejo")
                    .build(),
                responseCode = 401
            )
            interceptor.intercept(chain)
            assertNull("No debía enviar Authorization en $url", chain.proceededRequest?.header("Authorization"))
        }

        assertEquals(0, unauthorizedCalls)
    }

    @Test
    fun enviaBearerEnRutaProtegidaYDisparaOnUnauthorizedAnte401() {
        var unauthorizedCalls = 0
        val interceptor = AuthInterceptor(
            tokenProvider = TokenProvider { "jwt-activo" },
            onUnauthorized = { unauthorizedCalls++ }
        )

        val chain = FakeChain(
            initialRequest = Request.Builder().url("http://10.0.2.2:8080/api/traslados").build(),
            responseCode = 401
        )
        interceptor.intercept(chain)

        assertEquals("Bearer jwt-activo", chain.proceededRequest?.header("Authorization"))
        assertEquals(1, unauthorizedCalls)
    }

    @Test
    fun ignora401TardioSiElTokenVigenteYaFueRenovadoYNormalizaPrefijoBearer() {
        var tokenActual = "Bearer jwt-viejo"
        var unauthorizedCalls = 0
        val interceptor = AuthInterceptor(
            tokenProvider = TokenProvider { tokenActual },
            onUnauthorized = { unauthorizedCalls++ }
        )

        val chainRenovadoEnVuelo = FakeChain(
            initialRequest = Request.Builder().url("http://10.0.2.2:8080/api/traslados").build(),
            responseCode = 401,
            onProceed = {
                // Simula que otra corrutina renovó la sesión antes de volver el 401
                tokenActual = "jwt-renovado"
            }
        )
        interceptor.intercept(chainRenovadoEnVuelo)

        assertEquals("Bearer jwt-viejo", chainRenovadoEnVuelo.proceededRequest?.header("Authorization"))
        assertEquals("Un 401 con token anterior no debe invalidar el token renovado", 0, unauthorizedCalls)

        // Si el header ya traía "bearer jwt-renovado" y sigue vigente, sí debe invalidar
        val chainMismoTokenConPrefijo = FakeChain(
            initialRequest = Request.Builder()
                .url("http://10.0.2.2:8080/api/traslados")
                .header("Authorization", "  bearer   jwt-renovado  ")
                .build(),
            responseCode = 401
        )
        interceptor.intercept(chainMismoTokenConPrefijo)
        assertEquals(1, unauthorizedCalls)

        // /api/auth/logout con 401 nunca debe disparar onUnauthorized
        val chainLogout = FakeChain(
            initialRequest = Request.Builder().url("http://10.0.2.2:8080/api/auth/logout").build(),
            responseCode = 401
        )
        interceptor.intercept(chainLogout)
        assertEquals(1, unauthorizedCalls)

        // Normalización y equivalencia segura en SessionManager
        assertEquals("abc.def.ghi", SessionManager.normalizarToken("Bearer abc.def.ghi"))
        assertEquals("abc.def.ghi", SessionManager.normalizarToken("  bearer   abc.def.ghi "))
        assertTrue(SessionManager.tokensEquivalentes("Bearer abc.def.ghi", "abc.def.ghi"))
        assertFalse(SessionManager.tokensEquivalentes("Bearer abc", "Bearer xyz"))
    }

    private class FakeChain(
        private val initialRequest: Request,
        private val responseCode: Int,
        private val onProceed: () -> Unit = {}
    ) : Interceptor.Chain {

        var proceededRequest: Request? = null

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
            onProceed()
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message("Test")
                .body("""{"error":"No autorizado"}""".toResponseBody("application/json".toMediaType()))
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
}
