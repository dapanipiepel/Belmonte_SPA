package com.example.proyectobelmonte1.view.components

import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.normalizarEstadoPagoDto
import com.example.proyectobelmonte1.data.ruta.Coordenadas
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.data.ruta.RutaTarifaCalculator
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.util.Locale

data class AccionesTraslado(
    val estadoNormalizado: String,
    val puedeAsignar: Boolean = false,
    val puedeReasignar: Boolean = false,
    val puedeEditarRuta: Boolean = false,
    val puedeCancelar: Boolean = false,
    val puedeIniciarViaje: Boolean = false,
    val puedeFinalizarViaje: Boolean = false,
    val siguienteEstadoConductor: EstadoViaje? = null,
    val puedeNavegarMapa: Boolean = false,
    val puedeVerQr: Boolean = false
) {
    val esEstadoTerminal: Boolean
        get() = estadoNormalizado == "FINALIZADO" || estadoNormalizado == "CANCELADO"

    val tieneAccionesGestion: Boolean
        get() = puedeAsignar ||
            puedeReasignar ||
            puedeEditarRuta ||
            puedeCancelar ||
            puedeIniciarViaje ||
            puedeFinalizarViaje
}

enum class FiltroEstadoTraslado(val etiqueta: String) {
    TODOS("Todos"),
    ACTIVOS("Activos"),
    PENDIENTE("Pendientes"),
    ASIGNADO("Asignados"),
    EN_CURSO("En curso"),
    FINALIZADO("Finalizados"),
    CANCELADO("Cancelados")
}

data class ReputacionConductor(
    val promedio: Double,
    val totalEvaluaciones: Int
)

data class DatosDetalleTrasladoResuelto(
    val origenDireccionRaw: String,
    val destinoDireccionRaw: String,
    val origenDisplay: String,
    val destinoDisplay: String,
    val latOrigen: Double?,
    val lngOrigen: Double?,
    val latDestino: Double?,
    val lngDestino: Double?,
    val pasajeros: String,
    val fechaInicio: String,
    val fechaTermino: String,
    val estado: String,
    val conductor: String,
    val conductorId: Long? = null,
    val vehiculo: String,
    val numeroVuelo: String?,
    val desdeCacheOffline: Boolean,
    val distanciaKm: Double? = null,
    val duracionEstimadaMinutos: Int? = null,
    val montoCalculado: BigDecimal? = null,
    val fuenteRuta: String? = null,
    val estadoPago: String? = null,
    val numeroBoleta: String? = null,
    val fechaPago: String? = null,
    val montoPago: BigDecimal? = null,
    val metodoPago: String? = null,
    val evaluado: Boolean = false,
    val calificacion: Int? = null,
    val comentarioEvaluacion: String? = null,
    val fechaEvaluacion: String? = null,
    val promedioCalificacionConductor: Double? = null,
    val totalEvaluacionesConductor: Int? = null
) {
    val montoVigente: BigDecimal?
        get() = montoPago ?: montoCalculado
}

object TrasladoUiRules {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizarEstado(estado: String?): String =
        estado?.trim()?.uppercase()?.ifBlank { null } ?: "PENDIENTE"

    fun normalizarRol(rol: String?): String =
        rol?.trim()?.uppercase().orEmpty()

    fun normalizarEstadoPago(
        estadoPago: String?,
        numeroBoleta: String? = null,
        pagado: Boolean? = null
    ): String? = normalizarEstadoPagoDto(
        estadoRaw = estadoPago,
        pagadoFlag = pagado,
        numeroBoleta = numeroBoleta
    )

    fun etiquetaEstado(estado: String?): String = when (normalizarEstado(estado)) {
        "PENDIENTE" -> "Pendiente"
        "ASIGNADO" -> "Asignado"
        "EN_CURSO" -> "En curso"
        "FINALIZADO" -> "Finalizado"
        "CANCELADO" -> "Cancelado"
        else -> normalizarEstado(estado)
    }

