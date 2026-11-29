package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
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
import com.google.gson.Gson
import retrofit2.Response
import java.io.IOException

class ViajeRepository(
    private val viajeDao: ViajeDao,
    private val apiService: ApiService? = null,
    private val keyStore: IdempotencyKeyStore = IdempotencyKeyStore(),
    private val gson: Gson = Gson()
) {

    // --- MÉTODOS LOCALES ROOM (CACHÉ DE LECTURA) ---

    suspend fun obtenerViajesLocales(): List<Viaje> = viajeDao.obtenerViajes()

    suspend fun obtenerViajesLocalesPorEstado(estado: EstadoViaje): List<Viaje> =
        viajeDao.obtenerViajesPorEstado(estado)

    suspend fun obtenerViajeLocalPorId(id: Long): Viaje? = viajeDao.obtenerViajePorId(id)

    suspend fun guardarViajeLocal(viaje: Viaje): Long = viajeDao.insertarViaje(viaje)

    suspend fun limpiarCacheLocal() {
        viajeDao.eliminarTodosViajes()
        keyStore.clearAll()
    }

    // --- CONSULTAS REMOTAS ---

    suspend fun obtenerTrasladosRemotos(): Resultado<List<TrasladoResponse>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTraslados()
            if (response.isSuccessful) {
                val lista = response.body() ?: emptyList()
                viajeDao.sincronizarViajes(lista.map { it.aViaje() })
                Resultado.Exito(lista)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            val locales = viajeDao.obtenerViajes()
            if (locales.isNotEmpty()) {
                Resultado.ErrorRed("Sin conexión. Mostrando datos offline en caché.")
            } else {
                Resultado.ErrorRed("Sin conexión a internet.")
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
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error desconocido")
        }
    }

    suspend fun obtenerTrasladoPorId(trasladoId: Long): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTrasladoPorId(trasladoId)
            if (response.isSuccessful && response.body() != null) {
                val traslado = response.body()!!
                viajeDao.insertarViaje(traslado.aViaje())
                Resultado.Exito(traslado)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para consultar el traslado.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    suspend fun obtenerHistorial(trasladoId: Long): Resultado<List<HistorialTrasladoDto>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerHistorialTraslado(trasladoId)
            if (response.isSuccessful) {
                Resultado.Exito(response.body() ?: emptyList())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para ver historial.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    // --- MUTACIONES CON IDEMPOTENCY KEY PERSISTIDA POR INTENCIÓN ---

    suspend fun crearTraslado(
        request: CrearTrasladoRequest,
        idempotencyKey: String? = null
    ): Resultado<TrasladoResponse> {
        val intentKey = "traslado:creacion:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "creacion",
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { api, clave -> api.crearTraslado(clave, request) }
    }

    suspend fun asignarTraslado(
        trasladoId: Long,
        conductorId: Long,
        vehiculoId: Long,
        motivo: String? = null,
        idempotencyKey: String? = null
    ): Resultado<TrasladoResponse> {
        val request = AsignarTrasladoRequest(conductorId, vehiculoId, motivo)
        val intentKey = "traslado:asignacion:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "asignacion",
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { api, clave -> api.asignarTraslado(trasladoId, clave, request) }
    }

    suspend fun editarRuta(
        trasladoId: Long,
        request: EditarTrasladoRequest,
        idempotencyKey: String? = null
    ): Resultado<TrasladoResponse> {
        val intentKey = "traslado:edicion:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "edicion",
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { api, clave -> api.editarRutaTraslado(trasladoId, clave, request) }
    }

    suspend fun cambiarEstado(
        trasladoId: Long,
        nuevoEstado: String,
        motivo: String? = null,
        idempotencyKey: String? = null
    ): Resultado<TrasladoResponse> {
        val request = CambiarEstadoTrasladoRequest(nuevoEstado, motivo)
        val intentKey = "traslado:estado:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "estado",
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { api, clave -> api.cambiarEstadoTraslado(trasladoId, clave, request) }
    }

    suspend fun cancelarTraslado(
        trasladoId: Long,
        motivo: String,
        idempotencyKey: String? = null
    ): Resultado<TrasladoResponse> {
        val request = CancelarTrasladoRequest(motivo)
        val intentKey = "traslado:cancelacion:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "cancelacion",
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { api, clave -> api.cancelarTraslado(trasladoId, clave, request) }
    }

    private suspend fun ejecutarMutacionIdempotente(
        tipoOperacion: String,
        intentKey: String,
        explicitKey: String?,
        call: suspend (ApiService, String) -> Response<TrasladoResponse>
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible. Conexión requerida.")
        val clave = explicitKey ?: keyStore.getOrCreate(intentKey)
        return try {
            val response = call(api, clave)
            when {
                response.isSuccessful && response.body() != null -> {
                    val traslado = response.body()!!
                    viajeDao.insertarViaje(traslado.aViaje())
                    keyStore.clear(intentKey)
                    Resultado.Exito(traslado)
                }
                response.code() == 503 -> {
                    consultarOperacion(api, tipoOperacion, clave, intentKey)
                }
                else -> {
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacion(api, tipoOperacion, clave, intentKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    private suspend fun consultarOperacion(
        api: ApiService,
        tipo: String,
        clave: String,
        intentKey: String
    ): Resultado<TrasladoResponse> {
        return try {
            val response = api.consultarOperacionTraslado(tipo, clave)
            if (!response.isSuccessful || response.body() == null) {
                if (response.code() == 401) {
                    return Resultado.ErrorNegocio(401, ApiErrorParser.parse(response))
                }
                return Resultado.ResultadoIncierto(
                    clave,
                    "No se pudo verificar el resultado de la operación ($tipo). Se conservó la clave para reintentar."
                )
            }

            val op = response.body()!!
            when (op.estado?.uppercase()) {
                "COMPLETADA" -> {
                    val code = op.codigo ?: 200
                    keyStore.clear(intentKey)
                    if (code in 200..299 && op.resultado != null && !op.resultado.isJsonNull) {
                        val traslado = gson.fromJson(op.resultado, TrasladoResponse::class.java)
                        viajeDao.insertarViaje(traslado.aViaje())
                        Resultado.Exito(traslado)
                    } else {
                        Resultado.ErrorNegocio(code, ApiErrorParser.parseJsonElement(code, op.resultado))
                    }
                }
                "PENDIENTE" -> Resultado.OperacionPendiente(
                    clave,
                    "La operación sigue en proceso en el servidor. Puedes consultar o reintentar con la misma clave."
                )
                else -> Resultado.ResultadoIncierto(
                    clave,
                    "Estado NO_DISPONIBLE: no demuestra que la operación haya fallado. Verifica antes de crear otra o reintenta con la misma clave."
                )
            }
        } catch (_: IOException) {
            Resultado.ResultadoIncierto(
                clave,
                "Sin conexión al verificar la operación idempotente. Se conservó la clave para reintentar."
            )
        } catch (_: Exception) {
            Resultado.ResultadoIncierto(
                clave,
                "No se pudo interpretar la respuesta de verificación idempotente."
            )
        }
    }
}

fun TrasladoResponse.aViaje(): Viaje {
    val fechaHoraRaw = fechaHoraViaje.orEmpty()
    val fechaHoraPartes = fechaHoraRaw.split("T", " ")
    val fechaStr = fechaHoraPartes.getOrNull(0) ?: fechaHoraRaw
    val horaStr = fechaHoraPartes.getOrNull(1)?.take(5) ?: ""
    val estadoParsed = try {
        EstadoViaje.valueOf(estadoSeguro)
    } catch (_: Exception) {
        EstadoViaje.PENDIENTE
    }

    return Viaje(
        id = id,
        pasajero = resumenPasajeros,
        fecha = fechaStr,
        hora = horaStr,
        origen = origen?.direccionSegura ?: "Origen sin dirección",
        latitudOrigen = origen?.latitud,
        longitudOrigen = origen?.longitud,
        destino = destino?.direccionSegura ?: "Destino sin dirección",
        latitudDestino = destino?.latitud,
        longitudDestino = destino?.longitud,
        numeroVuelo = numeroVuelo,
        estado = estadoParsed,
        conductor = conductorId?.let { "Conductor #$it" },
        cantidadPasajeros = pasajerosSeguros.size.coerceAtLeast(1),
        conductorId = conductorId,
        vehiculoId = vehiculoId
    )
}
