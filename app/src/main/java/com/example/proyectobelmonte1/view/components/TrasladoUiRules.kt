package com.example.proyectobelmonte1.view.components

import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import java.text.Normalizer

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
    val vehiculo: String,
    val numeroVuelo: String?,
    val desdeCacheOffline: Boolean
)

object TrasladoUiRules {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizarEstado(estado: String?): String =
        estado?.trim()?.uppercase()?.ifBlank { null } ?: "PENDIENTE"

    fun normalizarRol(rol: String?): String =
        rol?.trim()?.uppercase().orEmpty()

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
        formatearFecha: (String?) -> String = { FormHelpers.formatearFechaHoraLocal(it) }
    ): DatosDetalleTrasladoResuelto {
        if (traslado != null) {
            val origRaw = traslado.origen?.direccionSegura?.ifBlank { null } ?: "Origen sin especificar"
            val destRaw = traslado.destino?.direccionSegura?.ifBlank { null } ?: "Destino sin especificar"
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
                vehiculo = descripcionVehiculo(traslado.vehiculoId),
                numeroVuelo = traslado.numeroVuelo?.trim()?.ifBlank { null },
                desdeCacheOffline = false
            )
        }

        val origLocal = viajeLocal?.origen?.ifBlank { null } ?: "Origen desconocido"
        val destLocal = viajeLocal?.destino?.ifBlank { null } ?: "Destino desconocido"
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
            vehiculo = viajeLocal?.vehiculoId?.let(descripcionVehiculo) ?: "Sin asignar",
            numeroVuelo = viajeLocal?.numeroVuelo?.trim()?.ifBlank { null },
            desdeCacheOffline = viajeLocal != null
        )
    }
}
