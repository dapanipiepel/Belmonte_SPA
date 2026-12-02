package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.aViaje
import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.*
import com.example.proyectobelmonte1.data.ruta.Coordenadas
import com.example.proyectobelmonte1.data.ruta.EstimacionRuta
import com.example.proyectobelmonte1.data.ruta.FuenteEstimacionRuta
import com.example.proyectobelmonte1.data.ruta.RutaTarifaCalculator
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.math.BigDecimal

class RutaTarifaCalculatorTest {

    private val gson = Gson()

    @Test
    fun calculaDistanciaYTiempoDesdeCoordenadasProvidenciaAeropuerto() {
        val providencia = Coordenadas(-33.4262, -70.6128)
        val aeropuertoScl = Coordenadas(-33.3930, -70.7858)

        val estimacion = RutaTarifaCalculator.estimarRutaDesdeCoordenadas(
            origen = providencia,
            destino = aeropuertoScl,
            tipoVehiculo = "SEDAN"
        )

        assertEquals(FuenteEstimacionRuta.COORDENADAS_ESTIMADAS, estimacion.fuente)
        assertTrue("Distancia esperada entre 18 y 25 km, fue ${estimacion.distanciaKm}", estimacion.distanciaKm in 18.0..25.0)
        assertTrue("Duración esperada entre 25 y 55 min, fue ${estimacion.duracionMinutos}", estimacion.duracionMinutos in 25..55)
        assertTrue("Monto calculado debe ser mayor a $20.000", estimacion.montoCalculado > BigDecimal("20000"))
        assertEquals(BigDecimal.ZERO, estimacion.montoCalculado.remainder(BigDecimal("100")))
    }

    @Test
    fun aplicaMultiplicadoresPorCategoriaDeVehiculoYTarifaMinima() {
        val minimo = RutaTarifaCalculator.calcularMontoClp(
            distanciaKm = 1.0,
            duracionMinutos = 5,
            tipoVehiculo = "SEDAN"
        )
        assertEquals(BigDecimal("8000"), minimo)

        val sedan = RutaTarifaCalculator.calcularMontoClp(20.0, 30, "Sedán Ejecutivo")
        val suv = RutaTarifaCalculator.calcularMontoClp(20.0, 30, "SUV")
        val van = RutaTarifaCalculator.calcularMontoClp(20.0, 30, "Van")
        val minibus = RutaTarifaCalculator.calcularMontoClp(20.0, 30, "Minibús")

        assertTrue("SUV ($suv) debe costar más que Sedán ($sedan)", suv > sedan)
        assertTrue("Van ($van) debe costar más que SUV ($suv)", van > suv)
        assertTrue("Minibús ($minibus) debe costar más que Van ($van)", minibus > van)

        val base = EstimacionRuta(
            distanciaKm = 20.0,
            duracionMinutos = 30,
            montoCalculado = sedan,
            fuente = FuenteEstimacionRuta.RUTA_VIAL,
            tipoVehiculoCodigo = "SEDAN"
        )
        val recalculadaVan = RutaTarifaCalculator.recalcularParaVehiculo(base, "Van")
        assertEquals(20.0, recalculadaVan.distanciaKm, 0.001)
        assertEquals(30, recalculadaVan.duracionMinutos)
        assertEquals(van, recalculadaVan.montoCalculado)
    }

    @Test
    fun estimaRutaDesdeHorarioCuandoNoHayCoordenadas() {
        val estMismaComuna = RutaTarifaCalculator.estimarRutaDesdeHorario(
            fechaHoraViaje = "2026-12-10T10:00:00-03:00",
            fechaHoraTerminoEstimado = "2026-12-10T10:30:00-03:00",
            mismaComuna = true,
            tipoVehiculo = "SEDAN"
        )
        val estDistintaComuna = RutaTarifaCalculator.estimarRutaDesdeHorario(
            fechaHoraViaje = "2026-12-10T10:00:00-03:00",
            fechaHoraTerminoEstimado = "2026-12-10T10:30:00-03:00",
            mismaComuna = false,
            tipoVehiculo = "SEDAN"
        )

        assertEquals(FuenteEstimacionRuta.HORARIO_ESTIMADO, estMismaComuna.fuente)
        assertEquals(30, estMismaComuna.duracionMinutos)
        assertTrue(estDistintaComuna.distanciaKm > estMismaComuna.distanciaKm)
        assertTrue(estDistintaComuna.montoCalculado > estMismaComuna.montoCalculado)
    }

