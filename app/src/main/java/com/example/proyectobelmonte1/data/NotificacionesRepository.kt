package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.fcm.ParsedFcmNotification
import com.example.proyectobelmonte1.data.local.AvisoNotificacionDao
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.model.AvisoNotificacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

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
    suspend fun obtenerSnapshotEstados(ownerUserId: Long): Map<Long, String> = emptyMap()
    suspend fun guardarSnapshotEstados(ownerUserId: Long, snapshot: Map<Long, String>) {}
}

class InMemoryBaselineStore : ReconciliacionBaselineStore {
    private val usuarios: MutableSet<Long> = Collections.synchronizedSet(mutableSetOf())
    private val snapshots = ConcurrentHashMap<Long, Map<Long, String>>()

    override suspend fun tieneLineaBaseTraslados(ownerUserId: Long): Boolean = usuarios.contains(ownerUserId)

    override suspend fun marcarLineaBaseTraslados(ownerUserId: Long) {
        if (ownerUserId > 0L) usuarios.add(ownerUserId)
    }

    override suspend fun obtenerSnapshotEstados(ownerUserId: Long): Map<Long, String> =
        snapshots[ownerUserId].orEmpty()

    override suspend fun guardarSnapshotEstados(ownerUserId: Long, snapshot: Map<Long, String>) {
        if (ownerUserId > 0L) {
            snapshots[ownerUserId] = snapshot.toMap()
        }
    }
}

/**
 * Repositorio local de bandeja de avisos y motor de reconciliación recuperable de traslados.
 *
 * El backend envía multicast FCM con `notification (title, body)` y `data (trasladoId, estado)`
 * y no expone endpoint REST de bandeja de notificaciones. Por ello este repositorio:
 * 1) Persiste localmente en Room cada aviso FCM recibido (aislado por `ownerUserId` y deduplicado).
 * 2) Al abrir la app, volver a primer plano, cambiar perfil/pestaña o recuperar red, consulta las
 *    fuentes autoritativas (`GET /api/traslados`, `GET /api/traslados/{id}`,
 *    `GET /api/traslados/{id}/historial`), detecta cambios de estado y de cobro, purga avisos de
 *    traslados fuera de alcance del usuario activo y mantiene una línea base persistente por perfil.
 */
