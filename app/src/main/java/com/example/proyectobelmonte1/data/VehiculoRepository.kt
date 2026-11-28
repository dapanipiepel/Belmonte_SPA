package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearVehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoDto
import java.io.IOException
import java.util.UUID

class VehiculoRepository(
    private val apiService: ApiService
) {

    suspend fun obtenerVehiculos(soloActivos: Boolean? = null): Resultado<List<VehiculoDto>> {
        return try {
            val response = apiService.obtenerVehiculos(soloActivos)
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al obtener vehículos")
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("Sin conexión a internet: ${e.localizedMessage}")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error desconocido")
        }
    }

    suspend fun crearVehiculo(request: CrearVehiculoRequest): Resultado<VehiculoDto> {
        return try {
            val response = apiService.crearVehiculo(request)
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al crear vehículo")
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("Error de red al crear vehículo")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun cambiarEstadoVehiculo(
        vehiculoId: Long,
        activo: Boolean,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<VehiculoDto> {
        return try {
            val response = apiService.cambiarEstadoVehiculo(
                id = vehiculoId,
                idempotencyKey = idempotencyKey,
                request = CambiarEstadoRequest(activo = activo)
            )
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al cambiar estado")
            }
        } catch (e: IOException) {
            consultarOperacionEstadoVehiculo(idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    private suspend fun consultarOperacionEstadoVehiculo(clave: String): Resultado<VehiculoDto> {
        return try {
            val response = apiService.consultarEstadoOperacionVehiculo(clave)
            if (response.isSuccessful && response.body() != null) {
                val op = response.body()!!
                if (op.estado == "COMPLETADA") {
                    Resultado.PendienteConfirmacion
                } else {
                    Resultado.ErrorRed("Operación no completada en el servidor (estado: ${op.estado})")
                }
            } else {
                Resultado.ErrorRed("No se pudo verificar la operación idempotente")
            }
        } catch (e: Exception) {
            Resultado.ErrorRed("Fallo de red al verificar idempotencia")
        }
    }

    suspend fun obtenerTipos(): Resultado<List<TipoVehiculoDto>> {
        return try {
            val resp = apiService.obtenerTiposVehiculo()
            if (resp.isSuccessful) Resultado.Exito(resp.body() ?: emptyList())
            else Resultado.ErrorNegocio(resp.code(), resp.message())
        } catch (e: Exception) {
            Resultado.ErrorRed(e.localizedMessage ?: "Error de red")
        }
    }

    suspend fun obtenerMarcas(): Resultado<List<MarcaVehiculoDto>> {
        return try {
            val resp = apiService.obtenerMarcasVehiculo()
            if (resp.isSuccessful) Resultado.Exito(resp.body() ?: emptyList())
            else Resultado.ErrorNegocio(resp.code(), resp.message())
        } catch (e: Exception) {
            Resultado.ErrorRed(e.localizedMessage ?: "Error de red")
        }
    }

    suspend fun obtenerModelos(marcaId: Long? = null): Resultado<List<ModeloVehiculoDto>> {
        return try {
            val resp = apiService.obtenerModelosVehiculo(marcaId)
            if (resp.isSuccessful) Resultado.Exito(resp.body() ?: emptyList())
            else Resultado.ErrorNegocio(resp.code(), resp.message())
        } catch (e: Exception) {
            Resultado.ErrorRed(e.localizedMessage ?: "Error de red")
        }
    }
}
