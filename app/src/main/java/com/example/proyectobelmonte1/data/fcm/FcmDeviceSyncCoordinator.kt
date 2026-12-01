package com.example.proyectobelmonte1.data.fcm

import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.session.UserSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Coordinador recuperable del ciclo de vida del token FCM contra:
 * - POST /api/dispositivos (Bearer JWT + Cache-Control: no-store)
 * - DELETE /api/dispositivos (Bearer JWT + Cache-Control: no-store) antes de logout
 *
 * Garantiza:
 * 1) Si un token llega antes de iniciar sesión o falla por red/sesión, queda persistido
 *    localmente como pendiente de sincronización y se reenvía al autenticarse, volver a
 *    primer plano o recuperar conectividad.
 * 2) Ante rotación de token o cambio de usuario en el dispositivo, re-registra el nuevo token.
 * 3) Antes de ejecutar POST /api/auth/logout, desregistra el dispositivo mientras el Bearer
 *    sigue vigente y limpia el estado local asociado al token.
 */
class FcmDeviceSyncCoordinator(
    private val tokenPersistence: FcmTokenPersistence,
    private val activeSessionProvider: suspend () -> UserSession?,
    private val registrarDispositivo: suspend (String) -> Resultado<MensajeResponse>,
    private val desregistrarDispositivo: suspend (String) -> Resultado<MensajeResponse>,
    private val remoteTokenFetcher: suspend () -> String? = { FcmTokenManager.obtenerTokenFirebaseActual() }
) {

    private val mutex = Mutex()

    /**
     * Procesa un token entregado por `FirebaseMessagingService.onNewToken(token)` o una rotación.
     * Devuelve `true` si quedó sincronizado inmediatamente con el backend, `false` si quedó pendiente.
     */
    suspend fun onNuevoTokenRecibido(nuevoToken: String): Boolean = mutex.withLock {
        val tokenLimpio = nuevoToken.trim()
        if (tokenLimpio.isEmpty()) return@withLock false

        val estadoActual = tokenPersistence.obtenerEstadoFcm()
        val sesion = activeSessionProvider()?.takeIf { it.esActiva }

        if (sesion != null && !estadoActual.requiereSincronizacionPara(sesion.idUsuario, tokenLimpio)) {
            return@withLock true
        }

        val estadoPendiente = estadoActual.copy(
            token = tokenLimpio,
            pendienteSincronizacion = true
        )
        tokenPersistence.guardarEstadoFcm(estadoPendiente)

        if (sesion == null) {
            return@withLock false
        }

        sincronizarInterno(sesion, tokenLimpio, estadoPendiente)
    }

    /**
     * Sincroniza el token local pendiente o recién consultado a Firebase cuando exista sesión activa.
     * Si no hay sesión activa pero se obtiene un token de Firebase, lo guarda como pendiente.
     */
    suspend fun sincronizarDispositivoSiCorresponde(
        forzarConsultaFirebase: Boolean = true
    ): Boolean = mutex.withLock {
        val estadoActual = tokenPersistence.obtenerEstadoFcm()
        val tokenRemoto = if (forzarConsultaFirebase || estadoActual.token.isNullOrBlank()) {
            runCatching { remoteTokenFetcher()?.trim()?.ifEmpty { null } }.getOrNull()
        } else {
            null
        }

        val tokenEfectivo = tokenRemoto ?: estadoActual.token?.trim()?.ifEmpty { null }
        if (tokenEfectivo.isNullOrBlank()) {
            return@withLock false
        }

        val sesion = activeSessionProvider()?.takeIf { it.esActiva }
        if (sesion == null) {
            if (estadoActual.token != tokenEfectivo || !estadoActual.pendienteSincronizacion) {
                tokenPersistence.guardarEstadoFcm(
                    estadoActual.copy(
                        token = tokenEfectivo,
                        pendienteSincronizacion = true
                    )
                )
            }
            return@withLock false
        }

        val tokenCambio = estadoActual.token != tokenEfectivo
        val requiereSync = tokenCambio || estadoActual.requiereSincronizacionPara(sesion.idUsuario, tokenEfectivo)
        if (!requiereSync) {
            return@withLock true
        }

        val estadoPendiente = estadoActual.copy(
            token = tokenEfectivo,
            pendienteSincronizacion = true
        )
        tokenPersistence.guardarEstadoFcm(estadoPendiente)
        sincronizarInterno(sesion, tokenEfectivo, estadoPendiente)
    }

    /**
     * Invoca DELETE /api/dispositivos mientras el Bearer JWT sigue vigente y limpia el estado local
     * del token. Nunca lanza excepción para no bloquear el cierre de sesión.
     */
    suspend fun desregistrarAntesDeLogout(): Boolean = mutex.withLock {
        val estadoActual = tokenPersistence.obtenerEstadoFcm()
        val candidato = estadoActual.token?.trim()?.ifEmpty { null }
            ?: estadoActual.ultimoTokenSincronizado?.trim()?.ifEmpty { null }

        val desregistrado = if (!candidato.isNullOrBlank()) {
            try {
                registrarResultadoDesregistro(desregistrarDispositivo(candidato))
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }

        tokenPersistence.limpiarEstadoFcm()
        desregistrado
    }

    private suspend fun sincronizarInterno(
        sesion: UserSession,
        token: String,
        estadoPendiente: FcmTokenState
    ): Boolean {
        return try {
            when (registrarDispositivo(token)) {
                is Resultado.Exito -> {
                    tokenPersistence.guardarEstadoFcm(
                        FcmTokenState(
                            token = token,
                            pendienteSincronizacion = false,
                            ultimoTokenSincronizado = token,
                            usuarioSincronizadoId = sesion.idUsuario
                        )
                    )
                    true
                }
                else -> {
                    tokenPersistence.guardarEstadoFcm(estadoPendiente)
                    false
                }
            }
        } catch (_: Throwable) {
            tokenPersistence.guardarEstadoFcm(estadoPendiente)
            false
        }
    }

    private fun registrarResultadoDesregistro(resultado: Resultado<MensajeResponse>): Boolean {
        return resultado is Resultado.Exito
    }
}
