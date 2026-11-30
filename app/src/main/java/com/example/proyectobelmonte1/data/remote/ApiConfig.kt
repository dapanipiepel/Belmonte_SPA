package com.example.proyectobelmonte1.data.remote

import com.example.proyectobelmonte1.BuildConfig

/**
 * Configuración centralizada de red para la aplicación Belmonte SPA.
 * Define la URL base para conectar con el backend (API Gateway),
 * restringiendo el tráfico cleartext (HTTP) únicamente a builds debug.
 */
object ApiConfig {

    /**
     * URL base de desarrollo por defecto para el emulador Android (solo debug).
     * http://10.0.2.2:8080/ redirecciona al localhost del equipo anfitrión en el puerto 8080.
     */
    const val DEFAULT_BASE_URL: String = "http://10.0.2.2:8080/"

    /**
     * Resuelve y valida la URL base según el tipo de build.
     * - En debug: permite http:// o https:// y usa [DEFAULT_BASE_URL] si está vacía.
     * - En release: exige estrictamente una URL https:// no vacía y nunca hace fallback a cleartext.
     */
    fun resolveBaseUrl(configuredUrl: String?, isDebug: Boolean): String {
        val candidate = configuredUrl?.trim().orEmpty()
        if (candidate.isBlank()) {
            if (isDebug) {
                return DEFAULT_BASE_URL
            }
            throw IllegalStateException(
                "BuildConfig.BASE_URL no puede estar vacío en builds release."
            )
        }

        val normalized = if (candidate.endsWith("/")) candidate else "$candidate/"
        if (!isDebug && !normalized.startsWith("https://", ignoreCase = true)) {
            throw IllegalStateException(
                "Builds release requieren BASE_URL sobre HTTPS (se recibió '$candidate')."
            )
        }
        if (isDebug &&
            !normalized.startsWith("http://", ignoreCase = true) &&
            !normalized.startsWith("https://", ignoreCase = true)
        ) {
            throw IllegalStateException(
                "BASE_URL inválida en debug: debe comenzar con http:// o https:// (se recibió '$candidate')."
            )
        }
        return normalized
    }

    /**
     * Obtiene la URL base validada desde BuildConfig.
     */
    val BASE_URL: String
        get() = resolveBaseUrl(
            configuredUrl = BuildConfig.BASE_URL,
            isDebug = BuildConfig.DEBUG
        )
}
