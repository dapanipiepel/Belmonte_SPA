package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import java.io.IOException

class VehiculoRepository(
    private val apiService: ApiService,
    private val keyStore: IdempotencyKeyStore = IdempotencyKeyStore(),
    private val gson: Gson = Gson()
) {

    suspend fun obtenerVehiculos(soloActivos: Boolean? = null): Resultado<List<VehiculoResponse>> {
        return try {
            val response = apiService.obtenerVehiculos(soloActivos)
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet al cargar vehículos.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error desconocido")
        }
    }

    suspend fun crearVehiculo(request: VehiculoRequest): Resultado<VehiculoResponse> {
        return try {
            val response = apiService.crearVehiculo(request)
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Error de red al crear vehículo.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun cambiarEstadoVehiculo(
        vehiculoId: Long,
        activo: Boolean,
        idempotencyKey: String? = null
    ): Resultado<VehiculoResponse> {
        val intentKey = "vehiculo:estado:$vehiculoId:$activo"
        val clave = idempotencyKey ?: keyStore.getOrCreate(intentKey)
        return try {
            val response = apiService.cambiarEstadoVehiculo(
                id = vehiculoId,
                idempotencyKey = clave,
                request = CambiarEstadoRequest(activo = activo)
            )
            when {
                response.isSuccessful && response.body() != null -> {
                    keyStore.clear(intentKey)
                    Resultado.Exito(response.body()!!)
                }
                response.code() in setOf(502, 503, 504) -> consultarOperacionEstadoVehiculo(clave, intentKey)
                else -> {
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacionEstadoVehiculo(clave, intentKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    private suspend fun consultarOperacionEstadoVehiculo(
        clave: String,
        intentKey: String
    ): Resultado<VehiculoResponse> {
        return try {
            val response = apiService.consultarEstadoOperacionVehiculo(clave)
            if (!response.isSuccessful || response.body() == null) {
                if (response.code() == 401) {
                    return Resultado.ErrorNegocio(401, ApiErrorParser.parse(response))
                }
                return Resultado.ResultadoIncierto(
                    clave,
                    "No se pudo verificar el cambio de estado del vehículo. Se conservó la clave para reintentar."
                )
            }
            val op = response.body()!!
            when (op.estado?.uppercase()) {
                "COMPLETADA" -> {
                    val code = op.codigo ?: 200
                    keyStore.clear(intentKey)
                    if (code in 200..299 && op.resultado != null && !op.resultado.isJsonNull) {
                        val dto = gson.fromJson(op.resultado, VehiculoResponse::class.java)
                        Resultado.Exito(dto)
                    } else {
                        Resultado.ErrorNegocio(code, ApiErrorParser.parseJsonElement(code, op.resultado))
                    }
                }
                "PENDIENTE" -> Resultado.OperacionPendiente(
                    clave,
                    "El cambio de estado del vehículo sigue pendiente en el servidor."
                )
                else -> Resultado.ResultadoIncierto(
                    clave,
                    "Estado NO_DISPONIBLE al verificar vehículo: no demuestra fracaso. Verifica el listado antes de reintentar."
                )
            }
        } catch (_: IOException) {
            Resultado.ResultadoIncierto(
                clave,
                "Fallo de red al verificar el estado del vehículo. Se conservó la clave para reintentar."
            )
        } catch (_: Exception) {
            Resultado.ResultadoIncierto(
                clave,
                "No se pudo interpretar el estado de la operación del vehículo."
            )
        }
    }

    suspend fun obtenerTipos(): Resultado<List<TipoVehiculoDto>> {
        return try {
            val resp = apiService.obtenerTiposVehiculo()
            if (resp.isSuccessful) Resultado.Exito(resp.body() ?: emptyList())
            else Resultado.ErrorNegocio(resp.code(), ApiErrorParser.parse(resp))
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar tipos de vehículo.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun obtenerMarcas(): Resultado<List<MarcaVehiculoDto>> {
        return try {
            val resp = apiService.obtenerMarcasVehiculo()
            if (resp.isSuccessful) Resultado.Exito(resp.body() ?: emptyList())
            else Resultado.ErrorNegocio(resp.code(), ApiErrorParser.parse(resp))
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar marcas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    /**
     * Obtiene los modelos de vehículos registrados. Permite filtrar opcionalmente por [marcaId]
     * en cliente para mantener sugerencias instantáneas sin peticiones extra por pulsación.
     */
    suspend fun obtenerModelos(marcaId: Long? = null): Resultado<List<ModeloVehiculoDto>> {
        return try {
            val resp = apiService.obtenerModelosVehiculo()
            if (resp.isSuccessful) {
                val todos = resp.body() ?: emptyList()
                val filtrados = if (marcaId != null) todos.filter { it.marcaId == marcaId } else todos
                Resultado.Exito(filtrados)
            } else {
                Resultado.ErrorNegocio(resp.code(), ApiErrorParser.parse(resp))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar modelos.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }
}
