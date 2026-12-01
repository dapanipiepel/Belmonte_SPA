package com.example.proyectobelmonte1.data.fcm

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bus reactivo ligero en memoria que conecta:
 * 1) Mensajes FCM recibidos mientras el proceso está activo -> reconciliación inmediata en ViewModel.
 * 2) Taps en notificaciones (MainActivity onCreate / onNewIntent) -> navegación al traslado correspondiente.
 */
object FcmNotificationEventBus {

    private val _mensajesRecibidos = MutableSharedFlow<ParsedFcmNotification>(extraBufferCapacity = 16)
    val mensajesRecibidos: SharedFlow<ParsedFcmNotification> = _mensajesRecibidos.asSharedFlow()

    private val _navegacionPendiente = MutableStateFlow<ParsedFcmNotification?>(null)
    val navegacionPendiente: StateFlow<ParsedFcmNotification?> = _navegacionPendiente.asStateFlow()

    fun publicarMensajeRecibido(notificacion: ParsedFcmNotification) {
        _mensajesRecibidos.tryEmit(notificacion)
    }

    fun publicarNavegacionPendiente(notificacion: ParsedFcmNotification) {
        _navegacionPendiente.value = notificacion
    }

    fun consumirNavegacionPendiente(): ParsedFcmNotification? {
        val actual = _navegacionPendiente.value
        _navegacionPendiente.value = null
        return actual
    }
}
