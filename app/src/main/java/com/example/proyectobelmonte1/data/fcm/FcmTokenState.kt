package com.example.proyectobelmonte1.data.fcm

import com.google.gson.annotations.SerializedName

/**
 * Estado persistido cifrado del token FCM en el dispositivo.
 * Permite conservar tokens obtenidos antes del login o tras fallos de red/sesión
 * y detectar rotaciones o cambios de usuario en el mismo dispositivo.
 */
data class FcmTokenState(
    @SerializedName("token") val token: String? = null,
    @SerializedName("pendienteSincronizacion") val pendienteSincronizacion: Boolean = false,
    @SerializedName("ultimoTokenSincronizado") val ultimoTokenSincronizado: String? = null,
    @SerializedName("usuarioSincronizadoId") val usuarioSincronizadoId: Long? = null
) {
    fun requiereSincronizacionPara(usuarioId: Long, tokenObjetivo: String? = token): Boolean {
        val limpio = tokenObjetivo?.trim().orEmpty()
        if (limpio.isEmpty() || usuarioId <= 0L) return false
        return pendienteSincronizacion ||
            ultimoTokenSincronizado != limpio ||
            usuarioSincronizadoId != usuarioId
    }
}

interface FcmTokenPersistence {
    suspend fun obtenerEstadoFcm(): FcmTokenState
    suspend fun guardarEstadoFcm(state: FcmTokenState)
    suspend fun limpiarEstadoFcm()
}
