package com.example.proyectobelmonte1.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor de OkHttp que adjunta el token JWT de autenticación en la cabecera Authorization
 * de las peticiones salientes cuando dicho token existe.
 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = tokenProvider.getToken()

        // Si el token es nulo, vacío o en blanco, enviamos la solicitud sin modificar
        if (token.isNullOrBlank()) {
            return chain.proceed(originalRequest)
        }

        // Agregar encabezado Authorization: Bearer <token>
        val authenticatedRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()

        return chain.proceed(authenticatedRequest)
    }
}