class NotificacionesRepository(
    private val avisoDao: AvisoNotificacionDao,
    private val viajeRepository: ViajeRepository,
    private val baselineStore: ReconciliacionBaselineStore = InMemoryBaselineStore(),
    private val enriquecedorTraslado: suspend (TrasladoResponse) -> TrasladoResponse = { it }
) {

    private val reconciliacionMutex = Mutex()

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

    /**
     * Registra un aviso FCM verificando primero, cuando hay conexión y `trasladoId`, que el traslado
     * realmente pertenezca al contexto del [ownerUserId] activo. Evita que notificaciones retrasadas
     * de otro perfil en el mismo dispositivo contaminen la bandeja actual.
     *
     * Devuelve `true` si el aviso quedó autorizado/registrado o `false` si fue descartado por 403/404.
     */
    suspend fun registrarAvisoFcmVerificado(
        ownerUserId: Long,
        parsed: ParsedFcmNotification,
        ahoraMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (ownerUserId <= 0L) return false
        val trasladoId = parsed.trasladoId
        if (trasladoId == null || trasladoId <= 0L) {
            registrarAvisoFcm(ownerUserId, parsed)
            return true
        }

        return reconciliacionMutex.withLock {
            when (val resDet = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerUserId)) {
                is Resultado.ErrorNegocio -> {
                    if (resDet.codigo == 403 || resDet.codigo == 404) {
                        avisoDao.eliminarAvisosDeTraslado(ownerUserId, trasladoId)
                        false
                    } else {
                        registrarAvisoFcm(ownerUserId, parsed)
                        true
                    }
                }
                is Resultado.Exito -> {
                    registrarAvisoFcm(ownerUserId, parsed)
                    val enriquecido = enriquecedorTraslado(resDet.datos)
                    viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerUserId)
                    val snapshotPrevio = baselineStore.obtenerSnapshotEstados(ownerUserId)
                    val (estadoPrevio, estadoPagoPrevio) = decodificarSnapshotEstado(snapshotPrevio[trasladoId])
                    val historial = when (val resHist = viajeRepository.obtenerHistorial(trasladoId)) {
                        is Resultado.Exito -> resHist.datos
                        else -> emptyList()
                    }
                    insertarAvisosReconciliadosTraslado(
                        ownerUserId = ownerUserId,
                        traslado = enriquecido,
                        estadoPrevio = estadoPrevio,
                        estadoPagoPrevio = estadoPagoPrevio,
                        historial = historial,
                        ahoraMillis = ahoraMillis
                    )
                    actualizarEntradaSnapshot(ownerUserId, enriquecido)
                    true
                }
                else -> {
                    // Sin conexión o resultado incierto: se registra y se validará al reconciliar online.
                    registrarAvisoFcm(ownerUserId, parsed)
                    true
                }
            }
        }
    }

    /**
     * Actualiza la instantánea persistida de [ownerUserId] tras una acción iniciada por el propio
     * usuario (por ejemplo, confirmar un pago o cambiar el estado) para evitar avisos redundantes
     * sobre su propia acción en la siguiente reconciliación.
     */
    suspend fun registrarEstadoConocidoTraslado(
        ownerUserId: Long,
        traslado: TrasladoResponse
    ) {
        if (ownerUserId <= 0L || traslado.id <= 0L) return
        reconciliacionMutex.withLock {
            actualizarEntradaSnapshot(ownerUserId, traslado)
        }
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
     * Además purga avisos de traslados que ya no pertenecen al alcance vigente del usuario.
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

        return reconciliacionMutex.withLock {
            val previosPorId = viajeRepository.obtenerViajesLocales(ownerUserId).associateBy { it.id }
            val snapshotPrevio = baselineStore.obtenerSnapshotEstados(ownerUserId)
            val tieneLineaBase = previosPorId.isNotEmpty() ||
                snapshotPrevio.isNotEmpty() ||
                baselineStore.tieneLineaBaseTraslados(ownerUserId)

            val resultadoLista = viajeRepository.obtenerTrasladosRemotos(ownerUserId)
            if (resultadoLista !is Resultado.Exito) {
                return@withLock ResultadoReconciliacionTraslados(resultadoLista = resultadoLista)
            }

            baselineStore.marcarLineaBaseTraslados(ownerUserId)

            val listaEnriquecida = resultadoLista.datos.map { bruto ->
                val enriquecido = enriquecedorTraslado(bruto)
                if (enriquecido != bruto) {
                    viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerUserId)
                }
                enriquecido
            }

            val remotosPorId = listaEnriquecida.associateBy { it.id }.toMutableMap()
            val candidatosDetalle = linkedSetOf<Long>()

            for (traslado in listaEnriquecida) {
                val estadoActual = FcmPayloadParser.normalizarEstado(traslado.estadoSeguro)
                val (snapEstado, _) = decodificarSnapshotEstado(snapshotPrevio[traslado.id])
                val estadoPrevio = previosPorId[traslado.id]?.estado?.name ?: snapEstado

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
                val (snapEstado, snapPago) = decodificarSnapshotEstado(snapshotPrevio[trasladoId])
                val estadoPrevio = previosPorId[trasladoId]?.estado?.name ?: snapEstado
                val estadoPagoPrevio = previosPorId[trasladoId]?.estadoPago?.trim()?.uppercase()?.ifBlank { null }
                    ?: snapPago
                val esPrioritario = trasladoId == trasladoPrioritarioId

                val detalleRemoto = when (val resDet = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerUserId)) {
                    is Resultado.Exito -> {
                        val enriquecido = enriquecedorTraslado(resDet.datos)
                        if (enriquecido != resDet.datos) {
                            viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerUserId)
                        }
                        remotosPorId[trasladoId] = enriquecido
                        enriquecido
                    }
                    is Resultado.ErrorNegocio -> {
                        if (resDet.codigo == 403 || resDet.codigo == 404) {
                            avisoDao.eliminarAvisosDeTraslado(ownerUserId, trasladoId)
                            remotosPorId.remove(trasladoId)
                            null
                        } else {
                            remotosPorId[trasladoId]
                        }
                    }
                    else -> remotosPorId[trasladoId]
                }

                val historialRemoto = if (detalleRemoto != null) {
                    when (val resHist = viajeRepository.obtenerHistorial(trasladoId)) {
                        is Resultado.Exito -> resHist.datos
                        else -> emptyList()
                    }
                } else {
                    emptyList()
                }

                if (esPrioritario) {
                    detallePrioritario = detalleRemoto
                    historialPrioritario = historialRemoto
                }

                if (detalleRemoto == null) continue

                val debeRegistrarAvisos = tieneLineaBase || esPrioritario
                if (!debeRegistrarAvisos) continue

                avisosInsertados.addAll(
                    insertarAvisosReconciliadosTraslado(
                        ownerUserId = ownerUserId,
                        traslado = detalleRemoto,
                        estadoPrevio = estadoPrevio,
                        estadoPagoPrevio = estadoPagoPrevio,
                        historial = historialRemoto,
                        ahoraMillis = ahoraMillis
                    )
                )
            }

            val listaFinal = listaEnriquecida.mapNotNull { remotosPorId[it.id] }.let { base ->
                val extra = detallePrioritario
                if (extra != null && base.none { it.id == extra.id }) {
                    listOf(extra) + base
                } else {
                    base
                }
            }

            // Detectar cambios de estado de pago en traslados que no cambiaron de estado operativo
            if (tieneLineaBase) {
                for (traslado in listaFinal) {
                    if (traslado.id in candidatosDetalle) continue
                    val (_, snapPago) = decodificarSnapshotEstado(snapshotPrevio[traslado.id])
                    val estadoPagoPrevio = previosPorId[traslado.id]?.estadoPago?.trim()?.uppercase()?.ifBlank { null }
                        ?: snapPago
                    avisosInsertados.addAll(
                        insertarAvisoPagoSiCorresponde(
                            ownerUserId = ownerUserId,
                            traslado = traslado,
                            estadoPagoPrevio = estadoPagoPrevio,
                            ahoraMillis = ahoraMillis
                        )
                    )
                }
            }

            // Purgar avisos cuyo trasladoId ya no pertenece a la lista autoritativa del usuario activo
            val idsVigentes = listaFinal.map { it.id }.distinct()
            if (idsVigentes.isEmpty()) {
                avisoDao.eliminarAvisosConTrasladoDeUsuario(ownerUserId)
            } else {
                avisoDao.eliminarAvisosFueraDeTraslados(ownerUserId, idsVigentes)
            }

            // Guardar snapshot compacto (no-PII) para preservar la línea base entre cambios de perfil/sesión
            val nuevoSnapshot = listaFinal.associate { traslado ->
                traslado.id to codificarSnapshotEstado(
                    estado = FcmPayloadParser.normalizarEstado(traslado.estadoSeguro),
                    estadoPago = traslado.estadoPagoNormalizado
                )
            }
            baselineStore.guardarSnapshotEstados(ownerUserId, nuevoSnapshot)

            ResultadoReconciliacionTraslados(
                resultadoLista = Resultado.Exito(listaFinal),
                trasladosActualizados = listaFinal,
                avisosNuevos = avisosInsertados,
                detallePrioritario = detallePrioritario,
                historialPrioritario = historialPrioritario
            )
        }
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

        return reconciliacionMutex.withLock {
            val localPrevio = viajeRepository.obtenerViajeLocalPorId(trasladoId, ownerUserId)
            val snapshotPrevio = baselineStore.obtenerSnapshotEstados(ownerUserId)
            val (snapEstado, snapPago) = decodificarSnapshotEstado(snapshotPrevio[trasladoId])
            val estadoPrevio = localPrevio?.estado?.name ?: snapEstado
            val estadoPagoPrevio = localPrevio?.estadoPago?.trim()?.uppercase()?.ifBlank { null } ?: snapPago

            val detalle = when (val resDet = viajeRepository.obtenerTrasladoPorId(trasladoId, ownerUserId)) {
                is Resultado.Exito -> {
                    val enriquecido = enriquecedorTraslado(resDet.datos)
                    if (enriquecido != resDet.datos) {
                        viajeRepository.sincronizarResumenPagoYEvaluacionLocal(enriquecido, ownerUserId)
                    }
                    enriquecido
                }
                is Resultado.ErrorNegocio -> {
                    if (resDet.codigo == 403 || resDet.codigo == 404) {
                        avisoDao.eliminarAvisosDeTraslado(ownerUserId, trasladoId)
                    }
                    null
                }
                else -> null
            }

            if (detalle == null) return@withLock null to emptyList()

            val historial = when (val resHist = viajeRepository.obtenerHistorial(trasladoId)) {
                is Resultado.Exito -> resHist.datos
                else -> emptyList()
            }

            insertarAvisosReconciliadosTraslado(
                ownerUserId = ownerUserId,
                traslado = detalle,
                estadoPrevio = estadoPrevio,
                estadoPagoPrevio = estadoPagoPrevio,
                historial = historial,
                ahoraMillis = ahoraMillis
            )
            actualizarEntradaSnapshot(ownerUserId, detalle)

            detalle to historial
        }
    }

    private suspend fun insertarAvisosReconciliadosTraslado(
        ownerUserId: Long,
        traslado: TrasladoResponse,
        estadoPrevio: String?,
        estadoPagoPrevio: String?,
        historial: List<HistorialTrasladoDto>,
        ahoraMillis: Long
    ): List<AvisoNotificacion> {
        val estadoAutoritativo = FcmPayloadParser.normalizarEstado(traslado.estadoSeguro)
        val avisosCandidatos = construirAvisosReconciliados(
            ownerUserId = ownerUserId,
            traslado = traslado,
            estadoPrevio = estadoPrevio,
            estadoAutoritativo = estadoAutoritativo,
            historial = historial,
            ahoraMillis = ahoraMillis
        )
        val insertados = mutableListOf<AvisoNotificacion>()
        for (aviso in avisosCandidatos) {
            val estadoEvento = aviso.estado
            if (estadoEvento != null) {
                val yaExistePorEstado = avisoDao.contarPorTrasladoYEstado(
                    ownerUserId = ownerUserId,
                    trasladoId = traslado.id,
                    estado = estadoEvento
                ) > 0
                if (yaExistePorEstado) continue
            }
            val rowId = avisoDao.insertarAviso(aviso)
            if (rowId != -1L) {
                insertados.add(aviso.copy(id = rowId))
            }
        }
        insertados.addAll(
            insertarAvisoPagoSiCorresponde(
                ownerUserId = ownerUserId,
                traslado = traslado,
                estadoPagoPrevio = estadoPagoPrevio,
                ahoraMillis = ahoraMillis
            )
        )
        return insertados
    }

    private suspend fun insertarAvisoPagoSiCorresponde(
        ownerUserId: Long,
        traslado: TrasladoResponse,
        estadoPagoPrevio: String?,
        ahoraMillis: Long
    ): List<AvisoNotificacion> {
        val estadoPagoActual = traslado.estadoPagoNormalizado ?: return emptyList()
        if (estadoPagoActual == estadoPagoPrevio) return emptyList()

        val estadoEvento = when (estadoPagoActual) {
            "APROBADO" -> FcmPayloadParser.ESTADO_PAGO_APROBADO
            "RECHAZADO" -> FcmPayloadParser.ESTADO_PAGO_RECHAZADO
            else -> return emptyList()
        }

        if (avisoDao.contarPorTrasladoYEstado(ownerUserId, traslado.id, estadoEvento) > 0) {
            return emptyList()
        }

        val cuerpo = if (estadoEvento == FcmPayloadParser.ESTADO_PAGO_APROBADO) {
            val boleta = traslado.numeroBoletaEfectivo
            if (!boleta.isNullOrBlank()) {
                "El pago del traslado #${traslado.id} fue aprobado. Boleta: $boleta."
            } else {
                "El pago del traslado #${traslado.id} fue confirmado."
            }
        } else {
            "El pago del traslado #${traslado.id} fue rechazado y requiere reintento."
        }

        val aviso = AvisoNotificacion(
            ownerUserId = ownerUserId,
            dedupeKey = FcmPayloadParser.construirDedupeKeyReconciliacion(
                trasladoId = traslado.id,
                estado = estadoEvento
            ),
            trasladoId = traslado.id,
            estado = estadoEvento,
            titulo = FcmPayloadParser.tituloPorDefecto(traslado.id, estadoEvento),
            cuerpo = cuerpo,
            origen = AvisoNotificacion.ORIGEN_RECONCILIACION,
            recibidoEnEpochMillis = parsearFechaHistorialMillis(traslado.fechaPagoEfectiva) ?: ahoraMillis,
            leido = false
        )
        val rowId = avisoDao.insertarAviso(aviso)
        return if (rowId != -1L) listOf(aviso.copy(id = rowId)) else emptyList()
    }

    private suspend fun actualizarEntradaSnapshot(
        ownerUserId: Long,
        traslado: TrasladoResponse
    ) {
        val actual = baselineStore.obtenerSnapshotEstados(ownerUserId).toMutableMap()
        actual[traslado.id] = codificarSnapshotEstado(
            estado = FcmPayloadParser.normalizarEstado(traslado.estadoSeguro),
            estadoPago = traslado.estadoPagoNormalizado
        )
        baselineStore.guardarSnapshotEstados(ownerUserId, actual)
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

    private fun codificarSnapshotEstado(estado: String?, estadoPago: String?): String =
        "${estado.orEmpty()}|${estadoPago.orEmpty()}"

    private fun decodificarSnapshotEstado(raw: String?): Pair<String?, String?> {
        if (raw.isNullOrBlank()) return null to null
        val partes = raw.split("|", limit = 2)
        val estado = partes.getOrNull(0)?.trim()?.ifBlank { null }
        val estadoPago = partes.getOrNull(1)?.trim()?.ifBlank { null }
        return estado to estadoPago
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
