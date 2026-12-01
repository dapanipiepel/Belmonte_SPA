package com.example.proyectobelmonte1.data.fcm

import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.session.SessionManager
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object FcmTokenManager {

    private const val FIREBASE_TOKEN_TIMEOUT_MS = 5_000L

    /**
     * Obtiene el token FCM vigente desde FirebaseMessaging de forma tolerante a entornos
     * sin Google Play Services o sin inicialización de Firebase (p. ej. pruebas locales).
     */
    suspend fun obtenerTokenFirebaseActual(): String? {
        return withTimeoutOrNull(FIREBASE_TOKEN_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                try {
                    FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                        val token = if (task.isSuccessful) {
                            task.result?.trim()?.ifEmpty { null }
                        } else {
                            null
                        }
                        if (cont.isActive) cont.resume(token)
                    }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    fun crearCoordinador(
        sessionManager: SessionManager,
        authRepositoryProvider: () -> AuthRepository?,
        remoteTokenFetcher: suspend () -> String? = { obtenerTokenFirebaseActual() }
    ): FcmDeviceSyncCoordinator {
        return FcmDeviceSyncCoordinator(
            tokenPersistence = sessionManager,
            activeSessionProvider = { sessionManager.esperarInicializacion() },
            registrarDispositivo = { token ->
                authRepositoryProvider()?.registrarDispositivo(token)
                    ?: Resultado.ErrorRed("Repositorio de autenticación no disponible.")
            },
            desregistrarDispositivo = { token ->
                authRepositoryProvider()?.desregistrarDispositivo(token)
                    ?: Resultado.ErrorRed("Repositorio de autenticación no disponible.")
            },
            remoteTokenFetcher = remoteTokenFetcher
        )
    }

    fun sincronizarToken(
        sessionManager: SessionManager,
        authRepository: AuthRepository?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
    ) {
        val coordinator = crearCoordinador(
            sessionManager = sessionManager,
            authRepositoryProvider = { authRepository }
        )
        scope.launch {
            coordinator.sincronizarDispositivoSiCorresponde(forzarConsultaFirebase = true)
        }
    }
}
