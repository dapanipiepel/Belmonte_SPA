package com.example.proyectobelmonte1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.navigation.AppNavigation
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializar administrador de sesión y cliente Retrofit en el inicio de la aplicación
        val sessionManager = SessionManager.getInstance(applicationContext)
        RetrofitClient.initialize(sessionManager)

        enableEdgeToEdge()

        setContent {
            ProyectoBelmonte1Theme {
                AppNavigation()
            }
        }
    }
}
