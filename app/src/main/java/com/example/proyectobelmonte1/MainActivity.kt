package com.example.proyectobelmonte1

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.proyectobelmonte1.data.fcm.FcmNotificationEventBus
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.navigation.AppNavigation
import com.example.proyectobelmonte1.service.BelmonteNotificationHelper
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionManager = SessionManager.getInstance(applicationContext)
        RetrofitClient.initialize(
            provider = sessionManager,
            onUnauthorized = { sessionManager.notificarSesionInvalida() }
        )

        // Garantiza que el canal de notificaciones exista antes de recibir push en segundo plano
        BelmonteNotificationHelper.asegurarCanalNotificaciones(applicationContext)

        procesarIntentNotificacion(intent)

        enableEdgeToEdge()

        setContent {
            ProyectoBelmonte1Theme {
                AppNavigation()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        procesarIntentNotificacion(intent)
    }

    private fun procesarIntentNotificacion(intent: Intent?) {
        val parsed = FcmPayloadParser.parseDesdeIntent(intent) ?: return
        FcmNotificationEventBus.publicarNavegacionPendiente(parsed)
    }
}
