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
import com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.EvaluarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.google.gson.Gson
import retrofit2.Response
import java.io.IOException
import java.math.BigDecimal

class ViajeRepository(
    private val viajeDao: ViajeDao,
    private val apiService: ApiService? = null,
    private val keyStore: IdempotencyKeyStore = IdempotencyKeyStore(),
    private val gson: Gson = Gson(),
    private val ownerUserIdProvider: () -> Long = { 0L }
) {

    // --- MÉTODOS LOCALES ROOM (CACHÉ DE LECTURA AISLADA POR USUARIO) ---

    suspend fun obtenerViajesLocales(ownerUserId: Long = ownerUserIdProvider()): List<Viaje> {
        if (ownerUserId <= 0L) return emptyList()
        return viajeDao.obtenerViajes(ownerUserId)
    }

    suspend fun obtenerViajesLocalesPorEstado(
        estado: EstadoViaje,
        ownerUserId: Long = ownerUserIdProvider()
    ): List<Viaje> {
        if (ownerUserId <= 0L) return emptyList()
        return viajeDao.obtenerViajesPorEstado(ownerUserId, estado)
    }

    suspend fun obtenerViajeLocalPorId(
        id: Long,
        ownerUserId: Long = ownerUserIdProvider()
    ): Viaje? {
        if (ownerUserId <= 0L) return null
        return viajeDao.obtenerViajePorId(ownerUserId, id)
    }

    suspend fun guardarViajeLocal(
        viaje: Viaje,
        ownerUserId: Long = ownerUserIdProvider()
    ): Long {
        val targetOwner = if (viaje.ownerUserId > 0L) viaje.ownerUserId else ownerUserId
        if (targetOwner <= 0L) return -1L
        return viajeDao.insertarViaje(viaje.copy(ownerUserId = targetOwner))
    }

    suspend fun actualizarEstimacionRutaLocal(
        trasladoId: Long,
        estimacion: EstimacionRuta,
        ownerUserId: Long = ownerUserIdProvider()
    ) {
        if (ownerUserId <= 0L || trasladoId <= 0L) return
        val existente = viajeDao.obtenerViajePorId(ownerUserId, trasladoId) ?: return
        viajeDao.insertarViaje(
            existente.copy(
                latitudOrigen = existente.latitudOrigen ?: estimacion.origenCoords?.latitud,
                longitudOrigen = existente.longitudOrigen ?: estimacion.origenCoords?.longitud,
                latitudDestino = existente.latitudDestino ?: estimacion.destinoCoords?.latitud,
                longitudDestino = existente.longitudDestino ?: estimacion.destinoCoords?.longitud,
                distanciaKm = estimacion.distanciaKm,
                duracionEstimadaMinutos = estimacion.duracionMinutos,
                montoCalculado = estimacion.montoCalculado.toDouble(),
                fuenteRuta = estimacion.fuente.codigo
            )
        )
    }

    suspend fun limpiarCacheUsuario(ownerUserId: Long = ownerUserIdProvider()) {
        if (ownerUserId <= 0L) return
        viajeDao.eliminarViajesDeUsuario(ownerUserId)
    }

    suspend fun limpiarCacheLocal() {
        viajeDao.eliminarTodosViajes()
        keyStore.clearAll()
    }

    suspend fun sincronizarResumenPagoYEvaluacionLocal(
        traslado: TrasladoResponse,
        ownerUserId: Long = ownerUserIdProvider()
    ) {
        if (ownerUserId <= 0L || traslado.id <= 0L) return
        val existente = viajeDao.obtenerViajePorId(ownerUserId, traslado.id) ?: return
        val pagoActual = traslado.estadoPagoNormalizado
        val evaluadoActual = traslado.estaEvaluado
        val necesitaPago = pagoActual != null && (
            existente.estadoPago != pagoActual ||
                (pagoActual == "APROBADO" && existente.numeroBoleta.isNullOrBlank() && !traslado.numeroBoletaEfectivo.isNullOrBlank())
            )
        val necesitaEval = evaluadoActual && (
            !existente.evaluado ||
                (existente.calificacion == null && traslado.calificacionEfectiva != null)
            )
        if (!necesitaPago && !necesitaEval) return

        viajeDao.insertarViaje(
            existente.copy(
                estadoPago = pagoActual ?: existente.estadoPago,
                numeroBoleta = when {
                    pagoActual == "APROBADO" -> traslado.numeroBoletaEfectivo ?: existente.numeroBoleta
                    pagoActual == "RECHAZADO" -> null
                    else -> existente.numeroBoleta
                },
                fechaPago = traslado.fechaPagoEfectiva ?: existente.fechaPago,
                montoPago = traslado.montoPagoEfectivo?.toDouble() ?: existente.montoPago,
                metodoPago = traslado.metodoPagoEfectivo ?: existente.metodoPago,
                evaluado = existente.evaluado || evaluadoActual,
                calificacion = traslado.calificacionEfectiva ?: existente.calificacion,
                comentarioEvaluacion = traslado.comentarioEvaluacionEfectivo ?: existente.comentarioEvaluacion,
                fechaEvaluacion = traslado.fechaEvaluacionEfectiva ?: existente.fechaEvaluacion,
                promedioCalificacionConductor = traslado.promedioCalificacionConductor
                    ?: existente.promedioCalificacionConductor,
                totalEvaluacionesConductor = traslado.totalEvaluacionesConductor
                    ?: existente.totalEvaluacionesConductor
            )
        )
    }

    private fun mergearRespaldoConfirmado(
        remoto: TrasladoResponse,
        local: Viaje?
    ): TrasladoResponse {
        if (local == null) return remoto
        var resultado = remoto
        val estadoPagoLocal = local.estadoPago?.trim()?.uppercase()?.ifBlank { null }
        if (resultado.estadoPagoNormalizado == null && estadoPagoLocal == "APROBADO") {
            resultado = resultado.copy(
                estadoPago = "APROBADO",
                numeroBoleta = resultado.numeroBoletaEfectivo ?: local.numeroBoleta,
                fechaPago = resultado.fechaPagoEfectiva ?: local.fechaPago,
                montoPago = resultado.montoPagoEfectivo ?: local.montoPago?.let { BigDecimal.valueOf(it) },
                metodoPago = resultado.metodoPagoEfectivo ?: local.metodoPago
            )
        }
        if (!resultado.estaEvaluado && (local.evaluado || local.calificacion != null)) {
            resultado = resultado.copy(
                evaluado = true,
                calificacion = resultado.calificacionEfectiva ?: local.calificacion,
                comentarioEvaluacion = resultado.comentarioEvaluacionEfectivo ?: local.comentarioEvaluacion,
                fechaEvaluacion = resultado.fechaEvaluacionEfectiva ?: local.fechaEvaluacion,
                promedioCalificacionConductor = resultado.promedioCalificacionConductor
                    ?: local.promedioCalificacionConductor,
                totalEvaluacionesConductor = resultado.totalEvaluacionesConductor
                    ?: local.totalEvaluacionesConductor
            )
        }
        return resultado
    }

    // --- CONSULTAS REMOTAS ---

    suspend fun obtenerTrasladosRemotos(
        ownerUserId: Long = ownerUserIdProvider()
    ): Resultado<List<TrasladoResponse>> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTraslados()
            if (response.isSuccessful) {
                val lista = response.body() ?: emptyList()
                val listaCombinada = if (ownerUserId > 0L) {
                    if (lista.isEmpty()) {
                        limpiarCacheUsuario(ownerUserId)
                        emptyList()
                    } else {
                        val existentesPorId = viajeDao.obtenerViajes(ownerUserId).associateBy { it.id }
                        val combinados = lista.map { mergearRespaldoConfirmado(it, existentesPorId[it.id]) }
                        viajeDao.sincronizarViajes(ownerUserId, combinados.map { it.aViaje(ownerUserId) })
                        combinados
                    }
                } else {
                    lista
                }
                Resultado.Exito(listaCombinada)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            val locales = if (ownerUserId > 0L) viajeDao.obtenerViajes(ownerUserId) else emptyList()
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

    suspend fun obtenerTrasladoPorId(
        trasladoId: Long,
        ownerUserId: Long = ownerUserIdProvider()
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible")
        return try {
            val response = api.obtenerTrasladoPorId(trasladoId)
            if (response.isSuccessful && response.body() != null) {
                val traslado = response.body()!!
                val combinado = if (ownerUserId > 0L) {
                    val existente = viajeDao.obtenerViajePorId(ownerUserId, trasladoId)
                    val merged = mergearRespaldoConfirmado(traslado, existente)
                    viajeDao.insertarViaje(merged.aViaje(ownerUserId))
                    merged
                } else {
                    traslado
                }
                Resultado.Exito(combinado)
            } else {
                if ((response.code() == 403 || response.code() == 404) && ownerUserId > 0L) {
                    viajeDao.obtenerViajePorId(ownerUserId, trasladoId)?.let { obsoleto ->
                        viajeDao.eliminarViaje(obsoleto)
                    }
                }
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            val local = if (ownerUserId > 0L) viajeDao.obtenerViajePorId(ownerUserId, trasladoId) else null
            if (local != null) {
                Resultado.ErrorRed("Sin conexión. Mostrando detalle guardado en caché.")
            } else {
                Resultado.ErrorRed("Sin conexión a internet para consultar el traslado.")
            }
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
        idempotencyKey: String? = null,
        distanciaKm: Double? = null,
        duracionEstimadaMinutos: Int? = null,
        montoEstimado: BigDecimal? = null
    ): Resultado<TrasladoResponse> {
        val request = AsignarTrasladoRequest(
            conductorId = conductorId,
            vehiculoId = vehiculoId,
            motivo = motivo,
            distanciaKm = distanciaKm,
            duracionEstimadaMinutos = duracionEstimadaMinutos,
            montoEstimado = montoEstimado
        )
        val intentKey = "traslado:asignacion:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "asignacion",
            intentKey = intentKey,
            explicitKey = idempotencyKey,
            trasladoId = trasladoId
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
            explicitKey = idempotencyKey,
            trasladoId = trasladoId
        ) { api, clave -> api.editarRutaTraslado(trasladoId, clave, request) }
    }

    suspend fun cambiarEstado(
        trasladoId: Long,
        nuevoEstado: String,
        motivo: String? = null,
        idempotencyKey: String? = null,
        distanciaKm: Double? = null,
        duracionEstimadaMinutos: Int? = null,
        montoEstimado: BigDecimal? = null
    ): Resultado<TrasladoResponse> {
        val request = CambiarEstadoTrasladoRequest(
            estado = nuevoEstado,
            motivo = motivo,
            distanciaKm = distanciaKm,
            duracionEstimadaMinutos = duracionEstimadaMinutos,
            montoEstimado = montoEstimado
        )
        val intentKey = "traslado:estado:$trasladoId:${request.hashCode()}"
        return ejecutarMutacionIdempotente(
            tipoOperacion = "estado",
            intentKey = intentKey,
            explicitKey = idempotencyKey,
            trasladoId = trasladoId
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
            explicitKey = idempotencyKey,
            trasladoId = trasladoId
        ) { api, clave -> api.cancelarTraslado(trasladoId, clave, request) }
    }

    /**
     * Registra la calificación del servicio y del conductor en un traslado FINALIZADO (CU-14).
     * Endpoint: POST /api/traslados/{id}/evaluar (Cache-Control: no-store)
     */
    suspend fun evaluarTraslado(
        trasladoId: Long,
        calificacion: Int,
        comentario: String? = null,
        ownerUserId: Long = ownerUserIdProvider()
    ): Resultado<EvaluacionTrasladoResponse> {
        if (trasladoId <= 0L) {
            return Resultado.ErrorNegocio(400, "Identificador de traslado inválido.")
        }
        if (calificacion !in 1..5) {
            return Resultado.ErrorNegocio(400, "La calificación debe estar entre 1 y 5 estrellas.")
        }
        val comentarioLimpio = comentario?.trim()?.ifBlank { null }
        if (comentarioLimpio != null && comentarioLimpio.length > MAX_COMENTARIO_EVALUACION_LENGTH) {
            return Resultado.ErrorNegocio(
                400,
                "El comentario no puede superar los $MAX_COMENTARIO_EVALUACION_LENGTH caracteres."
            )
        }
        val api = apiService ?: return Resultado.ErrorRed(
            "Servicio no disponible. Se requiere conexión a internet para evaluar el traslado."
        )

        return try {
            val response = api.evaluarTraslado(
                id = trasladoId,
                request = EvaluarTrasladoRequest(
                    calificacion = calificacion,
                    comentario = comentarioLimpio
                )
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                if (ownerUserId > 0L) {
                    val local = viajeDao.obtenerViajePorId(ownerUserId, trasladoId)
                    if (local != null) {
                        viajeDao.insertarViaje(
                            local.copy(
                                evaluado = true,
                                calificacion = body.calificacion,
                                comentarioEvaluacion = body.comentario,
                                fechaEvaluacion = body.fechaCreacion,
                                promedioCalificacionConductor = body.promedioCalificacionConductor
                                    ?: local.promedioCalificacionConductor,
                                totalEvaluacionesConductor = body.totalEvaluacionesConductor
                                    ?: local.totalEvaluacionesConductor
                            )
                        )
                    }
                    val conductorIdObjetivo = body.conductorId ?: local?.conductorId
                    if (conductorIdObjetivo != null &&
                        (body.promedioCalificacionConductor != null || body.totalEvaluacionesConductor != null)
                    ) {
                        viajeDao.actualizarReputacionConductor(
                            ownerUserId = ownerUserId,
                            conductorId = conductorIdObjetivo,
                            promedio = body.promedioCalificacionConductor,
                            total = body.totalEvaluacionesConductor
                        )
                    }
                }
                Resultado.Exito(body)
            } else {
                if (response.code() == 404 && ownerUserId > 0L) {
                    viajeDao.obtenerViajePorId(ownerUserId, trasladoId)?.let { obsoleto ->
                        viajeDao.eliminarViaje(obsoleto)
                    }
                }
                val parsed = ApiErrorParser.parse(response)
                Resultado.ErrorNegocio(
                    response.code(),
                    mapearErrorEvaluacion(response.code(), parsed, trasladoId)
                )
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión a internet para enviar la calificación.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al enviar la evaluación.")
        }
    }

    private fun mapearErrorEvaluacion(code: Int, parsed: String, trasladoId: Long): String {
        val fallback = ApiErrorParser.fallbackMessage(code)
        val esFallback = parsed.isBlank() || parsed == fallback
        return when (code) {
            400 -> if (esFallback) {
                "La calificación debe ser entre 1 y 5 estrellas y el comentario máximo $MAX_COMENTARIO_EVALUACION_LENGTH caracteres."
            } else {
                parsed
            }
            403 -> if (esFallback) {
                "No tienes permisos para evaluar el traslado #$trasladoId."
            } else {
                parsed
            }
            404 -> if (esFallback) {
                "El traslado #$trasladoId no existe o ya no está disponible."
            } else {
                parsed
            }
            409 -> if (esFallback) {
                "El traslado #$trasladoId ya fue evaluado previamente o no se encuentra en estado FINALIZADO."
            } else {
                parsed
            }
            else -> parsed.ifBlank { fallback }
        }
    }

    companion object {
        const val MAX_COMENTARIO_EVALUACION_LENGTH = 255
    }

    private suspend fun ejecutarMutacionIdempotente(
        tipoOperacion: String,
        intentKey: String,
        explicitKey: String?,
        trasladoId: Long? = null,
        call: suspend (ApiService, String) -> Response<TrasladoResponse>
    ): Resultado<TrasladoResponse> {
        val api = apiService ?: return Resultado.ErrorRed("Servicio no disponible. Conexión requerida.")
        val clave = explicitKey ?: keyStore.getOrCreate(intentKey)
        val ownerUserId = ownerUserIdProvider()
        return try {
            val response = call(api, clave)
            when {
                response.isSuccessful && response.body() != null -> {
                    val traslado = response.body()!!
                    if (ownerUserId > 0L) {
                        viajeDao.insertarViaje(traslado.aViaje(ownerUserId))
                    }
                    keyStore.clear(intentKey)
                    Resultado.Exito(traslado)
                }
                response.code() in setOf(502, 503, 504) -> {
                    consultarOperacion(api, tipoOperacion, clave, intentKey, ownerUserId)
                }
                else -> {
                    if (response.code() == 404 && trasladoId != null && ownerUserId > 0L) {
                        viajeDao.obtenerViajePorId(ownerUserId, trasladoId)?.let { obsoleto ->
                            viajeDao.eliminarViaje(obsoleto)
                        }
                    }
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacion(api, tipoOperacion, clave, intentKey, ownerUserId)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado")
        }
    }

    private suspend fun consultarOperacion(
        api: ApiService,
        tipo: String,
        clave: String,
        intentKey: String,
        ownerUserId: Long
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
                        if (ownerUserId > 0L) {
                            viajeDao.insertarViaje(traslado.aViaje(ownerUserId))
                        }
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

fun TrasladoResponse.aViaje(ownerUserId: Long = 0L): Viaje {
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
        ownerUserId = ownerUserId,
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
        vehiculoId = vehiculoId,
        distanciaKm = distanciaKm,
        duracionEstimadaMinutos = duracionEstimadaMinutos,
        montoCalculado = montoCalculado?.toDouble(),
        fuenteRuta = fuenteRuta,
        estadoPago = estadoPagoNormalizado,
        numeroBoleta = numeroBoletaEfectivo,
        fechaPago = fechaPagoEfectiva,
        montoPago = montoPagoEfectivo?.toDouble(),
        metodoPago = metodoPagoEfectivo,
        evaluado = estaEvaluado,
        calificacion = calificacionEfectiva,
        comentarioEvaluacion = comentarioEvaluacionEfectivo,
        fechaEvaluacion = fechaEvaluacionEfectiva,
        promedioCalificacionConductor = promedioCalificacionConductor,
        totalEvaluacionesConductor = totalEvaluacionesConductor
    )
}