    @Test
    fun serializaYDeserializaCamposDeRutaCompatiblesConViajesService() {
        // Sin métricas: Gson omite los nulos para mantener compatibilidad estricta
        val sinMetricas = AsignarTrasladoRequest(conductorId = 7L, vehiculoId = 3L, motivo = null)
        val jsonSin = gson.toJson(sinMetricas)
        assertFalse(jsonSin.contains("distanciaKm"))
        assertFalse(jsonSin.contains("duracionEstimadaMinutos"))
        assertFalse(jsonSin.contains("montoEstimado"))

        // Con métricas rescatadas: se incluyen en los requests de asignación, edición y cierre
        val asignarConRuta = AsignarTrasladoRequest(
            conductorId = 7L,
            vehiculoId = 3L,
            motivo = "Turno mañana",
            distanciaKm = 21.4,
            duracionEstimadaMinutos = 34,
            montoEstimado = BigDecimal("31500")
        )
        val jsonAsignar = gson.toJson(asignarConRuta)
        assertTrue(jsonAsignar.contains("\"distanciaKm\":21.4"))
        assertTrue(jsonAsignar.contains("\"duracionEstimadaMinutos\":34"))
        assertTrue(jsonAsignar.contains("\"montoEstimado\":31500"))

        val finalizarConRuta = CambiarEstadoTrasladoRequest(
            estado = "FINALIZADO",
            motivo = null,
            distanciaKm = 21.4,
            duracionEstimadaMinutos = 34,
            montoEstimado = BigDecimal("31500")
        )
        val jsonFin = gson.toJson(finalizarConRuta)
        assertTrue(jsonFin.contains("\"estado\":\"FINALIZADO\""))
        assertTrue(jsonFin.contains("\"distanciaKm\":21.4"))
        assertTrue(jsonFin.contains("\"montoEstimado\":31500"))

        // Deserialización de respuesta del servidor si viajes-service retorna monto/ruta
        val respJson = """
            {
              "id": 88,
              "estado": "FINALIZADO",
              "distanciaKm": 22.8,
              "duracionEstimadaMinutos": 36,
              "montoCalculado": 33200,
              "fuenteRuta": "SERVIDOR"
            }
        """.trimIndent()
        val resp = gson.fromJson(respJson, TrasladoResponse::class.java)
        assertEquals(22.8, resp.distanciaKm ?: 0.0, 0.001)
        assertEquals(36, resp.duracionEstimadaMinutos)
        assertEquals(BigDecimal("33200"), resp.montoCalculado)
        assertEquals(BigDecimal("33200"), resp.montoVigente)

        val viaje = resp.aViaje(ownerUserId = 10L)
        assertEquals(22.8, viaje.distanciaKm ?: 0.0, 0.001)
        assertEquals(36, viaje.duracionEstimadaMinutos)
        assertEquals(33200.0, viaje.montoCalculado ?: 0.0, 0.001)
        assertEquals("SERVIDOR", viaje.fuenteRuta)
    }

    @Test
    fun estadoCobroViajeReflejaCicloCompletoDeCobro() {
        assertEquals("Tarifa estimada según ruta", TrasladoUiRules.estadoCobroViaje("PENDIENTE", null))
        assertEquals("Asignado · Tarifa calculada", TrasladoUiRules.estadoCobroViaje("ASIGNADO", null))
        assertEquals("En curso · Cobro pendiente", TrasladoUiRules.estadoCobroViaje("EN_CURSO", null))
        assertEquals("Viaje finalizado · Pendiente de cobro", TrasladoUiRules.estadoCobroViaje("FINALIZADO", null))
        assertEquals(
            "Pagado · Boleta BOL-2026-000501",
            TrasladoUiRules.estadoCobroViaje("FINALIZADO", "APROBADO", "BOL-2026-000501")
        )
        assertEquals(
            "Pago rechazado · Pendiente de reintento",
            TrasladoUiRules.estadoCobroViaje("FINALIZADO", "RECHAZADO", null)
        )
        assertEquals("Cancelado · Sin cobro", TrasladoUiRules.estadoCobroViaje("CANCELADO", null))
    }

