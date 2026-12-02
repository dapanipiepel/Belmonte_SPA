package com.example.proyectobelmonte1

import android.app.Application
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.ViewModel
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.local.EstadoViajeConverter
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.di.AppContainer
import com.example.proyectobelmonte1.di.BelmonteViewModelFactory
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.ui.theme.BelmonteDarkColorScheme
import com.example.proyectobelmonte1.ui.theme.BelmonteLightColorScheme
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class P42ConsistencyAndDiTest {

    private val gson = Gson()

    @Test
    fun catalogoRepositoryAnte502ConsultaOperacionPasajeroYConservaClaveEnNoDisponible() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-pas-502" }
        val clavesEnviadas = mutableListOf<String>()
        var intentos = 0

        val api = object : StubApiService() {
            override suspend fun crearPasajero(
                idempotencyKey: String,
                request: CrearPasajeroRequest
            ): Response<PasajeroDto> {
                clavesEnviadas.add(idempotencyKey)
                intentos++
                return if (intentos == 1) {
                    Response.error(502, """{"error":"Bad Gateway"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success(201, pasajeroEjemplo(44L))
                }
            }

            override suspend fun consultarOperacionPasajero(clave: String): Response<OperacionEstadoResponse> {
                assertEquals("clave-pas-502", clave)
                return Response.success(OperacionEstadoResponse(estado = "NO_DISPONIBLE"))
            }
        }

        val repo = CatalogoRepository(api, keyStore, gson)
        val req = crearPasajeroRequestEjemplo()

        val res1 = repo.crearPasajero(req)
        assertTrue("502 + NO_DISPONIBLE debe devolver ResultadoIncierto", res1 is Resultado.ResultadoIncierto)

        val res2 = repo.crearPasajero(req)
        assertTrue(res2 is Resultado.Exito)
        assertEquals(44L, (res2 as Resultado.Exito).datos.idPasajero)
        assertEquals(listOf("clave-pas-502", "clave-pas-502"), clavesEnviadas)
    }

    @Test
    fun catalogoRepositoryAnte504ResuelveOperacionCompletada() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-pas-504" }
        val pasajeroJson = JsonParser.parseString(gson.toJson(pasajeroEjemplo(77L)))

        val api = object : StubApiService() {
            override suspend fun crearPasajero(
                idempotencyKey: String,
                request: CrearPasajeroRequest
            ): Response<PasajeroDto> {
                return Response.error(504, """{"error":"Gateway Timeout"}""".toResponseBody("application/json".toMediaType()))
            }

            override suspend fun consultarOperacionPasajero(clave: String): Response<OperacionEstadoResponse> {
                assertEquals("clave-pas-504", clave)
                return Response.success(
                    OperacionEstadoResponse(
                        estado = "COMPLETADA",
                        codigo = 201,
                        resultado = pasajeroJson
                    )
                )
            }
        }

        val repo = CatalogoRepository(api, keyStore, gson)
        val res = repo.crearPasajero(crearPasajeroRequestEjemplo())
        assertTrue(res is Resultado.Exito)
        assertEquals(77L, (res as Resultado.Exito).datos.idPasajero)
    }

    @Test
    fun vehiculoRepositoryAnte502Y504ConsultaOperacionEstadoYConservaClave() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-veh-504" }
        val clavesEnviadas = mutableListOf<String>()
        var intento = 0

        val api = object : StubApiService() {
            override suspend fun cambiarEstadoVehiculo(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoRequest
            ): Response<VehiculoResponse> {
                clavesEnviadas.add(idempotencyKey)
                intento++
                return when (intento) {
                    1 -> Response.error(502, """{"error":"Bad Gateway"}""".toResponseBody("application/json".toMediaType()))
                    else -> Response.error(504, """{"error":"Gateway Timeout"}""".toResponseBody("application/json".toMediaType()))
                }
            }

            override suspend fun consultarEstadoOperacionVehiculo(clave: String): Response<OperacionEstadoResponse> {
                assertEquals("clave-veh-504", clave)
                return if (intento == 1) {
                    Response.success(OperacionEstadoResponse(estado = "PENDIENTE"))
                } else {
                    val vehJson = JsonParser.parseString(gson.toJson(vehiculoEjemplo(9L, activo = false)))
                    Response.success(
                        OperacionEstadoResponse(
                            estado = "COMPLETADA",
                            codigo = 200,
                            resultado = vehJson
                        )
                    )
                }
            }
        }

        val repo = VehiculoRepository(api, keyStore, gson)
        val res1 = repo.cambiarEstadoVehiculo(9L, activo = false)
        assertTrue("502 + PENDIENTE debe devolver OperacionPendiente", res1 is Resultado.OperacionPendiente)

        val res2 = repo.cambiarEstadoVehiculo(9L, activo = false)
        assertTrue("504 + COMPLETADA debe resolver Exito", res2 is Resultado.Exito)
        assertEquals(false, (res2 as Resultado.Exito).datos.activo)
        assertEquals(listOf("clave-veh-504", "clave-veh-504"), clavesEnviadas)
    }

    @Test
    fun estadoViajeConverterValidaEstadosYUsaFallbackSeguroAnteValoresDesconocidos() {
        val converter = EstadoViajeConverter()

        assertEquals(EstadoViaje.PENDIENTE, converter.toEstadoViaje("PENDIENTE"))
        assertEquals(EstadoViaje.ASIGNADO, converter.toEstadoViaje(" asignado "))
        assertEquals(EstadoViaje.EN_CURSO, converter.toEstadoViaje("en_curso"))
        assertEquals(EstadoViaje.FINALIZADO, converter.toEstadoViaje("FINALIZADO"))
        assertEquals(EstadoViaje.CANCELADO, converter.toEstadoViaje("cancelado"))

        assertEquals(EstadoViaje.PENDIENTE, converter.toEstadoViaje(null))
        assertEquals(EstadoViaje.PENDIENTE, converter.toEstadoViaje(""))
        assertEquals(EstadoViaje.PENDIENTE, converter.toEstadoViaje("   "))
        assertEquals(EstadoViaje.PENDIENTE, converter.toEstadoViaje("ESTADO_FUTURO_DESCONOCIDO"))
        assertEquals("EN_CURSO", converter.fromEstadoViaje(EstadoViaje.EN_CURSO))
    }

    @Test
    fun temaClaroTienePaletaDiferenciadaYContrasteAdecuadoRespectoAlOscuro() {
        assertNotEquals(BelmonteDarkColorScheme.background, BelmonteLightColorScheme.background)
        assertNotEquals(BelmonteDarkColorScheme.surface, BelmonteLightColorScheme.surface)
        assertNotEquals(BelmonteDarkColorScheme.onBackground, BelmonteLightColorScheme.onBackground)

        assertTrue("Fondo claro debe ser luminoso", BelmonteLightColorScheme.background.luminance() > 0.8f)
        assertTrue("Panel claro debe ser luminoso", BelmonteLightColorScheme.surface.luminance() > 0.9f)
        assertTrue("Texto sobre fondo claro debe ser oscuro", BelmonteLightColorScheme.onBackground.luminance() < 0.1f)
        assertTrue("Fondo oscuro debe mantenerse oscuro", BelmonteDarkColorScheme.background.luminance() < 0.05f)
    }

    @Test
    fun belmonteViewModelFactoryRechazaViewModelsNoRegistrados() {
        val dummyContainer = object : AppContainer {
            override val sessionManager: SessionManager
                get() = error("No debe evaluarse para ViewModels no registrados")
            override val viajeRepository: ViajeRepository
                get() = error("No debe evaluarse")
            override val vehiculoRepository: VehiculoRepository? = null
            override val catalogoRepository: CatalogoRepository? = null
            override val authRepository: AuthRepository? = null
            override val adminUsuariosRepository: com.example.proyectobelmonte1.data.AdminUsuariosRepository? = null
        }

        class ViewModelDesconocido : ViewModel()

        val factory = BelmonteViewModelFactory(Application(), dummyContainer)
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(ViewModelDesconocido::class.java)
        }
    }

    private fun crearPasajeroRequestEjemplo() = CrearPasajeroRequest(
        nombreCompleto = "Carla Pasajera",
        paisDocumentoId = 1L,
        tipoDocumentoId = 1L,
        numeroDocumento = "12345678-5",
        email = "carla@empresa.cl",
        telefono = "+56911112222",
        empresaId = 3L
    )

    private fun pasajeroEjemplo(id: Long) = PasajeroDto(
        idPasajero = id,
        nombreCompleto = "Carla Pasajera",
        paisDocumentoId = 1L,
        tipoDocumentoId = 1L,
        numeroDocumento = "12345678-5",
        email = "carla@empresa.cl",
        telefono = "+56911112222",
        empresaId = 3L,
        empresa = "Empresa Demo"
    )

    private fun vehiculoEjemplo(id: Long, activo: Boolean) = VehiculoResponse(
        id = id,
        tipoId = 1L,
        tipo = "VAN",
        marcaId = 1L,
        marca = "Hyundai",
        modeloId = 1L,
        modelo = "Staria",
        patente = "ABCD12",
        anio = 2025,
        color = "Negro",
        capacidadPasajeros = 8,
        activo = activo
    )

    private open class StubApiService : ApiService {
        override suspend fun obtenerConductores(): Response<List<ConductorDto>> = Response.success(emptyList())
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
        override suspend fun obtenerRoles(): Response<List<com.example.proyectobelmonte1.data.remote.dto.RolDto>> = TODO()
        override suspend fun crearUsuarioDirecto(request: com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarEstadoUsuario(id: Long, idempotencyKey: String, request: CambiarEstadoRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun cambiarRolUsuario(id: Long, idempotencyKey: String, request: com.example.proyectobelmonte1.data.remote.dto.CambiarRolUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun asignarEmpresaUsuario(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest): Response<UsuarioAuthDto> = TODO()
        override suspend fun consultarOperacionCambioUsuario(clave: String): Response<OperacionEstadoResponse> = TODO()
        override suspend fun obtenerSesionesUsuarioAdmin(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.SesionesUsuarioAdminResponse> = TODO()
        override suspend fun revocarSesionUsuarioAdmin(id: Long, sesionId: String): Response<com.example.proyectobelmonte1.data.remote.dto.RevocarSesionUsuarioAdminResponse> = TODO()
        override suspend fun revocarTodasSesionesUsuarioAdmin(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.RevocarSesionesUsuarioResponse> = TODO()
        override suspend fun enviarCorreoPrueba(request: com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaRequest): Response<com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaResponse> = TODO()
        override suspend fun obtenerPersonas(q: String?, nombre: String?, email: String?, documento: String?, paisDocumentoId: Long?, tipoDocumentoId: Long?, conUsuario: Boolean?, pagina: Int?, tamano: Int?): Response<com.google.gson.JsonElement> = TODO()
        override suspend fun obtenerPersonaPorId(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto> = TODO()
        override suspend fun crearPersona(request: com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest): Response<com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto> = TODO()
        override suspend fun obtenerInvitaciones(personaId: Long?): Response<List<com.example.proyectobelmonte1.data.remote.dto.InvitacionDto>> = TODO()
        override suspend fun crearInvitacion(request: com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionRequest): Response<com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionResponse> = TODO()
        override suspend fun revocarInvitacion(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionResponse> = TODO()
        override suspend fun revocarInvitacionesPersona(personaId: Long): Response<com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionesPersonaResponse> = TODO()
        override suspend fun obtenerComunas(): Response<List<ComunaDto>> = TODO()
        override suspend fun obtenerPaises(): Response<List<PaisDto>> = TODO()
        override suspend fun obtenerTiposDocumento(): Response<List<TipoDocumentoDto>> = TODO()
        override suspend fun obtenerEmpresas(q: String?, soloActivas: Boolean?): Response<List<EmpresaResumenDto>> = TODO()
        override suspend fun obtenerEmpresasAdmin(q: String?, rut: String?, razonSocial: String?, soloActivas: Boolean?, pagina: Int?, tamano: Int?): Response<com.google.gson.JsonElement> = TODO()
        override suspend fun obtenerEmpresaPorId(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto> = TODO()
        override suspend fun crearEmpresa(idempotencyKey: String, request: com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto> = TODO()
        override suspend fun actualizarEmpresa(id: Long, idempotencyKey: String, request: com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto> = TODO()
        override suspend fun cambiarEstadoEmpresa(id: Long, idempotencyKey: String, request: com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoEmpresaRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto> = TODO()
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
        override suspend fun obtenerClavesQr(): Response<com.example.proyectobelmonte1.data.remote.dto.QrJwksResponse> = TODO()
        override suspend fun emitirQrTraslado(id: Long): Response<com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse> = TODO()
        override suspend fun verificarQrTraslado(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.VerificarQrRequest): Response<com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse> = TODO()
        override suspend fun registrarDispositivo(request: com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest): Response<MensajeResponse> = Response.success(MensajeResponse("OK"))
        override suspend fun desregistrarDispositivo(request: com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest): Response<MensajeResponse> = Response.success(MensajeResponse("OK"))
        override suspend fun iniciarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayResponse> = TODO()
        override suspend fun confirmarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse> = TODO()
        override suspend fun evaluarTraslado(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.EvaluarTrasladoRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse> = TODO()
    }
}
