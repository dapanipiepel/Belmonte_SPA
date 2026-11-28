package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import java.io.IOException
import java.util.UUID

class ViajeRepository(
    private val viajeDao: ViajeDao,
    private val apiService: ApiService? = null
) {

    // --- MÉTODOS LOCALES ROOM ---

    suspend fun obtenerViajesLocales(): List<Viaje> {
        return viajeDao.obtenerViajes()
    }

    suspend fun obtenerViajesLocalesPorEstado(estado: EstadoViaje): List<Viaje> {
        return viajeDao.obtenerViajesPorEstado(estado)
    }

    suspend fun obtenerViajeLocalPorId(id: Long): Viaje? {
        return viajeDao.obtenerViajePorId(id)
    }

    suspend fun guardarViajeLocal(viaje: Viaje): Long {
        return viajeDao.insertarViaje(viaje)
    }

    // --- MÉTODOS REMOTOS CON CACHÉ ---

    suspend fun obtenerTrasladosRemotos(): Resultado<List<TrasladoResponse>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTraslados()
            if (response.isSuccessful) {
                val lista = response.body() ?: emptyList()
                // Cachear en Room para lectura offline del conductor
                val viajesEntity = lista.map { it.aViaje() }
                viajeDao.sincronizarViajes(viajesEntity)
                Resultado.Exito(lista)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al obtener traslados")
            }
        } catch (e: IOException) {
            // En caso de fallo de red, retornamos los datos locales de Room si existen
            val locales = viajeDao.obtenerViajes()
            if (locales.isNotEmpty()) {
                Resultado.ErrorRed("Sin conexión. Mostrando datos offline en caché.")
            } else {
                Resultado.ErrorRed("Sin conexión a internet: ${e.localizedMessage}")
            }
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error desconocido")
        }
    }

    suspend fun obtenerTrasladosPendientes(): Resultado<List<TrasladoResponse>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTrasladosPendientes()
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al obtener pendientes")
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("Sin conexión a internet")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error desconocido")
        }
    }

    suspend fun obtenerHistorial(trasladoId: Long): Resultado<List<HistorialTrasladoDto>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerHistorialTraslado(trasladoId)
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al obtener historial")
            }
        } catch (e: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para ver historial")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    // --- MUTACIONES CON IDEMPOTENCY KEY Y VERIFICACIÓN ---

    suspend fun crearTraslado(
        request: CrearTrasladoRequest,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.crearTraslado(idempotencyKey, request)
            if (response.isSuccessful && response.body() != null) {
                val nuevo = response.body()!!
                viajeDao.insertarViaje(nuevo.aViaje())
                Resultado.Exito(nuevo)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al crear traslado")
            }
        } catch (e: IOException) {
            consultarOperacion("creacion", idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun asignarTraslado(
        trasladoId: Long,
        conductorId: Long,
        vehiculoId: Long? = null,
        motivo: String? = null,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val request = AsignarTrasladoRequest(conductorId, vehiculoId, motivo)
            val response = api.asignarTraslado(trasladoId, idempotencyKey, request)
            if (response.isSuccessful && response.body() != null) {
                val asignado = response.body()!!
                viajeDao.insertarViaje(asignado.aViaje())
                Resultado.Exito(asignado)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al asignar traslado")
            }
        } catch (e: IOException) {
            consultarOperacion("asignacion", idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun editarRuta(
        trasladoId: Long,
        request: EditarTrasladoRequest,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.editarRutaTraslado(trasladoId, idempotencyKey, request)
            if (response.isSuccessful && response.body() != null) {
                val editado = response.body()!!
                viajeDao.insertarViaje(editado.aViaje())
                Resultado.Exito(editado)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al editar ruta")
            }
        } catch (e: IOException) {
            consultarOperacion("edicion", idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun cambiarEstado(
        trasladoId: Long,
        nuevoEstado: String,
        motivo: String? = null,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible. Conexión requerida.")
        return try {
            val request = CambiarEstadoTrasladoRequest(nuevoEstado, motivo)
            val response = api.cambiarEstadoTraslado(trasladoId, idempotencyKey, request)
            if (response.isSuccessful && response.body() != null) {
                val actualizado = response.body()!!
                viajeDao.insertarViaje(actualizado.aViaje())
                Resultado.Exito(actualizado)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al cambiar estado")
            }
        } catch (e: IOException) {
            consultarOperacion("estado", idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun cancelarTraslado(
        trasladoId: Long,
        motivo: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible. Conexión requerida.")
        return try {
            val request = CancelarTrasladoRequest(motivo)
            val response = api.cancelarTraslado(trasladoId, idempotencyKey, request)
            if (response.isSuccessful && response.body() != null) {
                val cancelado = response.body()!!
                viajeDao.insertarViaje(cancelado.aViaje())
                Resultado.Exito(cancelado)
            } else {
                Resultado.ErrorNegocio(response.code(), response.message() ?: "Error al cancelar traslado")
            }
        } catch (e: IOException) {
            consultarOperacion("cancelacion", idempotencyKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    private suspend fun consultarOperacion(tipo: String, clave: String): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Sin conexión")
        return try {
            val response = api.consultarOperacionTraslado(tipo, clave)
            if (response.isSuccessful && response.body() != null) {
                val op = response.body()!!
                if (op.estado == "COMPLETADA") {
                    Resultado.PendienteConfirmacion
                } else {
                    Resultado.ErrorRed("Operación no realizada en servidor. Reintente con conexión.")
                }
            } else {
                Resultado.ErrorRed("Respuesta de red fallida al verificar operación")
            }
        } catch (e: Exception) {
            Resultado.ErrorRed("No se pudo verificar la operación idempotente por falta de conexión")
        }
    }
}

fun TrasladoResponse.aViaje(): Viaje {
    val fechaHoraPartes = fechaHoraViaje.split("T", " ")
    val fechaStr = fechaHoraPartes.getOrNull(0) ?: fechaHoraViaje
    val horaStr = fechaHoraPartes.getOrNull(1)?.take(5) ?: ""
    val estadoParsed = try {
        EstadoViaje.valueOf(estado)
    } catch (e: Exception) {
        EstadoViaje.PENDIENTE
    }

    return Viaje(
        id = id,
        pasajero = pasajero,
        fecha = fechaStr,
        hora = horaStr,
        origen = origen.direccion,
        latitudOrigen = origen.latitud,
        longitudOrigen = origen.longitud,
        destino = destino.direccion,
        latitudDestino = destino.latitud,
        longitudDestino = destino.longitud,
        numeroVuelo = numeroVuelo,
        estado = estadoParsed,
        conductor = conductorNombre,
        conductorId = conductorId,
        vehiculoId = vehiculoId
    )
}
