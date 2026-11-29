package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager.getInstance(application)
    private val sesionDao = AppDatabase.getDatabase(application).sesionDao()
    private val authRepository: AuthRepository? = try {
        AuthRepository(RetrofitClient.apiService, sessionManager)
    } catch (_: Exception) {
        null
    }

    val sessionState: StateFlow<UserSession?> = sessionManager.sessionState
    val sessionInvalidatedEvents: SharedFlow<Unit> = sessionManager.sessionInvalidatedEvents

    private val _userRole = MutableStateFlow("")
    val userRole: StateFlow<String> = _userRole.asStateFlow()

    private val _userEmail = MutableStateFlow("")
    val userEmail: StateFlow<String> = _userEmail.asStateFlow()

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.sessionState.collect { session ->
                _userEmail.value = session?.email.orEmpty()
                _userRole.value = session?.rol.orEmpty()
                _userName.value = session?.nombreCompleto.orEmpty()
            }
        }
    }

    fun iniciarSesion(email: String, role: String, nombre: String = "") {
        _userEmail.value = email
        _userRole.value = role.uppercase()
        _userName.value = nombre
    }

    fun limpiarSesionLocal() {
        _userEmail.value = ""
        _userRole.value = ""
        _userName.value = ""
    }

    fun cerrarSesion(onCerrada: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (authRepository != null) {
                    authRepository.logout()
                } else {
                    sessionManager.cerrarSesion()
                }
            } finally {
                try {
                    sesionDao.cerrarSesion()
                } catch (_: Exception) {
                }
                limpiarSesionLocal()
                onCerrada()
            }
        }
    }
}