    @Test
    fun viajeRepositoryEnviaMetricasDeRutaEnAsignarYFinalizarYPersisteEnCacheAislada() = runBlocking {
        val dao = InMemoryViajeDao()
        dao.insertarViaje(
            Viaje(
                id = 55L,
                ownerUserId = 10L,
                pasajero = "Pasajero #1",
                fecha = "2026-12-01",
                hora = "10:00",
                origen = "Providencia",
                destino = "Aeropuerto",
                estado = EstadoViaje.PENDIENTE
            )
        )
        dao.insertarViaje(
            Viaje(
                id = 55L,
                ownerUserId = 99L,
                pasajero = "Otro",
                fecha = "2026-12-01",
                hora = "10:00",
                origen = "Providencia",
                destino = "Aeropuerto",
                estado = EstadoViaje.PENDIENTE
            )
        )

        var reqAsignar: AsignarTrasladoRequest? = null
        var reqEstado: CambiarEstadoTrasladoRequest? = null

        val api = object : StubApiService() {
            override suspend fun asignarTraslado(
                id: Long,
                idempotencyKey: String,
                request: AsignarTrasladoRequest
            ): Response<TrasladoResponse> {
                reqAsignar = request
                return Response.success(
                    TrasladoResponse(
                        id = id,
                        conductorId = request.conductorId,
                        vehiculoId = request.vehiculoId,
                        estado = "ASIGNADO"
                    )
                )
            }

            override suspend fun cambiarEstadoTraslado(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoTrasladoRequest
            ): Response<TrasladoResponse> {
                reqEstado = request
                return Response.success(
                    TrasladoResponse(
                        id = id,
                        estado = request.estado
                    )
                )
            }
        }

        val repo = ViajeRepository(viajeDao = dao, apiService = api, ownerUserIdProvider = { 10L })

        val resAsig = repo.asignarTraslado(
            trasladoId = 55L,
            conductorId = 7L,
            vehiculoId = 2L,
            motivo = "Asignado",
            distanciaKm = 20.5,
            duracionEstimadaMinutos = 32,
            montoEstimado = BigDecimal("30200")
        )
        assertTrue(resAsig is Resultado.Exito)
        assertNotNull(reqAsignar)
        assertEquals(20.5, reqAsignar?.distanciaKm ?: 0.0, 0.001)
        assertEquals(32, reqAsignar?.duracionEstimadaMinutos)
        assertEquals(BigDecimal("30200"), reqAsignar?.montoEstimado)

        val resFin = repo.cambiarEstado(
            trasladoId = 55L,
            nuevoEstado = EstadoViaje.FINALIZADO.name,
            distanciaKm = 20.5,
            duracionEstimadaMinutos = 32,
            montoEstimado = BigDecimal("30200")
        )
        assertTrue(resFin is Resultado.Exito)
        assertEquals("FINALIZADO", reqEstado?.estado)
        assertEquals(20.5, reqEstado?.distanciaKm ?: 0.0, 0.001)
        assertEquals(32, reqEstado?.duracionEstimadaMinutos)
        assertEquals(BigDecimal("30200"), reqEstado?.montoEstimado)

        repo.actualizarEstimacionRutaLocal(
            trasladoId = 55L,
            estimacion = EstimacionRuta(
                distanciaKm = 20.5,
                duracionMinutos = 32,
                montoCalculado = BigDecimal("30200"),
                fuente = FuenteEstimacionRuta.RUTA_VIAL,
                origenCoords = Coordenadas(-33.4262, -70.6128),
                destinoCoords = Coordenadas(-33.3930, -70.7858)
            ),
            ownerUserId = 10L
        )

        val cache10 = dao.obtenerViajePorId(10L, 55L)
        val cache99 = dao.obtenerViajePorId(99L, 55L)
        assertEquals(20.5, cache10?.distanciaKm ?: 0.0, 0.001)
        assertEquals(32, cache10?.duracionEstimadaMinutos)
        assertEquals(30200.0, cache10?.montoCalculado ?: 0.0, 0.001)
        assertEquals("RUTA_VIAL", cache10?.fuenteRuta)
        assertNull("Aislamiento por ownerUserId", cache99?.distanciaKm)
    }

