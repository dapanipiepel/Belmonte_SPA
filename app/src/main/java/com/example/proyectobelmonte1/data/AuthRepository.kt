package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.session.SessionPersistence
import com.example.proyectobelmonte1.data.session.UserSession
import java.io.IOException

class AuthRepository(
    private val apiService: ApiService,
    private val sessionPersistence: SessionPersistence
) {

    suspend fun login(email: String, password: String): Resultado<UserSession> {
        return try {
            val response = apiService.login(LoginRequest(email = email.trim(), password = password))
            if (response.isSuccessful && response.body() != null) {
                val session = sessionPersistence.guardarSesionAuth(response.body()!!)
                Resultado.Exito(session)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("No se pudo conectar con el servidor. Verifica tu conexión.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al iniciar sesión.")
        }
    }

    suspend fun renovarSesion(): Resultado<UserSession> {
        return try {
            val response = apiService.renovarSesion()
            if (response.isSuccessful && response.body() != null) {
                val session = sessionPersistence.guardarSesionAuth(response.body()!!)
                Resultado.Exito(session)
            } else {
                if (response.code() == 401) {
                    sessionPersistence.cerrarSesion()
                }
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al intentar renovar la sesión.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al renovar sesión.")
        }
    }

    suspend fun logout(): Resultado<Unit> {
        return try {
            val response = apiService.logout()
            sessionPersistence.cerrarSesion()
            if (response.isSuccessful || response.code() == 401) {
                Resultado.Exito(Unit)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            sessionPersistence.cerrarSesion()
            Resultado.Exito(Unit)
        } catch (_: Exception) {
            sessionPersistence.cerrarSesion()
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

    suspend fun revocarOtrasSesiones(): Resultado<RevocarOtrasSesionesResponse> {
        return try {
            val response = apiService.revocarOtrasSesiones()
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al revocar otras sesiones.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al revocar otras sesiones.")
        }
    }

    suspend fun revocarSesionPropia(sesionId: String): Resultado<RevocarSesionResponse> {
        return try {
            val response = apiService.revocarSesionPropia(sesionId.trim())
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al revocar la sesión.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al revocar la sesión.")
        }
    }

    suspend fun activarCuenta(token: String, password: String): Resultado<MensajeResponse> {
        return try {
            val response = apiService.activarCuenta(
                ActivarCuentaRequest(token = token.trim(), password = password)
            )
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: MensajeResponse("Cuenta activada correctamente."))
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al activar la cuenta.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al activar la cuenta.")
        }
    }

    suspend fun solicitarRecuperacion(email: String): Resultado<MensajeResponse> {
        return try {
            val response = apiService.solicitarRecuperacion(
                SolicitarRecuperacionRequest(email = email.trim())
            )
            if (response.isSuccessful) {
                Resultado.Exito(
                    response.body() ?: MensajeResponse("Si la cuenta está disponible, recibirás un correo.")
                )
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al solicitar recuperación de contraseña.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al solicitar recuperación.")
        }
    }

    suspend fun cambiarPasswordRecuperacion(
        token: String,
        password: String
    ): Resultado<MensajeResponse> {
        return try {
            val response = apiService.cambiarPasswordRecuperacion(
                CambiarPasswordRecuperacionRequest(token = token.trim(), password = password)
            )
            if (response.isSuccessful) {
                Resultado.Exito(
                    response.body() ?: MensajeResponse("Contraseña actualizada correctamente.")
                )
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al actualizar la contraseña.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al actualizar la contraseña.")
        }
    }

    suspend fun registrarDispositivo(token: String): Resultado<MensajeResponse> {
        if (token.isBlank()) return Resultado.Exito(MensajeResponse("Token vacío."))
        return try {
            val response = apiService.registrarDispositivo(
                RegistrarDispositivoRequest(token = token.trim(), plataforma = "ANDROID")
            )
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: MensajeResponse("Dispositivo registrado."))
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al registrar dispositivo.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al registrar dispositivo.")
        }
    }

    suspend fun desregistrarDispositivo(token: String): Resultado<MensajeResponse> {
        if (token.isBlank()) return Resultado.Exito(MensajeResponse("Token vacío."))
        return try {
            val response = apiService.desregistrarDispositivo(
                RegistrarDispositivoRequest(token = token.trim(), plataforma = "ANDROID")
            )
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: MensajeResponse("Dispositivo desregistrado."))
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al desregistrar dispositivo.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al desregistrar dispositivo.")
        }
    }
}
