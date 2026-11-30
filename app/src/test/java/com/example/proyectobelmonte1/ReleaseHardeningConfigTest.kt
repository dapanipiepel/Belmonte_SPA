package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.ApiConfig
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ReleaseHardeningConfigTest {

    private val dummyTokenProvider = TokenProvider { null }

    @Test
    fun debugPermiteCleartextYUsaDefaultCuandoEstaVacio() {
        assertEquals(
            ApiConfig.DEFAULT_BASE_URL,
            ApiConfig.resolveBaseUrl("", isDebug = true)
        )
        assertEquals(
            "http://10.0.2.2:8080/",
            ApiConfig.resolveBaseUrl("http://10.0.2.2:8080", isDebug = true)
        )
        assertEquals(
            "https://staging.belmonte.cl/",
            ApiConfig.resolveBaseUrl("https://staging.belmonte.cl/", isDebug = true)
        )
    }

    @Test
    fun releaseExigeHttpsYNormalizaBarraFinal() {
        assertEquals(
            "https://api.belmonte.cl/",
            ApiConfig.resolveBaseUrl("https://api.belmonte.cl", isDebug = false)
        )
        assertEquals(
            "https://api.belmonte.cl/",
            ApiConfig.resolveBaseUrl("  https://api.belmonte.cl/  ", isDebug = false)
        )
    }

    @Test
    fun releaseRechazaCleartextYUrlVaciaSinFallbackADebug() {
        assertThrows(IllegalStateException::class.java) {
            ApiConfig.resolveBaseUrl("http://10.0.2.2:8080/", isDebug = false)
        }
        assertThrows(IllegalStateException::class.java) {
            ApiConfig.resolveBaseUrl("", isDebug = false)
        }
        assertThrows(IllegalStateException::class.java) {
            ApiConfig.resolveBaseUrl(null, isDebug = false)
        }
    }

    @Test
    fun retrofitClientDesactivaLogsHttpEnReleaseYUsaHeadersEnDebug() {
        val releaseClient = RetrofitClient.createOkHttpClient(
            provider = dummyTokenProvider,
            isDebug = false
        )
        val releaseLogging = releaseClient.interceptors
            .filterIsInstance<HttpLoggingInterceptor>()
            .firstOrNull()
        assertNotNull(releaseLogging)
        assertEquals(HttpLoggingInterceptor.Level.NONE, releaseLogging!!.level)

        val debugClient = RetrofitClient.createOkHttpClient(
            provider = dummyTokenProvider,
            isDebug = true
        )
        val debugLogging = debugClient.interceptors
            .filterIsInstance<HttpLoggingInterceptor>()
            .firstOrNull()
        assertNotNull(debugLogging)
        assertEquals(HttpLoggingInterceptor.Level.HEADERS, debugLogging!!.level)
    }
}
