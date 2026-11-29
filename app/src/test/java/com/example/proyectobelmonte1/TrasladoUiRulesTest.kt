package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionResponseDto
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.view.components.FiltroEstadoTraslado
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrasladoUiRulesTest {

    @Test
    fun matrizAccionesAdministradorEsCoherenteConCadaEstado() {
        val pendiente = TrasladoUiRules.accionesPara("ADMINISTRADOR", "PENDIENTE")
        assertTrue(pendiente.puedeAsignar)
        assertFalse(pendiente.puedeReasignar)
        assertTrue(pendiente.puedeEditarRuta)
        assertTrue(pendiente.puedeCancelar)
        assertTrue(pendiente.puedeNavegarMapa)
        assertFalse(pendiente.puedeVerQr)
        assertFalse(pendiente.esEstadoTerminal)

        val asignado = TrasladoUiRules.accionesPara("administrador", "asignado")
        assertFalse(asignado.puedeAsignar)
        assertTrue(asignado.puedeReasignar)
        assertTrue(asignado.puedeEditarRuta)
        assertTrue(asignado.puedeCancelar)
        assertTrue(asignado.puedeVerQr)

        val enCurso = TrasladoUiRules.accionesPara("ADMINISTRADOR", "EN_CURSO")
        assertFalse(enCurso.puedeAsignar)
        assertFalse(enCurso.puedeReasignar)
        assertFalse(enCurso.puedeEditarRuta)
        assertTrue(enCurso.puedeCancelar)
        assertTrue(enCurso.puedeNavegarMapa)

        val finalizado = TrasladoUiRules.accionesPara("ADMINISTRADOR", "FINALIZADO")
        assertFalse(finalizado.tieneAccionesGestion)
        assertFalse(finalizado.puedeNavegarMapa)
        assertTrue(finalizado.puedeVerQr)
        assertTrue(finalizado.esEstadoTerminal)

        val cancelado = TrasladoUiRules.accionesPara("ADMINISTRADOR", "CANCELADO")
        assertFalse(cancelado.tieneAccionesGestion)
        assertFalse(cancelado.puedeNavegarMapa)
        assertFalse(cancelado.puedeVerQr)
        assertTrue(cancelado.esEstadoTerminal)
    }

    @Test
    fun matrizAccionesSolicitanteYConductorEvitaTransicionesInvalidas() {
        // Solicitante solo puede cancelar en PENDIENTE o ASIGNADO
        assertTrue(TrasladoUiRules.accionesPara("SOLICITANTE", "PENDIENTE").puedeCancelar)
        assertTrue(TrasladoUiRules.accionesPara("SOLICITANTE", "ASIGNADO").puedeCancelar)
        assertFalse(TrasladoUiRules.accionesPara("SOLICITANTE", "EN_CURSO").puedeCancelar)
        assertFalse(TrasladoUiRules.accionesPara("SOLICITANTE", "FINALIZADO").puedeCancelar)
        assertFalse(TrasladoUiRules.accionesPara("SOLICITANTE", "CANCELADO").puedeCancelar)

        // Conductor avanza ASIGNADO -> EN_CURSO -> FINALIZADO, y no gestiona PENDIENTE/FINALIZADO/CANCELADO
        val condAsignado = TrasladoUiRules.accionesPara("CONDUCTOR", "ASIGNADO")
        assertTrue(condAsignado.puedeIniciarViaje)
        assertFalse(condAsignado.puedeFinalizarViaje)
        assertEquals(EstadoViaje.EN_CURSO, condAsignado.siguienteEstadoConductor)
        assertTrue(condAsignado.puedeCancelar)
        assertTrue(condAsignado.puedeNavegarMapa)
        assertTrue(condAsignado.puedeVerQr)

        val condEnCurso = TrasladoUiRules.accionesPara("CONDUCTOR", "EN_CURSO")
        assertFalse(condEnCurso.puedeIniciarViaje)
        assertTrue(condEnCurso.puedeFinalizarViaje)
        assertEquals(EstadoViaje.FINALIZADO, condEnCurso.siguienteEstadoConductor)
        assertTrue(condEnCurso.puedeCancelar)
        assertTrue(condEnCurso.puedeNavegarMapa)

        val condFinalizado = TrasladoUiRules.accionesPara("CONDUCTOR", "FINALIZADO")
        assertFalse(condFinalizado.tieneAccionesGestion)
        assertNull(condFinalizado.siguienteEstadoConductor)
        assertFalse(condFinalizado.puedeNavegarMapa)
        assertTrue(condFinalizado.puedeVerQr)

        val condCancelado = TrasladoUiRules.accionesPara("CONDUCTOR", "CANCELADO")
        assertFalse(condCancelado.tieneAccionesGestion)
        assertFalse(condCancelado.puedeNavegarMapa)
        assertFalse(condCancelado.puedeVerQr)
    }

    @Test
    fun filtraPorEstadoYConteosPorRolYBuscaPorPasajeroComunaPatenteOVuelo() {
        val t1 = traslado(
            id = 101L,
            estado = "PENDIENTE",
            comunaOrigenId = 1L,
            dirOrigen = "Av. Providencia 1234",
            comunaDestinoId = 2L,
            dirDestino = "Aeropuerto Pudahuel",
            numeroVuelo = "LA2401",
            vehiculoId = null,
            conductorId = null
        )
        val t2 = traslado(
            id = 102L,
            estado = "ASIGNADO",
            comunaOrigenId = 3L,
            dirOrigen = "Irarrázaval 500",
            comunaDestinoId = 1L,
            dirDestino = "Costanera Center",
            numeroVuelo = null,
            vehiculoId = 10L,
            conductorId = 8L
        )
        val t3 = traslado(
            id = 103L,
            estado = "CANCELADO",
            comunaOrigenId = 4L,
            dirOrigen = "Alameda 200",
            comunaDestinoId = 2L,
            dirDestino = "Terminal Internacional",
            numeroVuelo = "H2-555",
            vehiculoId = 11L,
            conductorId = 9L
        )
        val todos = listOf(t1, t2, t3)
        val comunas = mapOf(1L to "Providencia", 2L to "Pudahuel", 3L to "Ñuñoa", 4L to "Estación Central")
        val vehiculos = mapOf(10L to "Toyota · Corolla · ABCD12", 11L to "Mercedes · Vito · EFGH34")
        val pasajeros = mapOf(101L to "Sofía Pérez (#1)", 102L to "Martín Díaz (#2)", 103L to "Ana Gómez (#3)")

        // Conteos por rol
        val filtrosSol = TrasladoUiRules.filtrosParaRol("SOLICITANTE")
        val conteosSol = TrasladoUiRules.contarPorFiltroRemoto(todos, filtrosSol, "SOLICITANTE")
        assertEquals(3, conteosSol[FiltroEstadoTraslado.TODOS])
        assertEquals(2, conteosSol[FiltroEstadoTraslado.ACTIVOS]) // PENDIENTE + ASIGNADO
        assertEquals(1, conteosSol[FiltroEstadoTraslado.PENDIENTE])
        assertEquals(1, conteosSol[FiltroEstadoTraslado.ASIGNADO])
        assertEquals(1, conteosSol[FiltroEstadoTraslado.CANCELADO])

        val filtrosCond = TrasladoUiRules.filtrosParaRol("CONDUCTOR")
        val conteosCond = TrasladoUiRules.contarPorFiltroRemoto(listOf(t2, t3), filtrosCond, "CONDUCTOR")
        assertEquals(2, conteosCond[FiltroEstadoTraslado.TODOS])
        assertEquals(1, conteosCond[FiltroEstadoTraslado.ACTIVOS]) // ASIGNADO únicamente
        assertEquals(1, conteosCond[FiltroEstadoTraslado.CANCELADO])

        // Búsqueda sin tildes por comuna ("nunoa" -> "Ñuñoa") y patente ("abcd12")
        val porComunaYPatente = TrasladoUiRules.filtrarTrasladosRemotos(
            traslados = todos,
            filtro = FiltroEstadoTraslado.TODOS,
            consulta = "nunoa abcd12",
            rol = "ADMINISTRADOR",
            pasajerosText = { pasajeros[it.id].orEmpty() },
            comunaNombre = { comunas[it] },
            vehiculoText = { vehiculos[it] }
        )
        assertEquals(listOf(102L), porComunaYPatente.map { it.id })

        // Búsqueda por pasajero sin tildes ("sofia perez") y vuelo ("la2401")
        val porPasajeroYVuelo = TrasladoUiRules.filtrarTrasladosRemotos(
            traslados = todos,
            filtro = FiltroEstadoTraslado.PENDIENTE,
            consulta = "sofia la2401",
            rol = "ADMINISTRADOR",
            pasajerosText = { pasajeros[it.id].orEmpty() },
            comunaNombre = { comunas[it] },
            vehiculoText = { vehiculos[it] }
        )
        assertEquals(listOf(101L), porPasajeroYVuelo.map { it.id })

        // Búsqueda en caché local offline
        val locales = listOf(
            Viaje(
                id = 201L,
                ownerUserId = 8L,
                pasajero = "Carlos Méndez",
                fecha = "2026-11-29",
                hora = "10:00",
                origen = "Ñuñoa",
                destino = "Aeropuerto",
                numeroVuelo = "LA900",
                estado = EstadoViaje.ASIGNADO,
                vehiculoId = 10L
            ),
            Viaje(
                id = 202L,
                ownerUserId = 8L,
                pasajero = "Laura Silva",
                fecha = "2026-11-29",
                hora = "11:00",
                origen = "Maipú",
                destino = "Las Condes",
                numeroVuelo = null,
                estado = EstadoViaje.CANCELADO,
                vehiculoId = 11L
            )
        )
        val localFiltrado = TrasladoUiRules.filtrarViajesLocales(
            viajes = locales,
            filtro = FiltroEstadoTraslado.ACTIVOS,
            consulta = "mendez la900",
            rol = "CONDUCTOR",
            vehiculoText = { vehiculos[it] }
        )
        assertEquals(listOf(201L), localFiltrado.map { it.id })
    }

    @Test
    fun resolverDetalleNoResucitaNumeroVueloLimpiadoANullDesdeCacheLocal() {
        val remotoSinVuelo = traslado(
            id = 50L,
            estado = "ASIGNADO",
            comunaOrigenId = 1L,
            dirOrigen = "Nueva Dirección 999",
            comunaDestinoId = 2L,
            dirDestino = "Aeropuerto Nuevo",
            numeroVuelo = null,
            vehiculoId = 10L,
            conductorId = 8L
        )
        val cacheAntiguaConVuelo = Viaje(
            id = 50L,
            ownerUserId = 6L,
            pasajero = "Pasajero #1",
            fecha = "2026-11-29",
            hora = "09:00",
            origen = "Dirección Vieja",
            destino = "Destino Viejo",
            numeroVuelo = "LA-VIEJO",
            estado = EstadoViaje.PENDIENTE,
            conductor = "Conductor #1",
            conductorId = 1L,
            vehiculoId = 1L
        )

        val detalleOnline = TrasladoUiRules.resolverDetalleTraslado(
            traslado = remotoSinVuelo,
            viajeLocal = cacheAntiguaConVuelo,
            direccionConComuna = { dir, _ -> dir.orEmpty() },
            descripcionPasajeros = { "Pasajero #1" },
            descripcionConductor = { id -> id?.let { "Conductor #$it" } ?: "Sin asignar" },
            descripcionVehiculo = { id -> id?.let { "Vehículo #$it" } ?: "Sin asignar" }
        )

        assertNull("Al limpiar numeroVuelo a null en remoto no debe caer al valor antiguo de caché", detalleOnline.numeroVuelo)
        assertEquals("ASIGNADO", detalleOnline.estado)
        assertEquals("Nueva Dirección 999", detalleOnline.origenDisplay)
        assertEquals("Conductor #8", detalleOnline.conductor)
        assertEquals("Vehículo #10", detalleOnline.vehiculo)
        assertFalse(detalleOnline.desdeCacheOffline)

        // Cuando no hay dato remoto (offline), sí utiliza el registro local de caché
        val detalleOffline = TrasladoUiRules.resolverDetalleTraslado(
            traslado = null,
            viajeLocal = cacheAntiguaConVuelo,
            direccionConComuna = { dir, _ -> dir.orEmpty() },
            descripcionPasajeros = { "Pasajero #1" },
            descripcionConductor = { id -> id?.let { "Conductor #$it" } ?: "Sin asignar" },
            descripcionVehiculo = { id -> id?.let { "Vehículo #$it" } ?: "Sin asignar" }
        )
        assertEquals("LA-VIEJO", detalleOffline.numeroVuelo)
        assertTrue(detalleOffline.desdeCacheOffline)
    }

    @Test
    fun reconciliaTrasladoActualizadoEnListaConservandoOrdenYActualizandoCampos() {
        val original1 = traslado(1L, "PENDIENTE", 1L, "A", 2L, "B", "LA100", null, null)
        val original2 = traslado(2L, "ASIGNADO", 1L, "C", 2L, "D", "LA200", 10L, 8L)
        val editado2 = original2.copy(
            origen = UbicacionResponseDto(1L, 3L, "Nueva C"),
            numeroVuelo = null,
            estado = "CANCELADO"
        )

        val actualizada = TrasladoUiRules.reconciliarTrasladoEnLista(listOf(original1, original2), editado2)
        assertEquals(listOf(1L, 2L), actualizada.map { it.id })
        assertNull(actualizada[1].numeroVuelo)
        assertEquals("CANCELADO", actualizada[1].estadoSeguro)
        assertEquals("Nueva C", actualizada[1].origen?.direccionSegura)

        // Si el traslado es nuevo, se agrega al inicio
        val nuevo3 = traslado(3L, "PENDIENTE", 1L, "E", 2L, "F", null, null, null)
        val conNuevo = TrasladoUiRules.reconciliarTrasladoEnLista(actualizada, nuevo3)
        assertEquals(listOf(3L, 1L, 2L), conNuevo.map { it.id })

        // Eliminación ante 404 conserva el resto de la lista intacta
        val sinUno = TrasladoUiRules.eliminarTrasladoDeLista(conNuevo, 1L)
        assertEquals(listOf(3L, 2L), sinUno.map { it.id })
    }

    @Test
    fun reglasDeErrorYModoOfflineMantienenAccionesYMensajesClaros() {
        assertTrue(TrasladoUiRules.requiereRefrescoServidorTrasError(409))
        assertTrue(TrasladoUiRules.requiereRefrescoServidorTrasError(404))
        assertFalse(TrasladoUiRules.requiereRefrescoServidorTrasError(400))
        assertFalse(TrasladoUiRules.requiereRefrescoServidorTrasError(403))

        val msg409 = TrasladoUiRules.formatearMensajeErrorNegocio(
            codigoHttp = 409,
            mensajeServidor = "El traslado ya fue cancelado.",
            esMutacionTraslado = true
        )
        assertTrue(msg409.contains("El traslado ya fue cancelado."))
        assertTrue(msg409.contains("actualizó", ignoreCase = true))

        assertEquals(
            "El traslado ya no existe o dejó de estar disponible.",
            TrasladoUiRules.formatearMensajeErrorNegocio(404, "")
        )
        assertEquals(
            "No tienes permisos para realizar esta acción.",
            TrasladoUiRules.formatearMensajeErrorNegocio(403, "")
        )
        assertTrue(
            TrasladoUiRules.formatearMensajeErrorNegocio(429, "").contains("Demasiadas solicitudes")
        )

        // En modo offline, el conductor conserva mapa y QR pero no puede mutar estado ni cancelar
        val condOffline = TrasladoUiRules.accionesEfectivas("CONDUCTOR", "ASIGNADO", modoOffline = true)
        assertFalse(condOffline.puedeIniciarViaje)
        assertFalse(condOffline.puedeFinalizarViaje)
        assertFalse(condOffline.puedeCancelar)
        assertNull(condOffline.siguienteEstadoConductor)
        assertTrue(condOffline.puedeNavegarMapa)
        assertTrue(condOffline.puedeVerQr)

        val adminOffline = TrasladoUiRules.accionesEfectivas("ADMINISTRADOR", "PENDIENTE", modoOffline = true)
        assertFalse(adminOffline.tieneAccionesGestion)
        assertTrue(adminOffline.puedeNavegarMapa)
    }

    private fun traslado(
        id: Long,
        estado: String,
        comunaOrigenId: Long,
        dirOrigen: String,
        comunaDestinoId: Long,
        dirDestino: String,
        numeroVuelo: String?,
        vehiculoId: Long?,
        conductorId: Long?
    ) = TrasladoResponse(
        id = id,
        solicitanteId = 7L,
        conductorId = conductorId,
        vehiculoId = vehiculoId,
        origen = UbicacionResponseDto(1L, comunaOrigenId, dirOrigen),
        destino = UbicacionResponseDto(2L, comunaDestinoId, dirDestino),
        fechaHoraViaje = "2026-11-29T10:00:00-03:00",
        fechaHoraTerminoEstimado = "2026-11-29T11:00:00-03:00",
        numeroVuelo = numeroVuelo,
        pasajeroIds = listOf(1L),
        estado = estado
    )
}
