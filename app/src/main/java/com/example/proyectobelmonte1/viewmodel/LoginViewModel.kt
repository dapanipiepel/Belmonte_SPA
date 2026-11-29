package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager.getInstance(application)
    private val sesionDao = AppDatabase.getDatabase(application).sesionDao()

    private fun obtenerAuthRepository(): AuthRepository? = try {
        AuthRepository(RetrofitClient.apiService, sessionManager)
    } catch (_: Exception) {
        null
    }

    var correo by mutableStateOf("")
        private set

    var contrasena by mutableStateOf("")
        private set

    var cargando by mutableStateOf(false)
        private set

    var errorMensaje by mutableStateOf<String?>(null)
        private set

    var sesionAutenticada by mutableStateOf<UserSession?>(null)
        private set

    fun actualizarCorreo(nuevoCorreo: String) {
        correo = nuevoCorreo
        if (errorMensaje != null) errorMensaje = null
    }

    fun actualizarContrasena(nuevaContrasena: String) {
        contrasena = nuevaContrasena
        if (errorMensaje != null) errorMensaje = null
    }

    fun iniciarSesion(onExito: (UserSession) -> Unit) {
        val emailLimpio = correo.trim()
        if (emailLimpio.isBlank() || contrasena.isBlank()) {
            errorMensaje = "Ingresa tu correo y contraseña."
            return
        }

        val repo = obtenerAuthRepository()
        if (repo == null) {
            errorMensaje = "Cliente de red no inicializado."
            return
        }

        viewModelScope.launch {
            cargando = true
            errorMensaje = null
            when (val res = repo.login(emailLimpio, contrasena)) {
                is Resultado.Exito -> {
                    sesionAutenticada = res.datos
                    contrasena = ""
                    cargando = false
                    onExito(res.datos)
                }
                is Resultado.ErrorNegocio -> {
                    errorMensaje = res.mensaje
                    cargando = false
                }
                is Resultado.ErrorRed -> {
                    errorMensaje = res.mensaje
                    cargando = false
                }
                is Resultado.OperacionPendiente -> {
                    errorMensaje = res.mensaje
                    cargando = false
                }
                is Resultado.ResultadoIncierto -> {
                    errorMensaje = res.mensaje
                    cargando = false
                }
            }
        }
    }

    fun recuperarSesion(onRecuperada: (UserSession?) -> Unit) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            if (session != null && session.esActiva) {
                sesionAutenticada = session
                onRecuperada(session)
            } else {
                if (session != null) {
                    sessionManager.cerrarSesion()
                }
                sesionAutenticada = null
                onRecuperada(null)
            }
        }
    }

    fun cerrarSesion(onCerrada: () -> Unit) {
        viewModelScope.launch {
            try {
                val repo = obtenerAuthRepository()
                if (repo != null) {
                    repo.logout()
                } else {
                    sessionManager.cerrarSesion()
                }
                sesionDao.cerrarSesion()
            } catch (_: Exception) {
                sessionManager.cerrarSesion()
            }
            sesionAutenticada = null
            correo = ""
            contrasena = ""
            errorMensaje = null
            onCerrada()
        }
    }
}
