package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.fcm.FcmDeviceSyncCoordinator
import com.example.proyectobelmonte1.data.fcm.FcmTokenManager
import com.example.proyectobelmonte1.data.remote.dto.ResumenSesionDto
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import com.example.proyectobelmonte1.di.AppContainer
import com.example.proyectobelmonte1.di.AppContainerProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    application: Application,
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository?,
    private val fcmDeviceSyncCoordinator: FcmDeviceSyncCoordinator? = null
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        container = AppContainerProvider.get(application)
    )

    internal constructor(
        application: Application,
        container: AppContainer
    ) : this(
        application = application,
        sessionManager = container.sessionManager,
        authRepository = container.authRepository,
        fcmDeviceSyncCoordinator = container.fcmDeviceSyncCoordinator
    )

    val sessionState: StateFlow<UserSession?> = sessionManager.sessionState
    val sessionInvalidatedEvents: SharedFlow<Unit> = sessionManager.sessionInvalidatedEvents
    val avisoSesionExpirada: StateFlow<String?> = sessionManager.avisoSesionExpirada

    private val _userRole = MutableStateFlow("")
    val userRole: StateFlow<String> = _userRole.asStateFlow()

    private val _userEmail = MutableStateFlow("")
    val userEmail: StateFlow<String> = _userEmail.asStateFlow()

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _userEmpresaId = MutableStateFlow<Long?>(null)
    val userEmpresaId: StateFlow<Long?> = _userEmpresaId.asStateFlow()

    var sesionesActivas by mutableStateOf<List<ResumenSesionDto>>(emptyList())
        private set

    var sesionActualId by mutableStateOf<String?>(null)
        private set

    var cargandoSesiones by mutableStateOf(false)
        private set

    var mensajeSesiones by mutableStateOf("")
        private set

    init {
        viewModelScope.launch {
            sessionManager.sessionState.collect { session ->
                _userEmail.value = session?.email.orEmpty()
                _userRole.value = session?.rol.orEmpty()
                _userName.value = session?.nombreCompleto.orEmpty()
                _userEmpresaId.value = session?.empresaId
            }
        }
    }

    fun iniciarSesion(email: String, role: String, nombre: String = "") {
        sessionManager.consumirAvisoSesionExpirada()
        _userEmail.value = email
        _userRole.value = role.uppercase()
        _userName.value = nombre
        sincronizarFcmToken()
    }

    fun sincronizarFcmToken(forzarConsultaFirebase: Boolean = true) {
        val coordinator = fcmDeviceSyncCoordinator
        if (coordinator != null) {
            viewModelScope.launch {
                coordinator.sincronizarDispositivoSiCorresponde(forzarConsultaFirebase)
            }
        } else {
            FcmTokenManager.sincronizarToken(
                sessionManager = sessionManager,
                authRepository = authRepository,
                scope = viewModelScope
            )
        }
    }

    fun consumirAvisoSesionExpirada() {
        sessionManager.consumirAvisoSesionExpirada()
    }

    fun limpiarSesionLocal() {
        _userEmail.value = ""
        _userRole.value = ""
        _userName.value = ""
        _userEmpresaId.value = null
        sesionesActivas = emptyList()
        sesionActualId = null
        cargandoSesiones = false
        mensajeSesiones = ""
    }

    fun limpiarMensajeSesiones() {
        mensajeSesiones = ""
    }

    fun cargarSesionesActivas() {
        val repo = authRepository ?: return
        viewModelScope.launch {
            cargandoSesiones = true
            when (val res = repo.obtenerSesionesPropias()) {
                is Resultado.Exito -> {
                    sesionActualId = res.datos.sesionActualId ?: sessionManager.getCurrentSession()?.sesionId
                    sesionesActivas = res.datos.sesiones ?: emptyList()
                }
                is Resultado.ErrorRed -> mensajeSesiones = res.mensaje
                is Resultado.ErrorNegocio -> if (!res.sesionExpirada) mensajeSesiones = res.mensaje
                is Resultado.OperacionPendiente -> mensajeSesiones = res.mensaje
                is Resultado.ResultadoIncierto -> mensajeSesiones = res.mensaje
            }
            cargandoSesiones = false
        }
    }

    fun renovarSesionActual() {
        val repo = authRepository ?: return
        viewModelScope.launch {
            cargandoSesiones = true
            when (val res = repo.renovarSesion()) {
                is Resultado.Exito -> {
                    mensajeSesiones = "Sesión renovada correctamente."
                    sesionActualId = res.datos.sesionId
                    sincronizarFcmToken()
                    cargarSesionesActivas()
                }
                is Resultado.ErrorRed -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ErrorNegocio -> {
                    if (!res.sesionExpirada) mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.OperacionPendiente -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ResultadoIncierto -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
            }
        }
    }

    fun revocarOtrasSesiones() {
        val repo = authRepository ?: return
        viewModelScope.launch {
            cargandoSesiones = true
            when (val res = repo.revocarOtrasSesiones()) {
                is Resultado.Exito -> {
                    mensajeSesiones = "Se revocaron ${res.datos.sesionesRevocadas} sesiones."
                    cargarSesionesActivas()
                }
                is Resultado.ErrorRed -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ErrorNegocio -> {
                    if (!res.sesionExpirada) mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.OperacionPendiente -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ResultadoIncierto -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
            }
        }
    }

    fun revocarSesionPropia(
        sesionId: String,
        onSesionActualRevocada: () -> Unit = {}
    ) {
        val repo = authRepository ?: return
        val esActual = sesionId == sesionActualId || sesionId == sessionManager.getCurrentSession()?.sesionId
        viewModelScope.launch {
            cargandoSesiones = true
            if (esActual) {
                desregistrarDispositivoYLimpiaEstadoLocal()
            }
            when (val res = repo.revocarSesionPropia(sesionId)) {
                is Resultado.Exito -> {
                    if (esActual) {
                        sessionManager.cerrarSesion()
                        sessionManager.consumirAvisoSesionExpirada()
                        limpiarSesionLocal()
                        onSesionActualRevocada()
                    } else {
                        mensajeSesiones = "Sesión revocada correctamente."
                        cargarSesionesActivas()
                    }
                }
                is Resultado.ErrorRed -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ErrorNegocio -> {
                    if (!res.sesionExpirada) mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.OperacionPendiente -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
                is Resultado.ResultadoIncierto -> {
                    mensajeSesiones = res.mensaje
                    cargandoSesiones = false
                }
            }
        }
    }

    fun cerrarSesion(onCerrada: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                // 1) Desregistrar dispositivo mientras el Bearer JWT sigue vigente y limpiar estado local FCM
                desregistrarDispositivoYLimpiaEstadoLocal()
                // 2) Ejecutar POST /api/auth/logout y cerrar sesión local
                if (authRepository != null) {
                    authRepository.logout()
                } else {
                    sessionManager.cerrarSesion()
                }
            } catch (_: Throwable) {
                sessionManager.cerrarSesion()
            } finally {
                sessionManager.consumirAvisoSesionExpirada()
                limpiarSesionLocal()
                onCerrada()
            }
        }
    }

    private suspend fun desregistrarDispositivoYLimpiaEstadoLocal() {
        val coordinator = fcmDeviceSyncCoordinator
        if (coordinator != null) {
            coordinator.desregistrarAntesDeLogout()
        } else {
            val estado = sessionManager.obtenerEstadoFcm()
            val fcmToken = estado.token ?: estado.ultimoTokenSincronizado
            if (!fcmToken.isNullOrBlank() && authRepository != null) {
                try {
                    authRepository.desregistrarDispositivo(fcmToken)
                } catch (_: Throwable) {
                    // Tolera fallos de red sin bloquear el cierre de sesión
                }
            }
            sessionManager.limpiarEstadoFcm()
        }
    }
}
