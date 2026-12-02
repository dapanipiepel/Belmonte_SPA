package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.local.ViajeDao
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
import okhttp3.ResponseBody
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.UbicacionResponseDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.session.SessionPersistence
import com.example.proyectobelmonte1.data.session.UserSession
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class IdempotencyAndRepositoryTest {

    private val gson = Gson()

    @Test
    fun conservaMismaIdempotencyKeyTras503YNoDisponibleYReintentaConLaMismaClave() = runBlocking {
        val dao = FakeViajeDao()
        val keyStore = IdempotencyKeyStore { "clave-fija-1" }
        val keysEnviadas = mutableListOf<String>()
        var intento = 0

        val api = object : BaseFakeApiService() {
            override suspend fun crearTraslado(
                idempotencyKey: String,
                request: CrearTrasladoRequest
            ): Response<TrasladoResponse> {
                keysEnviadas.add(idempotencyKey)
                intento++
                return if (intento == 1) {
                    Response.error(503, """{"error":"Dependencia no disponible"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success(201, trasladoEjemplo(55L))
                }
            }

            override suspend fun consultarOperacionTraslado(
                tipo: String,
                clave: String
            ): Response<OperacionEstadoResponse> {
                assertEquals("creacion", tipo)
                assertEquals("clave-fija-1", clave)
                return Response.success(OperacionEstadoResponse(estado = "NO_DISPONIBLE"))
            }
        }

        val repo = ViajeRepository(dao, api, keyStore, gson)
        val req = crearTrasladoRequestEjemplo()

        val res1 = repo.crearTraslado(req)
        assertTrue("Ante 503 + NO_DISPONIBLE debe devolver ResultadoIncierto", res1 is Resultado.ResultadoIncierto)

        val res2 = repo.crearTraslado(req)
        assertTrue(res2 is Resultado.Exito)
        assertEquals(listOf("clave-fija-1", "clave-fija-1"), keysEnviadas)
    }

    @Test
    fun anteIoExceptionConsultaOperacionCompletadaYResuelveExitoOErrorDeNegocio() = runBlocking {
        val dao = FakeViajeDao()
        val keyStore = IdempotencyKeyStore { "clave-io-1" }

        val apiCompletadaOk = object : BaseFakeApiService() {
            override suspend fun asignarTraslado(
                id: Long,
                idempotencyKey: String,
                request: AsignarTrasladoRequest
            ): Response<TrasladoResponse> {
                throw IOException("Timeout")
            }

            override suspend fun consultarOperacionTraslado(
                tipo: String,
                clave: String
            ): Response<OperacionEstadoResponse> {
                assertEquals("asignacion", tipo)
                assertEquals("clave-io-1", clave)
                val body = JsonParser.parseString(gson.toJson(trasladoEjemplo(77L)))
                return Response.success(OperacionEstadoResponse("COMPLETADA", 200, body))
            }
        }

        val repoOk = ViajeRepository(dao, apiCompletadaOk, keyStore, gson)
        val resOk = repoOk.asignarTraslado(77L, 15L, 3L)
        assertTrue(resOk is Resultado.Exito)
        assertEquals(77L, (resOk as Resultado.Exito).datos.id)

        val apiCompletada409 = object : BaseFakeApiService() {
            override suspend fun asignarTraslado(
                id: Long,
                idempotencyKey: String,
                request: AsignarTrasladoRequest
            ): Response<TrasladoResponse> {
                throw IOException("Timeout")
            }

            override suspend fun consultarOperacionTraslado(
                tipo: String,
                clave: String
            ): Response<OperacionEstadoResponse> {
                val err = JsonParser.parseString("""{"error":"Conductor ocupado"}""")
                return Response.success(OperacionEstadoResponse("COMPLETADA", 409, err))
            }
        }

        val repo409 = ViajeRepository(dao, apiCompletada409, IdempotencyKeyStore { "clave-io-2" }, gson)
        val res409 = repo409.asignarTraslado(77L, 15L, 3L)
        assertTrue(res409 is Resultado.ErrorNegocio)
        assertEquals(409, (res409 as Resultado.ErrorNegocio).codigo)
        assertEquals("Conductor ocupado", res409.mensaje)
    }

    @Test
    fun vehiculoRepositoryManejaPendienteEn503YFiltraModelosPorMarcaEnCliente() = runBlocking {
        val api = object : BaseFakeApiService() {
            override suspend fun cambiarEstadoVehiculo(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoRequest
            ): Response<VehiculoResponse> {
                return Response.error(503, """{"error":"Resultado incierto"}""".toResponseBody("application/json".toMediaType()))
            }

            override suspend fun consultarEstadoOperacionVehiculo(clave: String): Response<OperacionEstadoResponse> {
                return Response.success(OperacionEstadoResponse(estado = "PENDIENTE"))
            }

            override suspend fun obtenerModelosVehiculo(): Response<List<ModeloVehiculoDto>> {
                return Response.success(
                    listOf(
                        ModeloVehiculoDto(1L, 10L, "HiAce"),
                        ModeloVehiculoDto(2L, 20L, "Sprinter")
                    )
                )
            }
        }

        val repo = VehiculoRepository(api, IdempotencyKeyStore { "clave-veh-1" }, gson)
        val resEstado = repo.cambiarEstadoVehiculo(5L, false)
        assertTrue(resEstado is Resultado.OperacionPendiente)
        assertEquals("clave-veh-1", (resEstado as Resultado.OperacionPendiente).idempotencyKey)

        val resModelos = repo.obtenerModelos(marcaId = 10L)
        assertTrue(resModelos is Resultado.Exito)
        assertEquals(1, (resModelos as Resultado.Exito).datos.size)
        assertEquals("HiAce", resModelos.datos.first().nombre)
    }

    @Test
    fun vehiculoRepositoryPermiteAltaConCatalogosNuevosYCatalogosVacios() = runBlocking {
        var requestCapturado: VehiculoRequest? = null
        val api = object : BaseFakeApiService() {
            override suspend fun obtenerTiposVehiculo(): Response<List<TipoVehiculoDto>> =
                Response.success(emptyList())

            override suspend fun obtenerMarcasVehiculo(): Response<List<MarcaVehiculoDto>> =
                Response.success(emptyList())

            override suspend fun obtenerModelosVehiculo(): Response<List<ModeloVehiculoDto>> =
                Response.success(emptyList())

            override suspend fun crearVehiculo(request: VehiculoRequest): Response<VehiculoResponse> {
                requestCapturado = request
                return Response.success(
                    201,
                    VehiculoResponse(
                        id = 1L,
                        tipoId = 1L,
                        tipo = request.tipo,
                        marcaId = 1L,
                        marca = request.marca,
                        modeloId = 1L,
                        modelo = request.modelo,
                        patente = request.patente,
                        anio = request.anio,
                        color = request.color,
                        capacidadPasajeros = request.capacidadPasajeros,
                        activo = request.activo ?: true
                    )
                )
            }
        }

        val repo = VehiculoRepository(api, IdempotencyKeyStore { "clave-veh-2" }, gson)
        assertEquals(emptyList<TipoVehiculoDto>(), (repo.obtenerTipos() as Resultado.Exito).datos)
        assertEquals(emptyList<MarcaVehiculoDto>(), (repo.obtenerMarcas() as Resultado.Exito).datos)
        assertEquals(emptyList<ModeloVehiculoDto>(), (repo.obtenerModelos() as Resultado.Exito).datos)

        val req = VehiculoRequest(
            tipo = "Minibús Ejecutivo",
            marca = "Toyota",
            modelo = "Hiace GL",
            patente = "ABCD12",
            anio = 2025,
            color = "Blanco",
            capacidadPasajeros = 12,
            activo = true
        )
        val res = repo.crearVehiculo(req)
        assertTrue(res is Resultado.Exito)
        val creado = (res as Resultado.Exito).datos
        assertEquals("Minibús Ejecutivo", creado.tipo)
        assertEquals("Toyota", creado.marca)
        assertEquals("Hiace GL", creado.modelo)
        assertEquals("ABCD12", creado.patente)
        assertEquals(null, requestCapturado?.tipoId)
        assertEquals(null, requestCapturado?.marcaId)
        assertEquals(null, requestCapturado?.modeloId)
        assertEquals("Minibús Ejecutivo", requestCapturado?.tipo)
        assertEquals("Toyota", requestCapturado?.marca)
        assertEquals("Hiace GL", requestCapturado?.modelo)
    }

    @Test
    fun catalogoRepositoryCargaPaisesTiposDocumentoFiltraConductoresYCreaPasajeroConIdempotencia() = runBlocking {
        val clavesEnviadas = mutableListOf<String>()
        val api = object : BaseFakeApiService() {
            override suspend fun obtenerPaises(): Response<List<PaisDto>> =
                Response.success(listOf(PaisDto(6L, "Chile")))

            override suspend fun obtenerTiposDocumento(): Response<List<TipoDocumentoDto>> =
                Response.success(listOf(TipoDocumentoDto(6L, "RUT", "Rol Único Tributario")))

            override suspend fun obtenerConductores(): Response<List<ConductorDto>> =
                Response.success(listOf(ConductorDto(usuarioId = 2L, nombreCompleto = "Cond Activo")))

            override suspend fun crearPasajero(
                idempotencyKey: String,
                request: CrearPasajeroRequest
            ): Response<PasajeroDto> {
                clavesEnviadas.add(idempotencyKey)
                return Response.success(
                    201,
                    PasajeroDto(
                        idPasajero = 99L,
                        nombreCompleto = request.nombreCompleto,
                        empresaId = request.empresaId,
                        empresa = "Belmonte SPA"
                    )
                )
            }
        }

        val repo = CatalogoRepository(api, IdempotencyKeyStore { "clave-pas-1" }, gson)

        val paises = repo.obtenerPaises()
        assertTrue(paises is Resultado.Exito)
        assertEquals("Chile", (paises as Resultado.Exito).datos.single().nombrePais)

        val tiposDoc = repo.obtenerTiposDocumento()
        assertTrue(tiposDoc is Resultado.Exito)
        assertEquals("RUT", (tiposDoc as Resultado.Exito).datos.single().codigoTipo)

        val conductores = repo.obtenerConductoresActivos()
        assertTrue(conductores is Resultado.Exito)
        assertEquals(listOf(2L), (conductores as Resultado.Exito).datos.map { it.usuarioId })

        val creado = repo.crearPasajero(
            CrearPasajeroRequest(
                nombreCompleto = "Sofía Prueba",
                paisDocumentoId = 6L,
                tipoDocumentoId = 6L,
                numeroDocumento = "18.111.222-3",
                email = "sofia@belmonte.cl",
                telefono = "+56911112222",
                empresaId = 1L
            )
        )
        assertTrue(creado is Resultado.Exito)
        assertEquals(99L, (creado as Resultado.Exito).datos.idPasajero)
        assertEquals(listOf("clave-pas-1"), clavesEnviadas)
    }

    @Test
    fun obtenerConductoresActivosLlamaEndpointConductoresYMapeaContratoMinimoSinConsultarUsuarios() = runBlocking {
        var llamoConductores = false
        var llamoUsuarios = false

        val payloadJson = """[{"usuarioId":7,"nombreCompleto":"Conductor Directo"}]"""
        val listType = object : TypeToken<List<ConductorDto>>() {}.type
        val conductoresDeserializados: List<ConductorDto> = gson.fromJson(payloadJson, listType)

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerConductores(): Response<List<ConductorDto>> {
                llamoConductores = true
                return Response.success(conductoresDeserializados)
            }

            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                llamoUsuarios = true
                return Response.success(emptyList())
            }
        }

        val repo = CatalogoRepository(api, IdempotencyKeyStore { "k1" }, gson)
        val res = repo.obtenerConductoresActivos()

        assertTrue(res is Resultado.Exito)
        assertTrue(llamoConductores)
        assertFalse(llamoUsuarios)
        val datos = (res as Resultado.Exito).datos
        assertEquals(listOf(7L), datos.map { it.usuarioId })
        assertEquals("Conductor Directo", datos.first().nombreCompleto)
    }

    @Test
    fun obtenerConductoresActivosNoHaceFallbackAUsuariosCuandoConductoresDevuelveListaVacia() = runBlocking {
        var llamoConductores = false
        var llamoUsuarios = false

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerConductores(): Response<List<ConductorDto>> {
                llamoConductores = true
                return Response.success(emptyList())
            }

            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                llamoUsuarios = true
                return Response.success(
                    listOf(
                        UsuarioAuthDto(
                            idUsuario = 2L,
                            idPersona = 2L,
                            nombreCompleto = "No Debe Usarse",
                            email = "cond2@belmonte.cl",
                            rol = "CONDUCTOR",
                            activo = 1
                        )
                    )
                )
            }
        }

        val repo = CatalogoRepository(api, IdempotencyKeyStore { "k-empty" }, gson)
        val res = repo.obtenerConductoresActivos()

        assertTrue(res is Resultado.Exito)
        assertTrue(llamoConductores)
        assertFalse(llamoUsuarios)
        assertTrue((res as Resultado.Exito).datos.isEmpty())
    }

    @Test
    fun obtenerConductoresActivosNoHaceFallbackAUsuariosCuandoConductoresDevuelveErrorDistintoA404() = runBlocking {
        var llamoConductores = false
        var llamoUsuarios = false

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerConductores(): Response<List<ConductorDto>> {
                llamoConductores = true
                return Response.error(
                    403,
                    """{"mensaje":"Sin permisos para consultar conductores"}"""
                        .toResponseBody("application/json".toMediaType())
                )
            }

            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                llamoUsuarios = true
                return Response.success(emptyList())
            }
        }

        val repo = CatalogoRepository(api, IdempotencyKeyStore { "k-403" }, gson)
        val res = repo.obtenerConductoresActivos()

        assertTrue(res is Resultado.ErrorNegocio)
        assertTrue(llamoConductores)
        assertFalse(llamoUsuarios)
        assertEquals(403, (res as Resultado.ErrorNegocio).codigo)
    }

    @Test
    fun obtenerConductoresActivosHaceFallbackAUsuariosSoloCuandoConductoresDevuelve404() = runBlocking {
        var llamoConductores = false
        var llamoUsuarios = false

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerConductores(): Response<List<ConductorDto>> {
                llamoConductores = true
                return Response.error(404, "Not Found".toResponseBody(null))
            }

            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                llamoUsuarios = true
                return Response.success(
                    listOf(
                        UsuarioAuthDto(1L, 1L, "Admin", "a@b.cl", "ADMINISTRADOR", 1),
                        UsuarioAuthDto(2L, 2L, "Conductor Fallback", "cond2@belmonte.cl", "CONDUCTOR", 1),
                        UsuarioAuthDto(3L, 3L, "Conductor Inactivo", "cond3@belmonte.cl", "CONDUCTOR", 0)
                    )
                )
            }
        }

        val repo = CatalogoRepository(api, IdempotencyKeyStore { "k2" }, gson)
        val res = repo.obtenerConductoresActivos()

        assertTrue(res is Resultado.Exito)
        assertTrue(llamoConductores)
        assertTrue(llamoUsuarios)
        val datos = (res as Resultado.Exito).datos
        assertEquals(listOf(2L), datos.map { it.usuarioId })
        assertEquals("Conductor Fallback", datos.first().nombreCompleto)
    }

    @Test
    fun viajeRepositoryAislaCachePorOwnerUserIdYLimpiaTodoAlCerrarSesion() = runBlocking {
        val dao = FakeViajeDao()
        var usuarioActual = 7L

        val apiUsuario7 = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoEjemplo(10L), trasladoEjemplo(11L)))
        }
        val apiUsuario8 = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoEjemplo(10L)))
        }

        val repo7 = ViajeRepository(dao, apiUsuario7, ownerUserIdProvider = { usuarioActual })
        assertTrue(repo7.obtenerTrasladosRemotos() is Resultado.Exito)
        assertEquals(listOf(10L, 11L), repo7.obtenerViajesLocales().map { it.id }.sorted())

        usuarioActual = 8L
        val repo8 = ViajeRepository(dao, apiUsuario8, ownerUserIdProvider = { usuarioActual })
        // Antes de sincronizar, usuario 8 NO debe ver los viajes del usuario 7
        assertTrue(repo8.obtenerViajesLocales().isEmpty())

        assertTrue(repo8.obtenerTrasladosRemotos() is Resultado.Exito)
        assertEquals(listOf(10L), repo8.obtenerViajesLocales(8L).map { it.id })
        assertEquals(listOf(10L, 11L), repo7.obtenerViajesLocales(7L).map { it.id }.sorted())

        repo8.limpiarCacheLocal()
        assertTrue(repo7.obtenerViajesLocales(7L).isEmpty())
        assertTrue(repo8.obtenerViajesLocales(8L).isEmpty())
    }

    @Test
    fun cacheRoomV3ResisteErroresDeRedYRespuestaVacia200SoloLimpiaOwnerUserIdConsultado() = runBlocking {
        val dao = FakeViajeDao()
        val adminId = 6L
        val solicitanteId = 7L
        val conductorId = 8L

        var modoSolicitante = "CON_DATOS"
        val apiSolicitante = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> = when (modoSolicitante) {
                "CON_DATOS" -> Response.success(listOf(trasladoEjemplo(20L), trasladoEjemplo(21L)))
                "VACIO" -> Response.success(emptyList())
                "ERROR_500" -> Response.error(
                    500,
                    """{"error":"Fallo interno"}""".toResponseBody("application/json".toMediaType())
                )
                else -> throw IOException("Sin red")
            }
        }
        val apiAdmin = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoEjemplo(10L), trasladoEjemplo(20L)))
        }
        val apiConductor = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoEjemplo(30L)))
        }

        val repoAdmin = ViajeRepository(dao, apiAdmin, ownerUserIdProvider = { adminId })
        val repoSol = ViajeRepository(dao, apiSolicitante, ownerUserIdProvider = { solicitanteId })
        val repoCond = ViajeRepository(dao, apiConductor, ownerUserIdProvider = { conductorId })

        assertTrue(repoAdmin.obtenerTrasladosRemotos() is Resultado.Exito)
        assertTrue(repoSol.obtenerTrasladosRemotos() is Resultado.Exito)
        assertTrue(repoCond.obtenerTrasladosRemotos() is Resultado.Exito)

        // Error de red (IOException) preserva la caché de solicitante y no toca a admin ni conductor
        modoSolicitante = "OFFLINE"
        val resOffline = repoSol.obtenerTrasladosRemotos()
        assertTrue(resOffline is Resultado.ErrorRed)
        assertEquals(listOf(20L, 21L), repoSol.obtenerViajesLocales().map { it.id }.sorted())
        assertEquals(listOf(10L, 20L), repoAdmin.obtenerViajesLocales().map { it.id }.sorted())
        assertEquals(listOf(30L), repoCond.obtenerViajesLocales().map { it.id })

        // Error de servidor (500) también preserva la caché local del usuario
        modoSolicitante = "ERROR_500"
        val res500 = repoSol.obtenerTrasladosRemotos()
        assertTrue(res500 is Resultado.ErrorNegocio)
        assertEquals(listOf(20L, 21L), repoSol.obtenerViajesLocales().map { it.id }.sorted())

        // Respuesta 200 con lista vacía ([]) limpia ÚNICAMENTE ownerUserId = solicitanteId
        modoSolicitante = "VACIO"
        val resVacio = repoSol.obtenerTrasladosRemotos()
        assertTrue(resVacio is Resultado.Exito)
        assertTrue(repoSol.obtenerViajesLocales().isEmpty())
        assertEquals(listOf(10L, 20L), repoAdmin.obtenerViajesLocales().map { it.id }.sorted())
        assertEquals(listOf(30L), repoCond.obtenerViajesLocales().map { it.id })

        // Protección contra escrituras huérfanas con ownerUserId <= 0L
        val repoSinSesion = ViajeRepository(dao, apiAdmin, ownerUserIdProvider = { 0L })
        val inserted = repoSinSesion.guardarViajeLocal(
            Viaje(
                id = 999L,
                ownerUserId = 0L,
                pasajero = "Huérfano",
                fecha = "2026-11-29",
                hora = "10:00",
                origen = "A",
                destino = "B"
            )
        )
        assertEquals(-1L, inserted)
        assertTrue(dao.obtenerViajes(0L).isEmpty())
    }

    @Test
    fun editarRutaConNumeroVueloNullYCancelarActualizanCacheRoomV3Consistentemente() = runBlocking {
        val dao = FakeViajeDao()
        val adminId = 6L
        val otroUsuarioId = 8L

        // Sembrar mismo trasladoId para dos usuarios distintos
        val inicial = trasladoEjemplo(40L)
        val api = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(inicial))

            override suspend fun editarRutaTraslado(
                id: Long,
                idempotencyKey: String,
                request: EditarTrasladoRequest
            ): Response<TrasladoResponse> = Response.success(
                inicial.copy(
                    origen = UbicacionResponseDto(1L, request.origen.comunaId, request.origen.direccion),
                    destino = UbicacionResponseDto(2L, request.destino.comunaId, request.destino.direccion),
                    fechaHoraViaje = request.fechaHoraViaje,
                    fechaHoraTerminoEstimado = request.fechaHoraTerminoEstimado,
                    numeroVuelo = request.numeroVuelo
                )
            )

            override suspend fun cancelarTraslado(
                id: Long,
                idempotencyKey: String,
                request: CancelarTrasladoRequest
            ): Response<TrasladoResponse> = Response.success(
                inicial.copy(numeroVuelo = null, estado = "CANCELADO")
            )
        }

        val repoAdmin = ViajeRepository(dao, api, ownerUserIdProvider = { adminId })
        val repoOtro = ViajeRepository(dao, api, ownerUserIdProvider = { otroUsuarioId })

        assertTrue(repoAdmin.obtenerTrasladosRemotos() is Resultado.Exito)
        assertTrue(repoOtro.obtenerTrasladosRemotos() is Resultado.Exito)
        assertEquals("LA2401", repoAdmin.obtenerViajeLocalPorId(40L)?.numeroVuelo)

        // Editar ruta limpiando numeroVuelo a null actualiza Room v3 para admin sin afectar al otro usuario
        val resEdit = repoAdmin.editarRuta(
            40L,
            EditarTrasladoRequest(
                origen = UbicacionRequestDto(2L, "Nueva Av. 500"),
                destino = UbicacionRequestDto(4L, "Aeropuerto Terminal 2"),
                fechaHoraViaje = "2026-11-29T12:00:00-03:00",
                fechaHoraTerminoEstimado = "2026-11-29T13:00:00-03:00",
                numeroVuelo = null,
                motivo = "Limpieza de vuelo"
            )
        )
        assertTrue(resEdit is Resultado.Exito)
        val localAdminEditado = repoAdmin.obtenerViajeLocalPorId(40L)
        assertEquals("Nueva Av. 500", localAdminEditado?.origen)
        assertEquals(null, localAdminEditado?.numeroVuelo)
        assertEquals("LA2401", repoOtro.obtenerViajeLocalPorId(40L)?.numeroVuelo)

        // Cancelar traslado actualiza el estado en caché Room v3
        val resCancel = repoAdmin.cancelarTraslado(40L, "Cancelación operativa")
        assertTrue(resCancel is Resultado.Exito)
        assertEquals(EstadoViaje.CANCELADO, repoAdmin.obtenerViajeLocalPorId(40L)?.estado)
        assertEquals(EstadoViaje.ASIGNADO, repoOtro.obtenerViajeLocalPorId(40L)?.estado)
    }

    @Test
    fun authRepositoryRenuevaRevocaSesionesYFlujosDeCuenta() = runBlocking {
        val persistence = FakeSessionPersistence()
        var renovarDevuelve401 = false

        val api = object : BaseFakeApiService() {
            override suspend fun renovarSesion(): Response<AuthResponse> {
                return if (renovarDevuelve401) {
                    Response.error(401, """{"error":"Sesion revocada"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success(
                        AuthResponse(
                            accessToken = "tok-renovado",
                            tokenType = "Bearer",
                            expiresIn = 43200L,
                            usuario = UsuarioAuthDto(6L, 6L, "Admin", "admin@belmonte.cl", "ADMINISTRADOR", 1)
                        )
                    )
                }
            }

            override suspend fun revocarOtrasSesiones(): Response<RevocarOtrasSesionesResponse> =
                Response.success(RevocarOtrasSesionesResponse("ses-actual", 2))

            override suspend fun revocarSesionPropia(sesionId: String): Response<RevocarSesionResponse> =
                Response.success(RevocarSesionResponse(sesionId, true))

            override suspend fun activarCuenta(request: ActivarCuentaRequest): Response<MensajeResponse> =
                Response.success(MensajeResponse("Cuenta activada"))

            override suspend fun solicitarRecuperacion(request: SolicitarRecuperacionRequest): Response<MensajeResponse> =
                Response.success(202, MensajeResponse("Solicitud recibida"))

            override suspend fun cambiarPasswordRecuperacion(request: CambiarPasswordRecuperacionRequest): Response<MensajeResponse> =
                Response.success(MensajeResponse("Contrasena actualizada"))
        }

        val repo = AuthRepository(api, persistence)

        val renovada = repo.renovarSesion()
        assertTrue(renovada is Resultado.Exito)
        assertEquals("tok-renovado", persistence.actual?.accessToken)

        val revOtras = repo.revocarOtrasSesiones()
        assertTrue(revOtras is Resultado.Exito)
        assertEquals(2, (revOtras as Resultado.Exito).datos.sesionesRevocadas)

        val revUna = repo.revocarSesionPropia("ses-vieja")
        assertTrue(revUna is Resultado.Exito)
        assertTrue((revUna as Resultado.Exito).datos.revocada)

        assertTrue(repo.activarCuenta("tok-inv", "Belmonte2026!") is Resultado.Exito)
        assertTrue(repo.solicitarRecuperacion("admin@belmonte.cl") is Resultado.Exito)
        assertTrue(repo.cambiarPasswordRecuperacion("tok-rec", "Belmonte2026!") is Resultado.Exito)

        // Ante 401 al renovar, debe limpiar la sesión persistida
        renovarDevuelve401 = true
        val exp = repo.renovarSesion()
        assertTrue(exp is Resultado.ErrorNegocio && exp.sesionExpirada)
        assertEquals(null, persistence.actual)
        assertTrue(persistence.cerrarCalls >= 1)
    }

    @Test
    fun mutacionAnte502Y504ConservaIdempotencyKeyYConsultaOperacion() = runBlocking {
        val dao = FakeViajeDao()
        val keyStore = IdempotencyKeyStore { "clave-gw-504" }
        val keysEnviadas = mutableListOf<String>()
        var intento = 0

        val api = object : BaseFakeApiService() {
            override suspend fun cambiarEstadoTraslado(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoTrasladoRequest
            ): Response<TrasladoResponse> {
                keysEnviadas.add(idempotencyKey)
                intento++
                return if (intento == 1) {
                    Response.error(504, """{"error":"Gateway Timeout"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success(trasladoEjemplo(id).copy(estado = "EN_CURSO"))
                }
            }

            override suspend fun consultarOperacionTraslado(
                tipo: String,
                clave: String
            ): Response<OperacionEstadoResponse> {
                assertEquals("estado", tipo)
                assertEquals("clave-gw-504", clave)
                return Response.success(OperacionEstadoResponse(estado = "NO_DISPONIBLE"))
            }
        }

        val repo = ViajeRepository(dao, api, keyStore, gson, ownerUserIdProvider = { 8L })
        val res1 = repo.cambiarEstado(55L, "EN_CURSO")
        assertTrue("Ante 504 + NO_DISPONIBLE debe devolver ResultadoIncierto", res1 is Resultado.ResultadoIncierto)

        val res2 = repo.cambiarEstado(55L, "EN_CURSO")
        assertTrue(res2 is Resultado.Exito)
        assertEquals(listOf("clave-gw-504", "clave-gw-504"), keysEnviadas)
        assertEquals(EstadoViaje.EN_CURSO, repo.obtenerViajeLocalPorId(55L, 8L)?.estado)
    }

    @Test
    fun mutacion404PodaSoloOwnerUserIdActivoY409LimpiaClaveSinCorromperOtrosUsuarios() = runBlocking {
        val dao = FakeViajeDao()
        val keyStore = IdempotencyKeyStore { "clave-mut-${System.nanoTime()}" }
        var codigoMutacion = 404
        val keysRecibidas = mutableListOf<String>()

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoEjemplo(88L)))

            override suspend fun cancelarTraslado(
                id: Long,
                idempotencyKey: String,
                request: CancelarTrasladoRequest
            ): Response<TrasladoResponse> {
                keysRecibidas.add(idempotencyKey)
                return when (codigoMutacion) {
                    404 -> Response.error(
                        404,
                        """{"error":"Traslado no encontrado"}""".toResponseBody("application/json".toMediaType())
                    )
                    else -> Response.error(
                        409,
                        """{"error":"El traslado ya fue finalizado"}""".toResponseBody("application/json".toMediaType())
                    )
                }
            }
        }

        val repoUserA = ViajeRepository(dao, api, keyStore, gson, ownerUserIdProvider = { 10L })
        val repoUserB = ViajeRepository(dao, api, IdempotencyKeyStore(), gson, ownerUserIdProvider = { 20L })

        assertTrue(repoUserA.obtenerTrasladosRemotos() is Resultado.Exito)
        assertTrue(repoUserB.obtenerTrasladosRemotos() is Resultado.Exito)
        assertEquals(88L, repoUserA.obtenerViajeLocalPorId(88L)?.id)
        assertEquals(88L, repoUserB.obtenerViajeLocalPorId(88L)?.id)

        // 404 en mutación poda solo la caché de usuario 10 y deja intacta la de usuario 20
        val res404 = repoUserA.cancelarTraslado(88L, "Ya no aplica")
        assertTrue(res404 is Resultado.ErrorNegocio && res404.codigo == 404)
        assertEquals(null, repoUserA.obtenerViajeLocalPorId(88L))
        assertEquals(88L, repoUserB.obtenerViajeLocalPorId(88L)?.id)

        // 409 en mutación limpia la clave idempotente para permitir nueva intención posterior
        codigoMutacion = 409
        val res409a = repoUserB.cancelarTraslado(88L, "Intento 1")
        val res409b = repoUserB.cancelarTraslado(88L, "Intento 1")
        assertTrue(res409a is Resultado.ErrorNegocio && res409a.codigo == 409)
        assertTrue(res409b is Resultado.ErrorNegocio && res409b.codigo == 409)
        assertEquals(3, keysRecibidas.size)
        assertTrue("Tras 409 debe limpiarse la clave idempotente", keysRecibidas[1] != keysRecibidas[2])
    }

    @Test
    fun obtenerComunasConBaseVaciaPreservaCancelacionYPermiteCrearTrasladoConComunaNueva() = runBlocking {
        var cancelarComunas = false
        var ultimoRequestCrear: CrearTrasladoRequest? = null
        val dao = FakeViajeDao()

        val api = object : BaseFakeApiService() {
            override suspend fun obtenerComunas(): Response<List<ComunaDto>> {
                if (cancelarComunas) {
                    throw kotlinx.coroutines.CancellationException("Cancelación controlada")
                }
                return Response.success(emptyList())
            }

            override suspend fun crearTraslado(
                idempotencyKey: String,
                request: CrearTrasladoRequest
            ): Response<TrasladoResponse> {
                ultimoRequestCrear = request
                return Response.success(
                    trasladoEjemplo(120L).copy(
                        origen = UbicacionResponseDto(1L, 501L, request.origen.direccion),
                        destino = UbicacionResponseDto(2L, 502L, request.destino.direccion)
                    )
                )
            }
        }

        val catalogoRepo = CatalogoRepository(api)
        val resVacio = catalogoRepo.obtenerComunas()
        assertTrue(resVacio is Resultado.Exito && resVacio.datos.isEmpty())

        cancelarComunas = true
        var seRelanzoCancelacion = false
        try {
            catalogoRepo.obtenerComunas()
        } catch (_: kotlinx.coroutines.CancellationException) {
            seRelanzoCancelacion = true
        }
        assertTrue("CatalogoRepository debe relanzar CancellationException", seRelanzoCancelacion)

        val viajeRepo = ViajeRepository(dao, api, IdempotencyKeyStore(), gson, ownerUserIdProvider = { 10L })
        val reqNuevo = CrearTrasladoRequest(
            origen = UbicacionRequestDto(comuna = "Providencia", direccion = "Av. Providencia 1234"),
            destino = UbicacionRequestDto(comuna = "Pudahuel", direccion = "Aeropuerto SCL"),
            fechaHoraViaje = "2026-12-10T10:00:00-03:00",
            fechaHoraTerminoEstimado = "2026-12-10T11:00:00-03:00",
            numeroVuelo = null,
            pasajeroIds = listOf(1L)
        )
        val resCrear = viajeRepo.crearTraslado(reqNuevo)
        assertTrue(resCrear is Resultado.Exito)
        assertEquals(null, ultimoRequestCrear?.origen?.comunaId)
        assertEquals("Providencia", ultimoRequestCrear?.origen?.comuna)
        assertEquals(null, ultimoRequestCrear?.destino?.comunaId)
        assertEquals("Pudahuel", ultimoRequestCrear?.destino?.comuna)
        assertEquals(501L, (resCrear as Resultado.Exito).datos.origen?.comunaId)
        assertEquals(502L, resCrear.datos.destino?.comunaId)
    }

    private class FakeSessionPersistence : SessionPersistence {
        var actual: UserSession? = null
        var cerrarCalls: Int = 0

        override suspend fun guardarSesionAuth(response: AuthResponse, ahoraMillis: Long): UserSession {
            val s = UserSession(
                accessToken = response.accessToken,
                tokenType = response.tokenType ?: "Bearer",
                expiresAtEpochMillis = ahoraMillis + response.expiresIn * 1_000L,
                sesionId = "ses-test",
                idUsuario = response.usuario.idUsuario,
                idPersona = response.usuario.idPersona,
                nombreCompleto = response.usuario.nombreCompleto.orEmpty(),
                email = response.usuario.email.orEmpty(),
                rol = response.usuario.rol.orEmpty(),
                activo = response.usuario.activo
            )
            actual = s
            return s
        }

        override suspend fun cerrarSesion() {
            actual = null
            cerrarCalls++
        }
    }

    private fun crearTrasladoRequestEjemplo() = CrearTrasladoRequest(
        origen = UbicacionRequestDto(15L, "Av. Providencia 1234"),
        destino = UbicacionRequestDto(22L, "Aeropuerto"),
        fechaHoraViaje = "2026-10-20T08:30:00-03:00",
        fechaHoraTerminoEstimado = "2026-10-20T09:30:00-03:00",
        numeroVuelo = "LA2401",
        pasajeroIds = listOf(1L)
    )

    private fun trasladoEjemplo(id: Long) = TrasladoResponse(
        id = id,
        solicitanteId = 10L,
        conductorId = 15L,
        vehiculoId = 3L,
        origen = UbicacionResponseDto(1L, 15L, "Av. Providencia 1234", -33.42, -70.61),
        destino = UbicacionResponseDto(2L, 22L, "Aeropuerto", -33.39, -70.78),
        fechaHoraViaje = "2026-10-20T08:30:00-03:00",
        fechaHoraTerminoEstimado = "2026-10-20T09:30:00-03:00",
        numeroVuelo = "LA2401",
        pasajeroIds = listOf(1L),
        estado = "ASIGNADO"
    )

    private class FakeViajeDao : ViajeDao {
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
        ) {
            items.entries.forEach { (key, value) ->
                if (value.ownerUserId == ownerUserId && value.conductorId == conductorId) {
                    items[key] = value.copy(
                        promedioCalificacionConductor = promedio,
                        totalEvaluacionesConductor = total
                    )
                }
            }
        }
    }

    private open class BaseFakeApiService : ApiService {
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
