package com.example.proyectobelmonte1.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.proyectobelmonte1.MainActivity
import com.example.proyectobelmonte1.R
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BelmonteFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "belmonte_traslados_channel"
        const val CHANNEL_NAME = "Traslados Belmonte"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sessionManager = SessionManager.getInstance(appContext)
                sessionManager.guardarFcmToken(token)
                val session = sessionManager.getCurrentSession()
                if (session != null && session.esActiva) {
                    val container = AppContainerProvider.get(appContext)
                    container.authRepository?.registrarDispositivo(token)
                }
            } catch (_: Exception) {
                // Graceful fallback ante backend 404/503 o sin red
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val titulo = remoteMessage.notification?.title
            ?: remoteMessage.data["titulo"]
            ?: remoteMessage.data["title"]
            ?: "Belmonte Traslados"

        val cuerpo = remoteMessage.notification?.body
            ?: remoteMessage.data["mensaje"]
            ?: remoteMessage.data["body"]
            ?: ""

        mostrarNotificacion(titulo, cuerpo, remoteMessage.data)
    }

    private fun mostrarNotificacion(
        titulo: String,
        cuerpo: String,
        data: Map<String, String>
    ) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones de traslados y avisos corporativos"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            for ((key, value) in data) {
                putExtra(key, value)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        val notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        notificationManager.notify(notificationId, builder.build())
    }
}
