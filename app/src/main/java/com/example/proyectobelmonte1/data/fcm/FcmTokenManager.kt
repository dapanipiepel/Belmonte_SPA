package com.example.proyectobelmonte1.data.fcm

import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.session.SessionManager
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object FcmTokenManager {

    fun sincronizarToken(
        sessionManager: SessionManager,
        authRepository: AuthRepository?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
    ) {
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful && !task.result.isNullOrBlank()) {
                    val token = task.result
                    scope.launch {
                        try {
                            sessionManager.guardarFcmToken(token)
                            authRepository?.registrarDispositivo(token)
                        } catch (_: Throwable) {
                            // Tolerancia a fallos de red o backend no desplegado
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Se tolera entorno sin Google Play Services / Firebase en ejecuciones o pruebas
        }
    }
}
