package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.fcm.ParsedFcmNotification
import com.example.proyectobelmonte1.data.local.AvisoNotificacionDao
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.model.AvisoNotificacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Collections

data class ResultadoReconciliacionTraslados(
    val resultadoLista: Resultado<List<TrasladoResponse>>,
    val trasladosActualizados: List<TrasladoResponse> = emptyList(),
    val avisosNuevos: List<AvisoNotificacion> = emptyList(),
    val detallePrioritario: TrasladoResponse? = null,
    val historialPrioritario: List<HistorialTrasladoDto> = emptyList()
)

interface ReconciliacionBaselineStore {
    suspend fun tieneLineaBaseTraslados(ownerUserId: Long): Boolean
    suspend fun marcarLineaBaseTraslados(ownerUserId: Long)
}

class InMemoryBaselineStore : ReconciliacionBaselineStore {
    private val usuarios: MutableSet<Long> = Collections.synchronizedSet(mutableSetOf())
    override suspend fun tieneLineaBaseTraslados(ownerUserId: Long): Boolean = usuarios.contains(ownerUserId)
    override suspend fun marcarLineaBaseTraslados(ownerUserId: Long) {
        if (ownerUserId > 0L) usuarios.add(ownerUserId)
    }
}

/**
 * Repositorio local de bandeja de avisos y motor de reconciliación recuperable de traslados.
 *
 * El backend envía multicast FCM con `notification (title, body)` y `data (trasladoId, estado)`
 * y no expone endpoint REST de bandeja de notificaciones. Por ello este repositorio:
 * 1) Persiste localmente en Room cada aviso FCM recibido (aislado por `ownerUserId` y deduplicado).
 * 2) Al abrir la app, volver a primer plano o recuperar red, consulta las fuentes autoritativas
 *    (`GET /api/traslados`, `GET /api/traslados/{id}`, `GET /api/traslados/{id}/historial`),
 *    detecta cambios de estado (`ASIGNADO`, `EN_CURSO`, `FINALIZADO`, `CANCELADO`) ocurridos
 *    mientras el dispositivo estuvo offline o cerrado y registra avisos reconciliados sin duplicar.
 */
