package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import java.io.IOException

class CatalogoRepository(
    private val apiService: ApiService,
    private val keyStore: IdempotencyKeyStore = IdempotencyKeyStore(),
    private val gson: Gson = Gson()
) {

    suspend fun obtenerComunas(): Resultado<List<ComunaDto>> {
        return try {
            val response = apiService.obtenerComunas()
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar comunas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar comunas.")
        }
    }

    suspend fun obtenerPaises(): Resultado<List<PaisDto>> {
        return try {
            val response = apiService.obtenerPaises()
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar países.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar países.")
        }
    }

    suspend fun obtenerTiposDocumento(): Resultado<List<TipoDocumentoDto>> {
        return try {
            val response = apiService.obtenerTiposDocumento()
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar tipos de documento.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar tipos de documento.")
        }
    }

    suspend fun obtenerEmpresas(
        q: String? = null,
        soloActivas: Boolean? = null
    ): Resultado<List<EmpresaResumenDto>> {
        return try {
            val response = apiService.obtenerEmpresas(q = q, soloActivas = soloActivas)
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar empresas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar empresas.")
        }
    }

    suspend fun obtenerUsuarios(): Resultado<List<UsuarioAuthDto>> {
        return try {
            val response = apiService.obtenerUsuarios()
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar usuarios.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar usuarios.")
        }
    }

    suspend fun obtenerConductoresActivos(): Resultado<List<ConductorDto>> {
        return try {
            val response = apiService.obtenerConductores()
            when {
                response.isSuccessful -> Resultado.Exito(response.body() ?: emptyList())
                response.code() == 404 -> {
                    when (val res = obtenerUsuarios()) {
                        is Resultado.Exito -> Resultado.Exito(
                            res.datos
                                .filter { it.rol.equals("CONDUCTOR", ignoreCase = true) && it.esActivo }
                                .map {
                                    ConductorDto(
                                        usuarioId = it.idUsuario,
                                        nombreCompleto = it.nombreCompleto,
                                        promedioCalificacionConductor = it.promedioCalificacionConductor,
                                        totalEvaluacionesConductor = it.totalEvaluacionesConductor
                                    )
                                }
                        )
                        is Resultado.ErrorRed -> res
                        is Resultado.ErrorNegocio -> res
                        is Resultado.OperacionPendiente -> res
                        is Resultado.ResultadoIncierto -> res
                    }
                }
                else -> Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar conductores.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar conductores.")
        }
    }

    suspend fun buscarPasajeros(
        campo: String,
        texto: String,
        pagina: Int = 0,
        tamano: Int = 20
    ): Resultado<BusquedaPasajeroResponse> {
        return try {
            val response = apiService.buscarPasajeros(
                BusquedaPasajeroRequest(
                    campo = campo.uppercase(),
                    texto = texto.trim(),
                    pagina = pagina,
                    tamano = tamano
                )
            )
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al buscar pasajeros.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al buscar pasajeros.")
        }
    }

    suspend fun crearPasajero(
        request: CrearPasajeroRequest,
        idempotencyKey: String? = null
    ): Resultado<PasajeroDto> {
        val intentKey = "pasajero:crear:${request.hashCode()}"
        val clave = idempotencyKey ?: keyStore.getOrCreate(intentKey)
        return try {
            val response = apiService.crearPasajero(clave, request)
            when {
                response.isSuccessful && response.body() != null -> {
                    keyStore.clear(intentKey)
                    Resultado.Exito(response.body()!!)
                }
                response.code() in setOf(502, 503, 504) -> consultarOperacionPasajero(clave, intentKey)
                else -> {
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacionPasajero(clave, intentKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al crear pasajero.")
        }
    }

    private suspend fun consultarOperacionPasajero(
        clave: String,
        intentKey: String
    ): Resultado<PasajeroDto> {
        return try {
            val resp = apiService.consultarOperacionPasajero(clave)
            if (!resp.isSuccessful || resp.body() == null) {
                if (resp.code() == 401) {
                    return Resultado.ErrorNegocio(401, ApiErrorParser.parse(resp))
                }
                return Resultado.ResultadoIncierto(
                    clave,
                    "No se pudo confirmar el alta del pasajero. Reintenta con la misma clave."
                )
            }
            val op = resp.body()!!
            when (op.estado?.uppercase()) {
                "COMPLETADA" -> {
                    val code = op.codigo ?: 201
                    keyStore.clear(intentKey)
                    if (code in 200..299 && op.resultado != null && !op.resultado.isJsonNull) {
                        val dto = gson.fromJson(op.resultado, PasajeroDto::class.java)
                        Resultado.Exito(dto)
                    } else {
                        Resultado.ErrorNegocio(code, ApiErrorParser.parseJsonElement(code, op.resultado))
                    }
                }
                "PENDIENTE" -> Resultado.OperacionPendiente(
                    clave,
                    "El alta de pasajero sigue pendiente de confirmación en el servidor."
                )
                else -> Resultado.ResultadoIncierto(
                    clave,
                    "Resultado incierto (NO_DISPONIBLE): no asumas que el alta falló; verifica o reintenta con la misma clave."
                )
            }
        } catch (_: IOException) {
            Resultado.ResultadoIncierto(
                clave,
                "Sin conexión al verificar el alta de pasajero. Se conservó la clave para reintentar."
            )
        } catch (_: Exception) {
            Resultado.ResultadoIncierto(
                clave,
                "No se pudo interpretar el estado del alta de pasajero."
            )
        }
    }
}