    private class InMemoryViajeDao : ViajeDao {
        private val items = mutableMapOf<Pair<Long, Long>, Viaje>()
        override suspend fun insertarViaje(viaje: Viaje): Long {
            items[viaje.ownerUserId to viaje.id] = viaje
            return viaje.id
        }
        override suspend fun insertarViajes(viajes: List<Viaje>) {
            viajes.forEach { items[it.ownerUserId to it.id] = it }
        }
        override suspend fun obtenerViajes(ownerUserId: Long): List<Viaje> =
            items.values.filter { it.ownerUserId == ownerUserId }
        override suspend fun obtenerViajesPorEstado(ownerUserId: Long, estado: EstadoViaje): List<Viaje> =
            items.values.filter { it.ownerUserId == ownerUserId && it.estado == estado }
        override suspend fun obtenerViajePorId(ownerUserId: Long, id: Long): Viaje? =
            items[ownerUserId to id]
        override suspend fun actualizarViaje(viaje: Viaje) {
            items[viaje.ownerUserId to viaje.id] = viaje
        }
        override suspend fun eliminarViaje(viaje: Viaje) {
            items.remove(viaje.ownerUserId to viaje.id)
        }
        override suspend fun eliminarViajesDeUsuario(ownerUserId: Long) {
            items.keys.removeAll { it.first == ownerUserId }
        }
        override suspend fun eliminarTodosViajes() {
            items.clear()
        }
        override suspend fun actualizarReputacionConductor(
            ownerUserId: Long,
            conductorId: Long,
            promedio: Double?,
            total: Int?
        ) = Unit
    }