    fun etiquetaTipoHistorial(tipo: String?): String = when (tipo?.trim()?.uppercase()) {
        "CREACION" -> "Creación"
        "ASIGNACION" -> "Asignación"
        "REASIGNACION" -> "Reasignación"
        "EDICION", "EDICION_RUTA", "MODIFICACION", "MODIFICACION_RUTA" -> "Edición de ruta"
        "CAMBIO_ESTADO", "ESTADO" -> "Cambio de estado"
        "CANCELACION" -> "Cancelación"
        null, "" -> "Evento"
        else -> tipo.trim().replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
    }

    fun accionesPara(rol: String?, estado: String?): AccionesTraslado {
        val rolNorm = normalizarRol(rol)
        val estNorm = normalizarEstado(estado)

        return when (rolNorm) {
            "ADMINISTRADOR" -> when (estNorm) {
                "PENDIENTE" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeAsignar = true,
                    puedeEditarRuta = true,
                    puedeCancelar = true,
                    puedeNavegarMapa = true,
                    puedeVerQr = false
                )
                "ASIGNADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeReasignar = true,
                    puedeEditarRuta = true,
                    puedeCancelar = true,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "EN_CURSO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = true,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "FINALIZADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = true
                )
                else -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = false
                )
            }

            "SOLICITANTE" -> when (estNorm) {
                "PENDIENTE" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = true,
                    puedeNavegarMapa = true,
                    puedeVerQr = false
                )
                "ASIGNADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = true,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "EN_CURSO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = false,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "FINALIZADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = true
                )
                else -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = false
                )
            }

            "CONDUCTOR" -> when (estNorm) {
                "ASIGNADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = true,
                    puedeIniciarViaje = true,
                    siguienteEstadoConductor = EstadoViaje.EN_CURSO,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "EN_CURSO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeCancelar = true,
                    puedeFinalizarViaje = true,
                    siguienteEstadoConductor = EstadoViaje.FINALIZADO,
                    puedeNavegarMapa = true,
                    puedeVerQr = true
                )
                "FINALIZADO" -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = true
                )
                else -> AccionesTraslado(
                    estadoNormalizado = estNorm,
                    puedeNavegarMapa = false,
                    puedeVerQr = false
                )
            }

            else -> AccionesTraslado(
                estadoNormalizado = estNorm,
                puedeNavegarMapa = estNorm == "PENDIENTE" || estNorm == "ASIGNADO" || estNorm == "EN_CURSO",
                puedeVerQr = estNorm == "ASIGNADO" || estNorm == "EN_CURSO" || estNorm == "FINALIZADO"
            )
        }
    }

    fun accionesEfectivas(
        rol: String?,
        estado: String?,
        modoOffline: Boolean
    ): AccionesTraslado {
        val base = accionesPara(rol, estado)
        if (!modoOffline) return base
        return base.copy(
            puedeAsignar = false,
            puedeReasignar = false,
            puedeEditarRuta = false,
            puedeCancelar = false,
            puedeIniciarViaje = false,
            puedeFinalizarViaje = false,
            siguienteEstadoConductor = null
        )
    }

    fun eliminarTrasladoDeLista(
        lista: List<TrasladoResponse>,
        trasladoId: Long
    ): List<TrasladoResponse> = lista.filterNot { it.id == trasladoId }

    fun requiereRefrescoServidorTrasError(codigoHttp: Int): Boolean =
        codigoHttp == 409 || codigoHttp == 404

    fun formatearMensajeErrorNegocio(
        codigoHttp: Int,
        mensajeServidor: String,
        esMutacionTraslado: Boolean = false
    ): String {
        val limpio = mensajeServidor.trim()
        return when (codigoHttp) {
            403 -> limpio.ifBlank { "No tienes permisos para realizar esta acción." }
            404 -> limpio.ifBlank { "El traslado ya no existe o dejó de estar disponible." }
            409 -> {
                val base = limpio.ifBlank { "El traslado cambió en el servidor y ya no admite esta acción." }
                if (esMutacionTraslado && !base.contains("actualizó", ignoreCase = true)) {
                    "$base Se actualizó la vista con el estado vigente."
                } else {
                    base
                }
            }
            429 -> limpio.ifBlank { "Demasiadas solicitudes. Espera unos segundos e inténtalo nuevamente." }
            502, 503, 504 -> limpio.ifBlank { "Servicio temporalmente no disponible. Intenta nuevamente en unos segundos." }
            else -> limpio.ifBlank { "No se pudo completar la operación (HTTP $codigoHttp)." }
        }
    }

    fun filtrosParaRol(rol: String?): List<FiltroEstadoTraslado> = when (normalizarRol(rol)) {
        "ADMINISTRADOR" -> listOf(
            FiltroEstadoTraslado.TODOS,
            FiltroEstadoTraslado.PENDIENTE,
            FiltroEstadoTraslado.ASIGNADO,
            FiltroEstadoTraslado.EN_CURSO,
            FiltroEstadoTraslado.FINALIZADO,
            FiltroEstadoTraslado.CANCELADO
        )
        "CONDUCTOR" -> listOf(
            FiltroEstadoTraslado.TODOS,
            FiltroEstadoTraslado.ACTIVOS,
            FiltroEstadoTraslado.ASIGNADO,
            FiltroEstadoTraslado.EN_CURSO,
            FiltroEstadoTraslado.FINALIZADO,
            FiltroEstadoTraslado.CANCELADO
        )
        else -> listOf(
            FiltroEstadoTraslado.TODOS,
            FiltroEstadoTraslado.ACTIVOS,
            FiltroEstadoTraslado.PENDIENTE,
            FiltroEstadoTraslado.ASIGNADO,
            FiltroEstadoTraslado.EN_CURSO,
            FiltroEstadoTraslado.FINALIZADO,
            FiltroEstadoTraslado.CANCELADO
        )
    }

    fun coincideFiltroEstado(
        estado: String?,
        filtro: FiltroEstadoTraslado,
        rol: String? = null
    ): Boolean {
        val estNorm = normalizarEstado(estado)
        return when (filtro) {
            FiltroEstadoTraslado.TODOS -> true
            FiltroEstadoTraslado.ACTIVOS -> if (normalizarRol(rol) == "CONDUCTOR") {
                estNorm == "ASIGNADO" || estNorm == "EN_CURSO"
            } else {
                estNorm == "PENDIENTE" || estNorm == "ASIGNADO" || estNorm == "EN_CURSO"
            }
            FiltroEstadoTraslado.PENDIENTE -> estNorm == "PENDIENTE"
            FiltroEstadoTraslado.ASIGNADO -> estNorm == "ASIGNADO"
            FiltroEstadoTraslado.EN_CURSO -> estNorm == "EN_CURSO"
            FiltroEstadoTraslado.FINALIZADO -> estNorm == "FINALIZADO"
            FiltroEstadoTraslado.CANCELADO -> estNorm == "CANCELADO"
        }
    }

    fun normalizarTextoBusqueda(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "").lowercase()
    }

    fun coincideBusquedaTexto(consulta: String, vararg campos: String?): Boolean {
        val queryNorm = normalizarTextoBusqueda(consulta)
        if (queryNorm.isEmpty()) return true
        val tokens = queryNorm.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val haystack = campos
            .asSequence()
            .filterNotNull()
            .map { normalizarTextoBusqueda(it) }
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (haystack.isBlank()) return false
        return tokens.all { token -> haystack.contains(token) }
    }

    fun filtrarTrasladosRemotos(
        traslados: List<TrasladoResponse>,
        filtro: FiltroEstadoTraslado,
        consulta: String,
        rol: String? = null,
        pasajerosText: (TrasladoResponse) -> String = { it.resumenPasajeros },
        comunaNombre: (Long?) -> String? = { null },
        vehiculoText: (Long?) -> String? = { null },
        conductorText: (Long?) -> String? = { null }
    ): List<TrasladoResponse> {
        return traslados.filter { t ->
            coincideFiltroEstado(t.estadoSeguro, filtro, rol) &&
                coincideBusquedaTexto(
                    consulta,
                    "#${t.id}",
                    t.id.toString(),
                    pasajerosText(t),
                    t.origen?.direccionSegura,
                    comunaNombre(t.origen?.comunaId),
                    t.destino?.direccionSegura,
                    comunaNombre(t.destino?.comunaId),
                    t.numeroVuelo,
                    vehiculoText(t.vehiculoId),
                    conductorText(t.conductorId),
                    t.estadoSeguro,
                    etiquetaEstado(t.estadoSeguro)
                )
        }
    }

    fun filtrarViajesLocales(
        viajes: List<Viaje>,
        filtro: FiltroEstadoTraslado,
        consulta: String,
        rol: String? = null,
        vehiculoText: (Long?) -> String? = { null },
        conductorText: (Long?) -> String? = { null }
    ): List<Viaje> {
        return viajes.filter { v ->
            coincideFiltroEstado(v.estado.name, filtro, rol) &&
                coincideBusquedaTexto(
                    consulta,
                    "#${v.id}",
                    v.id.toString(),
                    v.pasajero,
                    v.origen,
                    v.destino,
                    v.numeroVuelo,
                    vehiculoText(v.vehiculoId),
                    v.conductorId?.let(conductorText) ?: v.conductor,
                    v.estado.name,
                    etiquetaEstado(v.estado.name)
                )
        }
    }

    fun contarPorFiltroRemoto(
        traslados: List<TrasladoResponse>,
        filtros: List<FiltroEstadoTraslado>,
        rol: String? = null
    ): Map<FiltroEstadoTraslado, Int> =
        filtros.associateWith { f ->
            traslados.count { coincideFiltroEstado(it.estadoSeguro, f, rol) }
        }

    fun contarPorFiltroLocal(
        viajes: List<Viaje>,
        filtros: List<FiltroEstadoTraslado>,
        rol: String? = null
    ): Map<FiltroEstadoTraslado, Int> =
        filtros.associateWith { f ->
            viajes.count { coincideFiltroEstado(it.estado.name, f, rol) }
        }

    fun reconciliarTrasladoEnLista(
        lista: List<TrasladoResponse>,
        actualizado: TrasladoResponse
    ): List<TrasladoResponse> {
        var reemplazado = false
        val nuevaLista = lista.map { item ->
            if (item.id == actualizado.id) {
                reemplazado = true
                actualizado
            } else {
                item
            }
        }
        return if (reemplazado) nuevaLista else listOf(actualizado) + nuevaLista
    }

    /**
     * Reglas CU-13: Determina si un usuario puede iniciar o reintentar un pago Webpay sobre el traslado.
     * Solo habilitado para ADMINISTRADOR, con conexión, en traslados no CANCELADOS y cuyo pago
     * no se encuentre ya APROBADO.
     */
    fun puedePagarWebpay(
        rol: String?,
        estado: String?,
        estadoPago: String?,
        modoOffline: Boolean
    ): Boolean {
        if (modoOffline) return false
        if (normalizarRol(rol) != "ADMINISTRADOR") return false
        val estNorm = normalizarEstado(estado)
        if (estNorm == "CANCELADO") return false
        val pagoNorm = normalizarEstadoPago(estadoPago)
        return pagoNorm != "APROBADO"
    }

    /**
     * Reglas CU-14: Determina si el usuario puede calificar el traslado y al conductor.
     * Habilitado únicamente cuando el traslado está en estado FINALIZADO, no fue evaluado previamente,
     * hay conexión y el rol es SOLICITANTE (pasajero). Ni ADMINISTRADOR ni CONDUCTOR pueden calificar.
     */
    fun puedeEvaluarTraslado(
        rol: String?,
        estado: String?,
        evaluado: Boolean,
        modoOffline: Boolean
    ): Boolean {
        if (modoOffline || evaluado) return false
        val rolNorm = normalizarRol(rol)
        if (rolNorm != "SOLICITANTE") return false
        return normalizarEstado(estado) == "FINALIZADO"
    }

    fun validarMontoWebpay(raw: String?): BigDecimal? {
        val limpio = raw?.trim()
            ?.replace("$", "")
            ?.replace(" ", "")
            ?.replace(".", "")
            ?.replace(",", ".")
            .orEmpty()
        if (limpio.isBlank()) return null
        val monto = limpio.toBigDecimalOrNull() ?: return null
        return monto.takeIf { it > BigDecimal.ZERO }
    }

    fun validarEvaluacion(calificacion: Int, comentario: String?): String? {
        if (calificacion !in 1..5) {
            return "Selecciona una calificación entre 1 y 5 estrellas."
        }
        val limpio = comentario?.trim().orEmpty()
        if (limpio.length > 255) {
            return "El comentario no puede superar los 255 caracteres."
        }
        return null
    }

    fun formatearMontoClp(monto: BigDecimal?): String {
        if (monto == null) return "-"
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("es-CL")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val hasFraction = monto.stripTrailingZeros().scale() > 0
        val pattern = if (hasFraction) "#,##0.##" else "#,##0"
        val formatter = DecimalFormat(pattern, symbols)
        return "$${formatter.format(monto)}"
    }

    fun formatearReputacionConductor(promedio: Double?, totalEvaluaciones: Int?): String? {
        if (promedio == null || totalEvaluaciones == null || totalEvaluaciones <= 0) return null
        val promedioFmt = String.format(Locale.US, "%.1f", promedio)
        val sufijo = if (totalEvaluaciones == 1) "evaluación" else "evaluaciones"
        return "★ $promedioFmt ($totalEvaluaciones $sufijo)"
    }

    fun estadoCobroViaje(
        estadoTraslado: String?,
        estadoPago: String?,
        numeroBoleta: String? = null
    ): String {
        val estadoNorm = normalizarEstado(estadoTraslado)
        val pagoNorm = normalizarEstadoPago(estadoPago, numeroBoleta)
        return when {
            pagoNorm == "APROBADO" -> if (!numeroBoleta.isNullOrBlank()) {
                "Pagado · Boleta $numeroBoleta"
            } else {
                "Pagado · Webpay aprobado"
            }
            pagoNorm == "RECHAZADO" -> "Pago rechazado · Pendiente de reintento"
            estadoNorm == "CANCELADO" -> "Cancelado · Sin cobro"
            estadoNorm == "FINALIZADO" -> "Viaje finalizado · Pendiente de cobro"
            estadoNorm == "EN_CURSO" -> "En curso · Cobro pendiente"
            estadoNorm == "ASIGNADO" -> "Asignado · Tarifa calculada"
            else -> "Tarifa estimada según ruta"
        }
    }

    fun aplicarEstimacionRutaEnTraslado(
        traslado: TrasladoResponse,
        estimacion: EstimacionRuta
    ): TrasladoResponse {
        val origenActualizado = traslado.origen?.let { orig ->
            if (orig.latitud == null && orig.longitud == null && estimacion.origenCoords != null) {
                orig.copy(
                    latitud = estimacion.origenCoords.latitud,
                    longitud = estimacion.origenCoords.longitud
                )
            } else {
                orig
            }
        }
        val destinoActualizado = traslado.destino?.let { dest ->
            if (dest.latitud == null && dest.longitud == null && estimacion.destinoCoords != null) {
                dest.copy(
                    latitud = estimacion.destinoCoords.latitud,
                    longitud = estimacion.destinoCoords.longitud
                )
            } else {
                dest
            }
        }
        return traslado.copy(
            origen = origenActualizado,
            destino = destinoActualizado,
            distanciaKm = traslado.distanciaKm ?: estimacion.distanciaKm,
            duracionEstimadaMinutos = traslado.duracionEstimadaMinutos ?: estimacion.duracionMinutos,
            montoCalculado = traslado.montoCalculado ?: estimacion.montoCalculado,
            fuenteRuta = traslado.fuenteRuta ?: estimacion.fuente.codigo
        )
    }

    fun aplicarPagoEnTraslado(
        traslado: TrasladoResponse,
        pago: ConfirmarWebpayResponse
    ): TrasladoResponse {
        val aprobado = pago.estaAprobado
        return traslado.copy(
            pagoId = pago.pagoId ?: traslado.pagoIdEfectivo,
            montoPago = pago.monto ?: traslado.montoPagoEfectivo,
            metodoPago = pago.metodoPagoSeguro,
            estadoPago = pago.estadoPagoNormalizado,
            pagado = aprobado,
            numeroBoleta = if (aprobado) {
                pago.numeroBoleta?.trim()?.ifBlank { null } ?: traslado.numeroBoletaEfectivo
            } else {
                null
            },
            fechaPago = pago.fechaPago?.trim()?.ifBlank { null } ?: traslado.fechaPagoEfectiva
        )
    }

    fun aplicarEvaluacionEnTraslado(
        traslado: TrasladoResponse,
        evaluacion: EvaluacionTrasladoResponse
    ): TrasladoResponse {
        return traslado.copy(
            evaluado = true,
            evaluacionId = evaluacion.evaluacionId,
            calificacion = evaluacion.calificacion,
            comentarioEvaluacion = evaluacion.comentario,
            fechaEvaluacion = evaluacion.fechaCreacion ?: traslado.fechaEvaluacion,
            promedioCalificacionConductor = evaluacion.promedioCalificacionConductor
                ?: traslado.promedioCalificacionConductor,
            totalEvaluacionesConductor = evaluacion.totalEvaluacionesConductor
                ?: traslado.totalEvaluacionesConductor
        )
    }

    fun aplicarReputacionConductorEnLista(
        lista: List<TrasladoResponse>,
        conductorId: Long,
        promedio: Double?,
        totalEvaluaciones: Int?
    ): List<TrasladoResponse> {
        if (promedio == null && totalEvaluaciones == null) return lista
        return lista.map { item ->
            if (item.conductorId == conductorId) {
                item.copy(
                    promedioCalificacionConductor = promedio ?: item.promedioCalificacionConductor,
                    totalEvaluacionesConductor = totalEvaluaciones ?: item.totalEvaluacionesConductor
                )
            } else {
                item
            }
        }
    }

    /**
     * Resuelve los datos a mostrar en DetalleViajeScreen con precedencia estricta del traslado remoto
     * cuando está disponible, evitando que campos limpiados a null (como numeroVuelo) caigan
     * en valores antiguos de la caché local.
     */
    fun resolverDetalleTraslado(
        traslado: TrasladoResponse?,
        viajeLocal: Viaje?,
        direccionConComuna: (String?, Long?) -> String,
        descripcionPasajeros: (List<Long>?) -> String,
        descripcionConductor: (Long?) -> String,
        descripcionVehiculo: (Long?) -> String,
        formatearFecha: (String?) -> String = { FormHelpers.formatearFechaHoraLocal(it) },
        reputacionConductor: (Long?, Double?, Int?) -> ReputacionConductor? = { _, prom, tot ->
            if (prom != null && tot != null && tot > 0) ReputacionConductor(prom, tot) else null
        }
    ): DatosDetalleTrasladoResuelto {
        if (traslado != null) {
            val origRaw = traslado.origen?.direccionSegura?.ifBlank { null } ?: "Origen sin especificar"
            val destRaw = traslado.destino?.direccionSegura?.ifBlank { null } ?: "Destino sin especificar"
            val rep = reputacionConductor(
                traslado.conductorId,
                traslado.promedioCalificacionConductor,
                traslado.totalEvaluacionesConductor
            )
            val estimacionRespaldo = if (
                traslado.distanciaKm == null ||
                traslado.duracionEstimadaMinutos == null ||
                traslado.montoCalculado == null
            ) {
                val origCoords = if (traslado.origen?.latitud != null && traslado.origen.longitud != null) {
                    Coordenadas(traslado.origen.latitud, traslado.origen.longitud).takeIf { it.sonValidas }
                } else {
                    null
                }
                val destCoords = if (traslado.destino?.latitud != null && traslado.destino.longitud != null) {
                    Coordenadas(traslado.destino.latitud, traslado.destino.longitud).takeIf { it.sonValidas }
                } else {
                    null
                }
                if (origCoords != null && destCoords != null) {
                    RutaTarifaCalculator.estimarRutaDesdeCoordenadas(origCoords, destCoords)
                } else {
                    RutaTarifaCalculator.estimarRutaDesdeHorario(
                        fechaHoraViaje = traslado.fechaHoraViaje,
                        fechaHoraTerminoEstimado = traslado.fechaHoraTerminoEstimado,
                        mismaComuna = traslado.origen?.comunaId != null &&
                            traslado.origen.comunaId == traslado.destino?.comunaId
                    )
                }
            } else {
                null
            }
            return DatosDetalleTrasladoResuelto(
                origenDireccionRaw = origRaw,
                destinoDireccionRaw = destRaw,
                origenDisplay = direccionConComuna(traslado.origen?.direccionSegura, traslado.origen?.comunaId),
                destinoDisplay = direccionConComuna(traslado.destino?.direccionSegura, traslado.destino?.comunaId),
                latOrigen = traslado.origen?.latitud,
                lngOrigen = traslado.origen?.longitud,
                latDestino = traslado.destino?.latitud,
                lngDestino = traslado.destino?.longitud,
                pasajeros = descripcionPasajeros(traslado.pasajeroIds),
                fechaInicio = formatearFecha(traslado.fechaHoraViaje),
                fechaTermino = formatearFecha(traslado.fechaHoraTerminoEstimado),
                estado = normalizarEstado(traslado.estadoSeguro),
                conductor = descripcionConductor(traslado.conductorId),
                conductorId = traslado.conductorId,
                vehiculo = descripcionVehiculo(traslado.vehiculoId),
                numeroVuelo = traslado.numeroVuelo?.trim()?.ifBlank { null },
                desdeCacheOffline = false,
                distanciaKm = traslado.distanciaKm ?: estimacionRespaldo?.distanciaKm,
                duracionEstimadaMinutos = traslado.duracionEstimadaMinutos ?: estimacionRespaldo?.duracionMinutos,
                montoCalculado = traslado.montoCalculado ?: estimacionRespaldo?.montoCalculado,
                fuenteRuta = traslado.fuenteRuta ?: estimacionRespaldo?.fuente?.codigo,
                estadoPago = traslado.estadoPagoNormalizado,
                numeroBoleta = traslado.numeroBoletaEfectivo,
                fechaPago = traslado.fechaPagoEfectiva,
                montoPago = traslado.montoPagoEfectivo,
                metodoPago = traslado.metodoPagoEfectivo,
                evaluado = traslado.estaEvaluado,
                calificacion = traslado.calificacionEfectiva,
                comentarioEvaluacion = traslado.comentarioEvaluacionEfectivo,
                fechaEvaluacion = traslado.fechaEvaluacionEfectiva,
                promedioCalificacionConductor = rep?.promedio ?: traslado.promedioCalificacionConductor,
                totalEvaluacionesConductor = rep?.totalEvaluaciones ?: traslado.totalEvaluacionesConductor
            )
        }

        val origLocal = viajeLocal?.origen?.ifBlank { null } ?: "Origen desconocido"
        val destLocal = viajeLocal?.destino?.ifBlank { null } ?: "Destino desconocido"
        val repLocal = reputacionConductor(
            viajeLocal?.conductorId,
            viajeLocal?.promedioCalificacionConductor,
            viajeLocal?.totalEvaluacionesConductor
        )
        val estimacionLocal = if (
            viajeLocal != null &&
            (viajeLocal.distanciaKm == null || viajeLocal.duracionEstimadaMinutos == null || viajeLocal.montoCalculado == null)
        ) {
            val origCoords = if (viajeLocal.latitudOrigen != null && viajeLocal.longitudOrigen != null) {
                Coordenadas(viajeLocal.latitudOrigen, viajeLocal.longitudOrigen).takeIf { it.sonValidas }
            } else {
                null
            }
            val destCoords = if (viajeLocal.latitudDestino != null && viajeLocal.longitudDestino != null) {
                Coordenadas(viajeLocal.latitudDestino, viajeLocal.longitudDestino).takeIf { it.sonValidas }
            } else {
                null
            }
            if (origCoords != null && destCoords != null) {
                RutaTarifaCalculator.estimarRutaDesdeCoordenadas(origCoords, destCoords)
            } else {
                null
            }
        } else {
            null
        }
        return DatosDetalleTrasladoResuelto(
            origenDireccionRaw = origLocal,
            destinoDireccionRaw = destLocal,
            origenDisplay = origLocal,
            destinoDisplay = destLocal,
            latOrigen = viajeLocal?.latitudOrigen,
            lngOrigen = viajeLocal?.longitudOrigen,
            latDestino = viajeLocal?.latitudDestino,
            lngDestino = viajeLocal?.longitudDestino,
            pasajeros = viajeLocal?.pasajero.orEmpty(),
            fechaInicio = viajeLocal?.let { "${it.fecha} ${it.hora}".trim() }.orEmpty(),
            fechaTermino = "",
            estado = normalizarEstado(viajeLocal?.estado?.name),
            conductor = viajeLocal?.conductorId?.let(descripcionConductor)
                ?: viajeLocal?.conductor
                ?: "Sin asignar",
            conductorId = viajeLocal?.conductorId,
            vehiculo = viajeLocal?.vehiculoId?.let(descripcionVehiculo) ?: "Sin asignar",
            numeroVuelo = viajeLocal?.numeroVuelo?.trim()?.ifBlank { null },
            desdeCacheOffline = viajeLocal != null,
            distanciaKm = viajeLocal?.distanciaKm ?: estimacionLocal?.distanciaKm,
            duracionEstimadaMinutos = viajeLocal?.duracionEstimadaMinutos ?: estimacionLocal?.duracionMinutos,
            montoCalculado = viajeLocal?.montoCalculado?.let { BigDecimal.valueOf(it) } ?: estimacionLocal?.montoCalculado,
            fuenteRuta = viajeLocal?.fuenteRuta ?: estimacionLocal?.fuente?.codigo,
            estadoPago = normalizarEstadoPago(viajeLocal?.estadoPago, viajeLocal?.numeroBoleta),
            numeroBoleta = viajeLocal?.numeroBoleta?.trim()?.ifBlank { null },
            fechaPago = viajeLocal?.fechaPago?.trim()?.ifBlank { null },
            montoPago = viajeLocal?.montoPago?.let { BigDecimal.valueOf(it) },
            metodoPago = viajeLocal?.metodoPago?.trim()?.ifBlank { null },
            evaluado = viajeLocal?.evaluado == true || (viajeLocal?.calificacion != null && viajeLocal.calificacion in 1..5),
            calificacion = viajeLocal?.calificacion?.takeIf { it in 1..5 },
            comentarioEvaluacion = viajeLocal?.comentarioEvaluacion?.trim()?.ifBlank { null },
            fechaEvaluacion = viajeLocal?.fechaEvaluacion?.trim()?.ifBlank { null },
            promedioCalificacionConductor = repLocal?.promedio ?: viajeLocal?.promedioCalificacionConductor,
            totalEvaluacionesConductor = repLocal?.totalEvaluaciones ?: viajeLocal?.totalEvaluacionesConductor
        )
    }
}
