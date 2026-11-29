package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import java.io.IOException

class AuthRepository(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {

    suspend fun login(email: String, password: String): Resultado<UserSession> {
        return try {
            val response = apiService.login(LoginRequest(email = email.trim(), password = password))
            if (response.isSuccessful && response.body() != null) {
                val session = sessionManager.guardarSesionAuth(response.body()!!)
                Resultado.Exito(session)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("No se pudo conectar con el servidor. Verifica tu conexión.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al iniciar sesión.")
        }
    }

    suspend fun renovarSesion(): Resultado<UserSession> {
        return try {
            val response = apiService.renovarSesion()
            if (response.isSuccessful && response.body() != null) {
                val session = sessionManager.guardarSesionAuth(response.body()!!)
                Resultado.Exito(session)
            } else {
                if (response.code() == 401) {
                    sessionManager.cerrarSesion()
                }
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("Sin conexión al intentar renovar la sesión.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al renovar sesión.")
        }
    }

    suspend fun logout(): Resultado<Unit> {
        return try {
            val response = apiService.logout()
            sessionManager.cerrarSesion()
            if (response.isSuccessful || response.code() == 401) {
                Resultado.Exito(Unit)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            sessionManager.cerrarSesion()
            Resultado.Exito(Unit)
        } catch (_: Exception) {
            sessionManager.cerrarSesion()
            Resultado.Exito(Unit)
        }
    }

    suspend fun obtenerSesionesPropias(): Resultado<SesionesResponse> {
        return try {
            val response = apiService.obtenerSesionesPropias()
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al consultar sesiones activas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al consultar sesiones.")
        }
    }
}