    private open class StubApiService : ApiService {
        override suspend fun login(request: LoginRequest): Response<AuthResponse> = TODO()
        override suspend fun renovarSesion(): Response<AuthResponse> = TODO()
        override suspend fun logout(): Response<MensajeResponse> = TODO()
        override suspend fun obtenerSesionesPropias(): Response<SesionesResponse> = TODO()
        override suspend fun revocarOtrasSesiones(): Response<RevocarOtrasSesionesResponse> = TODO()
        override suspend fun revocarSesionPropia(sesionId: String): Response<RevocarSesionResponse> = TODO()
        override suspend fun activarCuenta(request: ActivarCuentaRequest): Response<MensajeResponse> = TODO()
        override suspend fun solicitarRecuperacion(request: SolicitarRecuperacionRequest): Response<MensajeResponse> = TODO()
        override suspend fun cambiarPasswordRecuperacion(request: CambiarPasswordRecuperacionRequest): Response<MensajeResponse> = TODO()
        override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> = TODO()
        override suspend fun obtenerConductores(): Response<List<ConductorDto>> = TODO()
        override suspend fun obtenerRoles(): Response<List<RolDto>> = TODO()
        override suspend fun crearUsuarioDirecto(request: CrearUsuarioDirectoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarEstadoUsuario(id: Long, idempotencyKey: String, request: CambiarEstadoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarRolUsuario(id: Long, idempotencyKey: String, request: CambiarRolUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun asignarEmpresaUsuario(id: Long, request: AsignarEmpresaUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun consultarOperacionCambioUsuario(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerSesionesUsuarioAdmin(id: Long): Response<SesionesUsuarioAdminResponse> = TODO()
        override suspend fun revocarSesionUsuarioAdmin(id: Long, sesionId: String): Response<RevocarSesionUsuarioAdminResponse> = TODO()
        override suspend fun revocarTodasSesionesUsuarioAdmin(id: Long): Response<RevocarSesionesUsuarioResponse> = TODO()
        override suspend fun enviarCorreoPrueba(request: CorreoPruebaRequest): Response<CorreoPruebaResponse> = TODO()
        override suspend fun obtenerPersonas(q: String?, nombre: String?, email: String?, documento: String?, paisDocumentoId: Long?, tipoDocumentoId: Long?, conUsuario: Boolean?, pagina: Int?, tamano: Int?): Response<JsonElement> = TODO()
        override suspend fun obtenerPersonaPorId(id: Long): Response<PersonaDetalleDto> = TODO()
        override suspend fun crearPersona(request: CrearPersonaRequest): Response<PersonaDetalleDto> = TODO()
        override suspend fun obtenerInvitaciones(personaId: Long?): Response<List<InvitacionDto>> = TODO()
        override suspend fun crearInvitacion(request: CrearInvitacionRequest): Response<CrearInvitacionResponse> = TODO()
        override suspend fun revocarInvitacion(id: Long): Response<RevocarInvitacionResponse> = TODO()
        override suspend fun revocarInvitacionesPersona(personaId: Long): Response<RevocarInvitacionesPersonaResponse> = TODO()
        override suspend fun obtenerComunas(): Response<List<ComunaDto>> = TODO()
        override suspend fun obtenerPaises(): Response<List<PaisDto>> = TODO()
        override suspend fun obtenerTiposDocumento(): Response<List<TipoDocumentoDto>> = TODO()
        override suspend fun obtenerEmpresas(q: String?, soloActivas: Boolean?): Response<List<EmpresaResumenDto>> = TODO()
        override suspend fun obtenerEmpresasAdmin(q: String?, rut: String?, razonSocial: String?, soloActivas: Boolean?, pagina: Int?, tamano: Int?): Response<JsonElement> = TODO()
        override suspend fun obtenerEmpresaPorId(id: Long): Response<EmpresaDetalleDto> = TODO()
        override suspend fun crearEmpresa(idempotencyKey: String, request: EmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun actualizarEmpresa(id: Long, idempotencyKey: String, request: EmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun cambiarEstadoEmpresa(id: Long, idempotencyKey: String, request: CambiarEstadoEmpresaRequest): Response<EmpresaDetalleDto> = TODO()
        override suspend fun consultarOperacionEmpresa(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun crearPasajero(idempotencyKey: String, request: CrearPasajeroRequest): Response<PasajeroDto> = TODO()
        override suspend fun consultarOperacionPasajero(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun buscarPasajeros(request: BusquedaPasajeroRequest): Response<BusquedaPasajeroResponse> = TODO()
        override suspend fun obtenerVehiculos(soloActivos: Boolean?): Response<List<VehiculoResponse>> = TODO()
        override suspend fun obtenerVehiculoPorId(id: Long): Response<VehiculoResponse> = TODO()
        override suspend fun crearVehiculo(request: VehiculoRequest): Response<VehiculoResponse> = TODO()
        override suspend fun cambiarEstadoVehiculo(id: Long, idempotencyKey: String, request: CambiarEstadoRequest): Response<VehiculoResponse> = TODO()
        override suspend fun consultarEstadoOperacionVehiculo(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerTiposVehiculo(): Response<List<TipoVehiculoDto>> = TODO()
        override suspend fun obtenerMarcasVehiculo(): Response<List<MarcaVehiculoDto>> = TODO()
        override suspend fun obtenerModelosVehiculo(): Response<List<ModeloVehiculoDto>> = TODO()
        override suspend fun crearTraslado(idempotencyKey: String, request: CrearTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> = TODO()
        override suspend fun obtenerTrasladosPendientes(): Response<List<TrasladoResponse>> = TODO()
        override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> = TODO()
        override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> = TODO()
        override suspend fun asignarTraslado(id: Long, idempotencyKey: String, request: AsignarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun editarRutaTraslado(id: Long, idempotencyKey: String, request: EditarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun cambiarEstadoTraslado(id: Long, idempotencyKey: String, request: CambiarEstadoTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun cancelarTraslado(id: Long, idempotencyKey: String, request: CancelarTrasladoRequest): Response<TrasladoResponse> = TODO()
        override suspend fun consultarOperacionTraslado(tipo: String, clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerClavesQr(): Response<QrJwksResponse> = TODO()
        override suspend fun emitirQrTraslado(id: Long): Response<EmitirQrResponse> = TODO()
        override suspend fun verificarQrTraslado(id: Long, request: VerificarQrRequest): Response<VerificarQrResponse> = TODO()
        override suspend fun registrarDispositivo(request: RegistrarDispositivoRequest): Response<MensajeResponse> = TODO()
        override suspend fun desregistrarDispositivo(request: RegistrarDispositivoRequest): Response<MensajeResponse> = TODO()
        override suspend fun iniciarPagoWebpay(request: IniciarWebpayRequest): Response<IniciarWebpayResponse> = TODO()
        override suspend fun confirmarPagoWebpay(request: ConfirmarWebpayRequest): Response<ConfirmarWebpayResponse> = TODO()
        override suspend fun evaluarTraslado(id: Long, request: EvaluarTrasladoRequest): Response<EvaluacionTrasladoResponse> = TODO()
    }
}