class NotificacionesRepository(
    private val avisoDao: AvisoNotificacionDao,
    private val viajeRepository: ViajeRepository,
    private val baselineStore: ReconciliacionBaselineStore = InMemoryBaselineStore()
) {

    fun observarAvisos(ownerUserId: Long): Flow<List<AvisoNotificacion>> {
        if (ownerUserId <= 0L) return flowOf(emptyList())
        return avisoDao.observarAvisos(ownerUserId)
    }

    fun observarNoLeidos(ownerUserId: Long): Flow<Int> {
        if (ownerUserId <= 0L) return flowOf(0)
        return avisoDao.observarNoLeidos(ownerUserId)
    }

    suspend fun obtenerAvisos(ownerUserId: Long): List<AvisoNotificacion> {
        if (ownerUserId <= 0L) return emptyList()
        return avisoDao.obtenerAvisos(ownerUserId)
    }

    /**
     * Registra un aviso recibido por FCM (o al abrir una notificación desde la bandeja del sistema).
     * Devuelve `true` si se insertó un aviso nuevo o `false` si ya existía (deduplicado).
     */
    suspend fun registrarAvisoFcm(
        ownerUserId: Long,
        parsed: ParsedFcmNotification
    ): Boolean {
        if (ownerUserId <= 0L) return false
        val entidad = AvisoNotificacion(
            ownerUserId = ownerUserId,
            dedupeKey = parsed.dedupeKey,
            trasladoId = parsed.trasladoId,
            estado = parsed.estado,
            titulo = parsed.titulo,
            cuerpo = parsed.cuerpo,
            origen = AvisoNotificacion.ORIGEN_FCM,
            recibidoEnEpochMillis = parsed.recibidoEnEpochMillis,
            leido = false
        )
        val rowId = avisoDao.insertarAviso(entidad)
        return rowId != -1L
    }

    suspend fun marcarComoLeido(ownerUserId: Long, avisoId: Long) {
        if (ownerUserId <= 0L || avisoId <= 0L) return
        avisoDao.marcarComoLeido(ownerUserId, avisoId)
    }

    suspend fun marcarTrasladoComoLeido(ownerUserId: Long, trasladoId: Long) {
        if (ownerUserId <= 0L || trasladoId <= 0L) return
        avisoDao.marcarTrasladoComoLeido(ownerUserId, trasladoId)
    }

    suspend fun marcarTodosComoLeidos(ownerUserId: Long) {
        if (ownerUserId <= 0L) return
        avisoDao.marcarTodosComoLeidos(ownerUserId)
    }

    suspend fun limpiarAvisosUsuario(ownerUserId: Long) {
        if (ownerUserId <= 0L) return
        avisoDao.eliminarAvisosDeUsuario(ownerUserId)
    }

    /**
     * Reconcilia el estado autoritativo de traslados para [ownerUserId] consultando:
     * - `GET /api/traslados`
     * - `GET /api/traslados/{id}` y `GET /api/traslados/{id}/historial` para cada traslado que
     *   cambió de estado, apareció tras la línea base, o corresponde a [trasladoPrioritarioId].
     */
    suspend fun reconciliarTraslados(
        ownerUserId: Long,
        trasladoPrioritarioId: Long? = null,
        ahoraMillis: Long = System.currentTimeMillis()
    ): ResultadoReconciliacionTraslados {
        if (ownerUserId <= 0L) {
            return ResultadoReconciliacionTraslados(
                resultadoLista = Resultado.ErrorNegocio(401, "Sesión no activa para reconciliar traslados.")
            )
        }

        val previosPorId = viajeRepository.obtenerViajesLocales(ownerUserId).associateBy { it.id }
        val tieneLineaBase = previosPorId.isNotEmpty() || baselineStore.tieneLineaBaseTraslados(ownerUserId)

        val resultadoLista = viajeRepository.obtenerTrasladosRemotos(ownerUserId)
        if (resultadoLista !is Resultado.Exito) {
            return ResultadoReconciliacionTraslados(resultadoLista = resultadoLista)
        }

        baselineStore.marcarLineaBaseTraslados(ownerUserId)

        val remotosPorId = resultadoLista.datos.associateBy { it.id }.toMutableMap()
        val candidatosDetalle = linkedSetOf<Long>()

        for (traslado in resultadoLista.datos) {
            val estadoActual = FcmPayloadParser.normalizarEstado(traslado.estadoSeguro)
            val estadoPrevio = previosPorId[traslado.id]?.estado?.name

            val cambioEstado = estadoPrevio != null && estadoPrevio != estadoActual &&
                estadoActual in FcmPayloadParser.ESTADOS_NOTIFICABLES
            val nuevoTrasladoRelevante = tieneLineaBase && estadoPrevio == null &&
                estadoActual in FcmPayloadParser.ESTADOS_NOTIFICABLES

            if (cambioEstado || nuevoTrasladoRelevante) {
                candidatosDetalle.add(traslado.id)
            }
        }

        if (trasladoPrioritarioId != null && trasladoPrioritarioId > 0L) {
            candidatosDetalle.add(trasladoPrioritarioId)
        }

        val avisosInsertados = mutableListOf<AvisoNotificacion>()
        var detallePrioritario: TrasladoResponse? = null
        var historialPrioritario: List<HistorialTrasladoDto> = emptyList()

        for (trasladoId in candidatosDetalle) {
            val estadoPrevio = previosPorId[trasladoId]?.estado?.name
            val esPrioritario = trasladoId == trasladoPrioritarioId

            val detalleRemoto = when (val resDet = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerUserId)) {
                is Resultado.Exito -> {
                    remotosPorId[trasladoId] = resDet.datos
                    resDet.datos
                }
                else -> remotosPorId[trasladoId]
            }

            val historialRemoto = when (val resHist = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> resHist.datos
                else -> emptyList()
            }

            if (esPrioritario) {
                detallePrioritario = detalleRemoto
                historialPrioritario = historialRemoto
            }

            if (detalleRemoto == null) continue

            val estadoAutoritativo = FcmPayloadParser.normalizarEstado(detalleRemoto.estadoSeguro)
            val debeRegistrarAvisos = tieneLineaBase || esPrioritario
            if (!debeRegistrarAvisos) continue

            val avisosCandidatos = construirAvisosReconciliados(
                ownerUserId = ownerUserId,
                traslado = detalleRemoto,
                estadoPrevio = estadoPrevio,
                estadoAutoritativo = estadoAutoritativo,
                historial = historialRemoto,
                ahoraMillis = ahoraMillis
            )

            for (aviso in avisosCandidatos) {
                val estadoEvento = aviso.estado
                if (estadoEvento != null) {
                    val yaExistePorEstado = avisoDao.contarPorTrasladoYEstado(
                        ownerUserId = ownerUserId,
                        trasladoId = trasladoId,
                        estado = estadoEvento
                    ) > 0
                    if (yaExistePorEstado) continue
                }
                val rowId = avisoDao.insertarAviso(aviso)
                if (rowId != -1L) {
                    avisosInsertados.add(aviso.copy(id = rowId))
                }
            }
        }

        val listaFinal = resultadoLista.datos.map { remotosPorId[it.id] ?: it }.let { base ->
            val extra = detallePrioritario
            if (extra != null && base.none { it.id == extra.id }) {
                listOf(extra) + base
            } else {
                base
            }
        }

        return ResultadoReconciliacionTraslados(
            resultadoLista = Resultado.Exito(listaFinal),
            trasladosActualizados = listaFinal,
            avisosNuevos = avisosInsertados,
            detallePrioritario = detallePrioritario,
            historialPrioritario = historialPrioritario
        )
    }

    /**
     * Reconcilia rápidamente un traslado concreto (p. ej. al recibir un push FCM en segundo plano
     * o al abrir el detalle desde una notificación) usando `GET /api/traslados/{id}` y
     * `GET /api/traslados/{id}/historial`.
     */
    suspend fun reconciliarTrasladoEspecifico(
        ownerUserId: Long,
        trasladoId: Long,
        ahoraMillis: Long = System.currentTimeMillis()
    ): Pair<TrasladoResponse?, List<HistorialTrasladoDto>> {
        if (ownerUserId <= 0L || trasladoId <= 0L) return null to emptyList()

        val estadoPrevio = viajeRepository.obtenerViajeLocalPorId(trasladoId, ownerUserId)?.estado?.name
        val detalle = when (val resDet = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerUserId)) {
            is Resultado.Exito -> resDet.datos
            else -> null
        }
        val historial = when (val resHist = viajeRepository.obtenerHistorial(trasladoId)) {
            is Resultado.Exito -> resHist.datos
            else -> emptyList()
        }

        if (detalle != null) {
            val estadoAutoritativo = FcmPayloadParser.normalizarEstado(detalle.estadoSeguro)
            val avisosCandidatos = construirAvisosReconciliados(
                ownerUserId = ownerUserId,
                traslado = detalle,
                estadoPrevio = estadoPrevio,
                estadoAutoritativo = estadoAutoritativo,
                historial = historial,
                ahoraMillis = ahoraMillis
            )
            for (aviso in avisosCandidatos) {
                val estadoEvento = aviso.estado
                if (estadoEvento != null && avisoDao.contarPorTrasladoYEstado(ownerUserId, trasladoId, estadoEvento) > 0) {
                    continue
                }
                avisoDao.insertarAviso(aviso)
            }
        }

        return detalle to historial
    }

    internal fun construirAvisosReconciliados(
        ownerUserId: Long,
        traslado: TrasladoResponse,
        estadoPrevio: String?,
        estadoAutoritativo: String?,
        historial: List<HistorialTrasladoDto>,
        ahoraMillis: Long
    ): List<AvisoNotificacion> {
        val historialNotificable = historial.filter { item ->
            val est = FcmPayloadParser.normalizarEstado(item.estado)
            est != null && est in FcmPayloadParser.ESTADOS_NOTIFICABLES
        }

        val eventosDesdeHistorial = if (historialNotificable.isNotEmpty()) {
            val ordenados = historialNotificable.sortedBy { it.id }
            val indicePrevio = if (estadoPrevio != null) {
                ordenados.indexOfLast { FcmPayloadParser.normalizarEstado(it.estado) == estadoPrevio }
            } else {
                -1
            }
            val posteriores = if (indicePrevio >= 0 && indicePrevio < ordenados.lastIndex) {
                ordenados.subList(indicePrevio + 1, ordenados.size)
            } else if (estadoPrevio == null) {
                ordenados
            } else {
                // Si el estadoPrevio no estaba en el historial filtrado (p. ej. PENDIENTE), tomamos todos los notificables
                ordenados
            }

            posteriores.mapNotNull { item ->
                val est = FcmPayloadParser.normalizarEstado(item.estado) ?: return@mapNotNull null
                val ts = parsearFechaHistorialMillis(item.fechaHora) ?: ahoraMillis
                AvisoNotificacion(
                    ownerUserId = ownerUserId,
                    dedupeKey = FcmPayloadParser.construirDedupeKeyReconciliacion(
                        trasladoId = traslado.id,
                        estado = est,
                        historialId = item.id
                    ),
                    trasladoId = traslado.id,
                    estado = est,
                    titulo = FcmPayloadParser.tituloPorDefecto(traslado.id, est),
                    cuerpo = FcmPayloadParser.cuerpoPorDefecto(
                        trasladoId = traslado.id,
                        estado = est,
                        motivo = item.motivo,
                        fechaHora = item.fechaHora
                    ),
                    origen = AvisoNotificacion.ORIGEN_RECONCILIACION,
                    recibidoEnEpochMillis = ts,
                    leido = false
                )
            }
        } else {
            emptyList()
        }

        val resultado = eventosDesdeHistorial.toMutableList()
        if (
            estadoAutoritativo != null &&
            estadoAutoritativo in FcmPayloadParser.ESTADOS_NOTIFICABLES &&
            estadoAutoritativo != estadoPrevio &&
            resultado.none { it.estado == estadoAutoritativo }
        ) {
            resultado.add(
                AvisoNotificacion(
                    ownerUserId = ownerUserId,
                    dedupeKey = FcmPayloadParser.construirDedupeKeyReconciliacion(
                        trasladoId = traslado.id,
                        estado = estadoAutoritativo
                    ),
                    trasladoId = traslado.id,
                    estado = estadoAutoritativo,
                    titulo = FcmPayloadParser.tituloPorDefecto(traslado.id, estadoAutoritativo),
                    cuerpo = FcmPayloadParser.cuerpoPorDefecto(
                        trasladoId = traslado.id,
                        estado = estadoAutoritativo
                    ),
                    origen = AvisoNotificacion.ORIGEN_RECONCILIACION,
                    recibidoEnEpochMillis = ahoraMillis,
                    leido = false
                )
            )
        }

        return resultado
    }

    private fun parsearFechaHistorialMillis(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return runCatching { Instant.parse(text).toEpochMilli() }
            .recoverCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }
            .recoverCatching {
                LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            .getOrNull()
    }
}
