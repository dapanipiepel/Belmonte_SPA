package com.example.proyectobelmonte1.service

import com.example.proyectobelmonte1.data.fcm.FcmNotificationEventBus
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BelmonteFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val CHANNEL_ID = BelmonteNotificationHelper.CHANNEL_ID
        const val CHANNEL_NAME = BelmonteNotificationHelper.CHANNEL_NAME
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val appContext = applicationContext
        serviceScope.launch {
            try {
                val sessionManager = SessionManager.getInstance(appContext)
                RetrofitClient.ensureInitialized(
                    provider = sessionManager,
                    onUnauthorized = { sessionManager.notificarSesionInvalida() }
                )
                val container = AppContainerProvider.get(appContext)
                val coordinator = container.fcmDeviceSyncCoordinator
                if (coordinator != null) {
                    coordinator.onNuevoTokenRecibido(token)
                } else {
                    sessionManager.guardarFcmToken(token)
                }
            } catch (_: Throwable) {
                // El token pendiente se reintentará al autenticar o recuperar conectividad
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val parsed = FcmPayloadParser.parse(
            notificationTitle = remoteMessage.notification?.title,
            notificationBody = remoteMessage.notification?.body,
            data = remoteMessage.data,
            messageId = remoteMessage.messageId,
            sentTimeMillis = remoteMessage.sentTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        )

        val appContext = applicationContext
        serviceScope.launch {
            try {
                val sessionManager = SessionManager.getInstance(appContext)
                RetrofitClient.ensureInitialized(
                    provider = sessionManager,
                    onUnauthorized = { sessionManager.notificarSesionInvalida() }
                )
                val session = sessionManager.esperarInicializacion()
                if (session != null && session.esActiva) {
                    val container = AppContainerProvider.get(appContext)
                    val repoNotif = container.notificacionesRepository
                    val autorizado = repoNotif?.registrarAvisoFcmVerificado(
                        ownerUserId = session.idUsuario,
                        parsed = parsed,
                        rolUsuario = session.rol
                    ) ?: true

                    if (autorizado) {
                        BelmonteNotificationHelper.mostrarNotificacion(appContext, parsed)
                        FcmNotificationEventBus.publicarMensajeRecibido(parsed)
                    }
                } else {
                    BelmonteNotificationHelper.mostrarNotificacion(appContext, parsed)
                }
            } catch (_: Throwable) {
                BelmonteNotificationHelper.mostrarNotificacion(appContext, parsed)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
