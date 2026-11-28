package com.example.proyectobelmonte1.data.remote

import com.example.proyectobelmonte1.BuildConfig

/**
 * Configuración centralizada de red para la aplicación Belmonte SPA.
 * Define la URL base para conectar con el backend (API Gateway).
 */
object ApiConfig {

    /**
     * URL base de desarrollo por defecto para el emulador Android.
     * http://10.0.2.2:8080/ redirecciona al localhost del equipo anfitrión en el puerto 8080.
     */
    const val DEFAULT_BASE_URL: String = "http://10.0.2.2:8080/"

    /**
     * Obtiene la URL base configurada desde BuildConfig o el valor por defecto de desarrollo.
     */
    val BASE_URL: String
        get() = try {
            if (BuildConfig.BASE_URL.isNotBlank()) BuildConfig.BASE_URL else DEFAULT_BASE_URL
        } catch (e: Throwable) {
            DEFAULT_BASE_URL
        }
}
