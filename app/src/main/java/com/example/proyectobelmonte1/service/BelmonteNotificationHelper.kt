package com.example.proyectobelmonte1.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.proyectobelmonte1.MainActivity
import com.example.proyectobelmonte1.R
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.fcm.ParsedFcmNotification

/**
 * Utilidad centralizada para crear el canal de notificaciones de Belmonte SPA y construir
 * notificaciones claras y navegables hacia el detalle del traslado correspondiente.
 */
object BelmonteNotificationHelper {

    const val CHANNEL_ID = "belmonte_traslados_channel"
    const val CHANNEL_NAME = "Traslados Belmonte"
    const val CHANNEL_DESCRIPTION = "Notificaciones de cambios de estado de traslados y avisos corporativos"

    fun asegurarCanalNotificaciones(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existente = manager.getNotificationChannel(CHANNEL_ID)
        if (existente != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESCRIPTION
            enableLights(true)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun crearIntentNavegacion(
        context: Context,
        parsed: ParsedFcmNotification
    ): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            parsed.trasladoId?.let { putExtra(FcmPayloadParser.EXTRA_TRASLADO_ID, it.toString()) }
            parsed.estado?.let { putExtra(FcmPayloadParser.EXTRA_ESTADO, it) }
            putExtra(FcmPayloadParser.EXTRA_TITULO, parsed.titulo)
            putExtra(FcmPayloadParser.EXTRA_CUERPO, parsed.cuerpo)
            parsed.messageId?.let { putExtra(FcmPayloadParser.EXTRA_MESSAGE_ID, it) }
        }
    }

    fun mostrarNotificacion(
        context: Context,
        parsed: ParsedFcmNotification
    ): Boolean {
        asegurarCanalNotificaciones(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false

        val intent = crearIntentNavegacion(context, parsed)
        val notificationId = calcularNotificationId(parsed)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(parsed.titulo)
            .setContentText(parsed.cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(parsed.cuerpo))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        return try {
            notificationManager.notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    internal fun calcularNotificationId(parsed: ParsedFcmNotification): Int {
        val raw = parsed.dedupeKey.hashCode()
        return if (raw == Int.MIN_VALUE) 1 else kotlin.math.abs(raw).coerceAtLeast(1)
    }
}
