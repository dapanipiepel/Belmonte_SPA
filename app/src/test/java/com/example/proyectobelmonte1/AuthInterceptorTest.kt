package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private class FakeChain(
        private val initialRequest: Request,
        private val responseCode: Int
    ) : Interceptor.Chain {

        var proceededRequest: Request? = null

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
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
