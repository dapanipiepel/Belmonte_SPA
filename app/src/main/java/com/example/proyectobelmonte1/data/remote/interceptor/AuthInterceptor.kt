package com.example.proyectobelmonte1.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor de OkHttp que:
 * 1) No envía Authorization: Bearer en rutas públicas (/api/auth/login, /activar, /recuperacion).
 * 2) Adjunta Authorization: Bearer <token> en rutas protegidas cuando existe sesión activa.
 * 3) Notifica globalmente ante respuestas HTTP 401 en rutas protegidas solo si el token enviado
 *    sigue correspondiendo a la sesión vigente (evitando que un 401 tardío invalide una sesión renovada).
 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider,
    private val onUnauthorized: () -> Unit = {}
) : Interceptor {

    companion object {
        private val BEARER_PREFIX_REGEX = Regex("^bearer\\s+", RegexOption.IGNORE_CASE)

        private val PUBLIC_PATHS = setOf(
            "/api/auth/login",
            "/api/auth/activar",
            "/api/auth/recuperacion",
            "/api/auth/recuperacion/cambiar",
            "/api/traslados/qr/keys"
        )

        internal fun isPublicPath(path: String): Boolean {
            val normalized = path.trimEnd('/')
            return normalized in PUBLIC_PATHS
        }

        internal fun normalizarToken(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val sinPrefijo = BEARER_PREFIX_REGEX.replaceFirst(trimmed, "").trim()
            return sinPrefijo.ifEmpty { null }
        }

        internal fun debeInvalidarSesion(tokenEnviado: String?, tokenVigente: String?): Boolean {
            val enviadoNorm = normalizarToken(tokenEnviado)
            val vigenteNorm = normalizarToken(tokenVigente)
            return vigenteNorm == null || enviadoNorm == null || enviadoNorm == vigenteNorm
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath
        val isPublic = isPublicPath(path)

        var tokenEnviado: String? = null

        val requestToProceed = if (isPublic) {
            originalRequest.newBuilder()
                .removeHeader("Authorization")
                .build()
        } else {
            val headerExistente = originalRequest.header("Authorization")
            if (headerExistente != null) {
                tokenEnviado = normalizarToken(headerExistente)
                originalRequest
            } else {
                val token = normalizarToken(tokenProvider.getToken())
                tokenEnviado = token
                if (token == null) {
                    originalRequest
                } else {
                    originalRequest.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                }
            }
        }

        val response = chain.proceed(requestToProceed)

        if (response.code == 401 && !isPublic && path.trimEnd('/') != "/api/auth/logout") {
            val tokenVigente = normalizarToken(tokenProvider.getToken())
            if (debeInvalidarSesion(tokenEnviado, tokenVigente)) {
                onUnauthorized()
            }
        }

        return response
    }
}
