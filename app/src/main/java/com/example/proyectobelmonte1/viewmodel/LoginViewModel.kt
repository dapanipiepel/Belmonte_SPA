package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.fcm.FcmTokenManager
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import com.example.proyectobelmonte1.di.AppContainerProvider
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager.getInstance(application)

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

    var cargandoCuenta by mutableStateOf(false)
        private set

    var errorMensaje by mutableStateOf<String?>(null)
        private set

    var infoMensaje by mutableStateOf<String?>(null)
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

    fun limpiarInfoMensaje() {
        infoMensaje = null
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
            infoMensaje = null
            when (val res = repo.login(emailLimpio, contrasena)) {
                is Resultado.Exito -> {
                    sesionAutenticada = res.datos
                    contrasena = ""
                    cargando = false
                    val coordinator = AppContainerProvider.get(getApplication()).fcmDeviceSyncCoordinator
                    if (coordinator != null) {
                        coordinator.sincronizarDispositivoSiCorresponde(forzarConsultaFirebase = true)
                    } else {
                        FcmTokenManager.sincronizarToken(sessionManager, repo, viewModelScope)
                    }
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

    /**
     * Recupera la sesión en SplashScreen:
     * 1) Si no existe sesión o el token local ya expiró, limpia localmente y vuelve a Login.
     * 2) Si existe sesión local vigente, intenta renovarla con POST /api/auth/renovar:
     *    - 200 OK: entra con el token/sesión renovado.
     *    - 401: limpia la sesión local y vuelve limpio a Login.
     *    - ErrorRed: permite modo caché offline SOLO si la expiración real local sigue vigente.
     */
    fun recuperarSesion(onRecuperada: (UserSession?) -> Unit) {
        viewModelScope.launch {
            val session = sessionManager.esperarInicializacion()
            val ahora = System.currentTimeMillis()
            if (session == null || !session.esActiva || session.estaExpirada(ahora)) {
                if (session != null) {
                    sessionManager.cerrarSesion()
                }
                sesionAutenticada = null
                onRecuperada(null)
                return@launch
            }

            val repo = obtenerAuthRepository()
            if (repo == null) {
                sesionAutenticada = session
                onRecuperada(session)
                return@launch
            }

            when (val res = repo.renovarSesion()) {
                is Resultado.Exito -> {
                    sesionAutenticada = res.datos
                    onRecuperada(res.datos)
                }
                is Resultado.ErrorNegocio -> {
                    if (res.sesionExpirada || res.codigo == 401 || res.codigo == 403) {
                        sessionManager.cerrarSesion()
                        sesionAutenticada = null
                        onRecuperada(null)
                    } else if (!session.estaExpirada() && session.esActiva) {
                        sesionAutenticada = session
                        onRecuperada(session)
                    } else {
                        sessionManager.cerrarSesion()
                        sesionAutenticada = null
                        onRecuperada(null)
                    }
                }
                is Resultado.ErrorRed -> {
                    val vigenteOffline = !session.estaExpirada() && session.esActiva
                    if (vigenteOffline) {
                        sesionAutenticada = session
                        onRecuperada(session)
                    } else {
                        sessionManager.cerrarSesion()
                        sesionAutenticada = null
                        onRecuperada(null)
                    }
                }
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    if (!session.estaExpirada() && session.esActiva) {
                        sesionAutenticada = session
                        onRecuperada(session)
                    } else {
                        sessionManager.cerrarSesion()
                        sesionAutenticada = null
                        onRecuperada(null)
                    }
                }
            }
        }
    }

    fun activarCuenta(
        token: String,
        password: String,
        onExito: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val repo = obtenerAuthRepository()
        if (repo == null) {
            onError("Cliente de red no inicializado.")
            return
        }
        viewModelScope.launch {
            cargandoCuenta = true
            when (val res = repo.activarCuenta(token, password)) {
                is Resultado.Exito -> {
                    val msg = res.datos.mensaje?.ifBlank { null } ?: "Cuenta activada. Ya puedes iniciar sesión."
                    infoMensaje = msg
                    cargandoCuenta = false
                    onExito(msg)
                }
                is Resultado.ErrorNegocio -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ErrorRed -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.OperacionPendiente -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ResultadoIncierto -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
            }
        }
    }

    fun solicitarRecuperacion(
        email: String,
        onExito: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val repo = obtenerAuthRepository()
        if (repo == null) {
            onError("Cliente de red no inicializado.")
            return
        }
        viewModelScope.launch {
            cargandoCuenta = true
            when (val res = repo.solicitarRecuperacion(email)) {
                is Resultado.Exito -> {
                    val msg = res.datos.mensaje?.ifBlank { null }
                        ?: "Si la cuenta está disponible, recibirás un correo con el token."
                    cargandoCuenta = false
                    onExito(msg)
                }
                is Resultado.ErrorNegocio -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ErrorRed -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.OperacionPendiente -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ResultadoIncierto -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
            }
        }
    }

    fun cambiarPasswordRecuperacion(
        token: String,
        password: String,
        onExito: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val repo = obtenerAuthRepository()
        if (repo == null) {
            onError("Cliente de red no inicializado.")
            return
        }
        viewModelScope.launch {
            cargandoCuenta = true
            when (val res = repo.cambiarPasswordRecuperacion(token, password)) {
                is Resultado.Exito -> {
                    val msg = res.datos.mensaje?.ifBlank { null }
                        ?: "Contraseña actualizada. Ya puedes iniciar sesión."
                    infoMensaje = msg
                    cargandoCuenta = false
                    onExito(msg)
                }
                is Resultado.ErrorNegocio -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ErrorRed -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.OperacionPendiente -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
                is Resultado.ResultadoIncierto -> {
                    cargandoCuenta = false
                    onError(res.mensaje)
                }
            }
        }
    }

    fun cerrarSesion(onCerrada: () -> Unit) {
        viewModelScope.launch {
            try {
                val repo = obtenerAuthRepository()
                val coordinator = AppContainerProvider.get(getApplication()).fcmDeviceSyncCoordinator
                if (coordinator != null) {
                    coordinator.desregistrarAntesDeLogout()
                } else {
                    val fcmToken = sessionManager.obtenerEstadoFcm().token
                    if (!fcmToken.isNullOrBlank() && repo != null) {
                        runCatching { repo.desregistrarDispositivo(fcmToken) }
                    }
                    sessionManager.limpiarEstadoFcm()
                }
                if (repo != null) {
                    repo.logout()
                } else {
                    sessionManager.cerrarSesion()
                }
            } catch (_: Exception) {
                sessionManager.cerrarSesion()
            }
            sessionManager.consumirAvisoSesionExpirada()
            sesionAutenticada = null
            correo = ""
            contrasena = ""
            errorMensaje = null
            infoMensaje = null
            onCerrada()
        }
    }
}
