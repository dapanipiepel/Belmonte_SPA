package com.example.proyectobelmonte1.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor de OkHttp que:
 * 1) No envía Authorization: Bearer en rutas públicas (/api/auth/login, /activar, /recuperacion).
 * 2) Adjunta Authorization: Bearer <token> en rutas protegidas cuando existe sesión activa.
 * 3) Notifica globalmente ante respuestas HTTP 401 en rutas protegidas para limpiar sesión/caché.
 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider,
    private val onUnauthorized: () -> Unit = {}
) : Interceptor {

    companion object {
        private val PUBLIC_PATHS = setOf(
            "/api/auth/login",
            "/api/auth/activar",
            "/api/auth/recuperacion",
            "/api/auth/recuperacion/cambiar"
        )

        internal fun isPublicPath(path: String): Boolean {
            val normalized = path.trimEnd('/')
            return normalized in PUBLIC_PATHS
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath
        val isPublic = isPublicPath(path)

        val requestToProceed = if (isPublic) {
            originalRequest.newBuilder()
                .removeHeader("Authorization")
                .build()
        } else {
            val token = tokenProvider.getToken()
            if (token.isNullOrBlank() || originalRequest.header("Authorization") != null) {
                originalRequest
            } else {
                originalRequest.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
        }

        val response = chain.proceed(requestToProceed)

        if (response.code == 401 && !isPublic && path.trimEnd('/') != "/api/auth/logout") {
            onUnauthorized()
        }

        return response
    }
}
