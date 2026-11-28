package com.example.proyectobelmonte1.data.remote.interceptor

/**
 * Interfaz para proporcionar de forma desacoplada el token JWT de sesión.
 * Permite a [AuthInterceptor] obtener el token sin crear dependencias circulares.
 */
fun interface TokenProvider {
    fun getToken(): String?
}
