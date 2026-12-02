package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.AdminUsuariosRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoEmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarRolUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaRequest
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionesPersonaResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionesUsuarioResponse
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class AdminUsuariosP43Test {

    private val gson = Gson()

    @Test
    fun deserializaRolesYSerializaYDeserializaPersonaSwagger() {
        val rolesJson = """
            [
              {"idRol": 1, "nombreRol": "ADMINISTRADOR", "descripcion": "Acceso total"},
              {"idRol": 2, "nombreRol": "CONDUCTOR"},
              {"idRol": 3}
            ]
        """.trimIndent()
        val rolesType = object : TypeToken<List<RolDto>>() {}.type
        val roles: List<RolDto> = gson.fromJson(rolesJson, rolesType)

        assertEquals(3, roles.size)
        assertEquals("ADMINISTRADOR", roles[0].nombreVisible)
        assertEquals("Acceso total", roles[0].descripcion)
        assertEquals("CONDUCTOR", roles[1].nombreVisible)
        assertEquals("Rol #3", roles[2].nombreVisible)

        val crearReq = CrearPersonaRequest(
            paisDocumento = PaisDto(idPais = 1L, nombrePais = "Chile"),
            tipoDocumento = TipoDocumentoDto(idTipoDocumento = 1L, codigoTipo = "RUT", descripcion = "Rol Único Tributario"),
            rutDni = "12345678-5",
            nombreCompleto = "María Pérez",
            telefono = "+56912345678",
            email = "maria@belmonte.cl"
        )
        val reqObj = JsonParser.parseString(gson.toJson(crearReq)).asJsonObject
        assertEquals(1L, reqObj.getAsJsonObject("paisDocumento").get("idPais").asLong)
        assertEquals("Chile", reqObj.getAsJsonObject("paisDocumento").get("nombrePais").asString)
        assertEquals("RUT", reqObj.getAsJsonObject("tipoDocumento").get("codigoTipo").asString)
        assertEquals("12345678-5", reqObj.get("rutDni").asString)

        val respJpaJson = """
            {
              "idPersona": 42,
              "paisDocumento": {"idPais": 1, "nombrePais": "Chile"},
              "tipoDocumento": {"idTipoDocumento": 1, "codigoTipo": "RUT", "descripcion": "Rol Único Tributario"},
              "rutDni": "12345678-5",
              "nombreCompleto": "María Pérez",
              "telefono": "+56912345678",
              "email": "maria@belmonte.cl",
              "fechaCreacion": "2026-11-29T18:00:00Z"
            }
        """.trimIndent()
        val detalleJpa = gson.fromJson(respJpaJson, PersonaDetalleDto::class.java)
        assertEquals(42L, detalleJpa.idPersona)
        assertEquals("Chile", detalleJpa.paisDocumentoNombre)
        assertEquals(1L, detalleJpa.paisDocumentoIdResuelto)
        assertEquals("RUT", detalleJpa.tipoDocumentoNombre)
        assertEquals("2026-11-29T18:00:00Z", detalleJpa.fechaCreacion)

        val respPlanoJson = """
            {
              "idPersona": 43,
              "nombreCompleto": "Juan Soto",
              "email": "juan@belmonte.cl",
              "rutDni": "11111111-1",
              "telefono": "+56987654321",
              "paisDocumentoId": 1,
              "paisDocumento": "Chile",
              "tipoDocumentoId": 1,
              "tipoDocumento": "RUT"
            }
        """.trimIndent()
        val detallePlano = gson.fromJson(respPlanoJson, PersonaDetalleDto::class.java)
        assertEquals("Chile", detallePlano.paisDocumentoNombre)
        assertEquals("RUT", detallePlano.tipoDocumentoNombre)
    }

    @Test
    fun parseaPersonasYEmpresasComoArregloOSobrePaginado() {
        val repo = AdminUsuariosRepository(StubAdminApiService(), gson = gson)

        val personasArray = JsonParser.parseString(
            """[{"idPersona":1,"nombreCompleto":"Ana","email":"ana@b.cl","documentoEnmascarado":"****5678-5"}]"""
        )
        val parsedArray = repo.parsearPersonasRespuesta(personasArray)
        assertEquals(1, parsedArray.personas?.size)
        assertEquals("****5678-5", parsedArray.personas?.first()?.documentoEnmascarado)
        assertFalse(parsedArray.hayMas)

        val personasPaginadas = JsonParser.parseString(
            """{"personas":[{"idPersona":2,"nombreCompleto":"Luis","documentoEnmascarado":"****1111-1"}],"pagina":1,"tamano":20,"total":35,"totalPaginas":2,"hayMas":true}"""
        )
        val parsedPage = repo.parsearPersonasRespuesta(personasPaginadas)
        assertEquals(1, parsedPage.pagina)
        assertEquals(35L, parsedPage.total)
        assertTrue(parsedPage.hayMas)

        val empresasPaginadas = JsonParser.parseString(
            """{"empresas":[{"idEmpresa":5,"rutEmpresa":"76123456-7","razonSocial":"Belmonte","activa":true}],"pagina":0,"tamano":20,"total":1,"totalPaginas":1,"hayMas":false}"""
        )
        val parsedEmp = repo.parsearEmpresasRespuesta(empresasPaginadas)
        assertEquals(1, parsedEmp.empresas?.size)
        assertEquals("76123456-7", parsedEmp.empresas?.first()?.rutEmpresa)
    }

    @Test
    fun cambiarEstadoUsuarioManeja502PendienteY504CompletadaConMismaIdempotencyKey() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-usr-est-1" }
        val claves = mutableListOf<String>()
        var intento = 0

        val api = object : StubAdminApiService() {
            override suspend fun cambiarEstadoUsuario(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoRequest
            ): Response<UsuarioAuthDto> {
                claves.add(idempotencyKey)
                intento++
                return if (intento == 1) {
                    Response.error(502, """{"error":"Bad Gateway"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.error(504, """{"error":"Gateway Timeout"}""".toResponseBody("application/json".toMediaType()))
                }
            }

            override suspend fun consultarOperacionCambioUsuario(clave: String): Response<OperacionEstadoResponse> {
                assertEquals("clave-usr-est-1", clave)
                return if (intento == 1) {
                    Response.success(OperacionEstadoResponse(estado = "PENDIENTE"))
                } else {
                    val dtoJson = JsonParser.parseString(gson.toJson(usuarioEjemplo(12L, activo = 0)))
                    Response.success(
                        OperacionEstadoResponse(estado = "COMPLETADA", codigo = 200, resultado = dtoJson)
                    )
                }
            }
        }

        val repo = AdminUsuariosRepository(api, keyStore, gson)

        val r1 = repo.cambiarEstadoUsuario(12L, activo = false)
        assertTrue(r1 is Resultado.OperacionPendiente)

        val r2 = repo.cambiarEstadoUsuario(12L, activo = false)
        assertTrue(r2 is Resultado.Exito)
        assertFalse((r2 as Resultado.Exito).datos.esActivo)
        assertEquals(listOf("clave-usr-est-1", "clave-usr-est-1"), claves)
    }

    @Test
    fun cambiarRolUsuarioAnteIoExceptionYCompletada409DevuelveConflicto() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-rol-409" }
        val api = object : StubAdminApiService() {
            override suspend fun cambiarRolUsuario(
                id: Long,
                idempotencyKey: String,
                request: CambiarRolUsuarioRequest
            ): Response<UsuarioAuthDto> {
                throw IOException("Timeout de red")
            }

            override suspend fun consultarOperacionCambioUsuario(clave: String): Response<OperacionEstadoResponse> {
                val errJson = JsonParser.parseString("""{"error":"El conductor tiene traslados activos"}""")
                return Response.success(
                    OperacionEstadoResponse(estado = "COMPLETADA", codigo = 409, resultado = errJson)
                )
            }
        }

        val repo = AdminUsuariosRepository(api, keyStore, gson)
        val res = repo.cambiarRolUsuario(15L, rolId = 1L)
        assertTrue(res is Resultado.ErrorNegocio)
        assertEquals(409, (res as Resultado.ErrorNegocio).codigo)
        assertTrue(res.mensaje.contains("traslados activos"))
    }

    @Test
    fun empresasIdempotencia503NoDisponibleY409Conflicto() = runBlocking {
        val keyStore = IdempotencyKeyStore { "clave-emp-1" }
        val claves = mutableListOf<String>()
        var intento = 0

        val api = object : StubAdminApiService() {
            override suspend fun crearEmpresa(
                idempotencyKey: String,
                request: EmpresaRequest
            ): Response<EmpresaDetalleDto> {
                claves.add(idempotencyKey)
                intento++
                return if (intento == 1) {
                    Response.error(503, """{"error":"No disponible"}""".toResponseBody("application/json".toMediaType()))
                } else {
                    Response.success(
                        201,
                        EmpresaDetalleDto(10L, "76123456-7", "Belmonte SPA", "+5622000000", "contacto@belmonte.cl", true)
                    )
                }
            }

            override suspend fun consultarOperacionEmpresa(clave: String): Response<OperacionEstadoResponse> {
                return Response.success(OperacionEstadoResponse(estado = "NO_DISPONIBLE"))
            }

            override suspend fun actualizarEmpresa(
                id: Long,
                idempotencyKey: String,
                request: EmpresaRequest
            ): Response<EmpresaDetalleDto> {
                return Response.error(
                    409,
                    """{"error":"No se puede editar una empresa inactiva"}""".toResponseBody("application/json".toMediaType())
                )
            }
        }

        val repo = AdminUsuariosRepository(api, keyStore, gson)
        val req = EmpresaRequest("76.123.456-7", "Belmonte SPA")

        val r1 = repo.crearEmpresa(req)
        assertTrue(r1 is Resultado.ResultadoIncierto)

        val r2 = repo.crearEmpresa(req)
        assertTrue(r2 is Resultado.Exito)
        assertEquals(listOf("clave-emp-1", "clave-emp-1"), claves)

        val rEdit = repo.actualizarEmpresa(10L, req)
        assertTrue(rEdit is Resultado.ErrorNegocio)
        assertEquals(409, (rEdit as Resultado.ErrorNegocio).codigo)
    }

    @Test
    fun adminViewModelBloqueaMutacionesEnModoOfflineYProtegeAutoAccionAdmin() {
        var llamadasMutacion = 0
        val api = object : StubAdminApiService() {
            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                return Response.success(
                    listOf(
                        usuarioEjemplo(1L, activo = 1, rol = "ADMINISTRADOR"),
                        usuarioEjemplo(2L, activo = 1, rol = "CONDUCTOR")
                    )
                )
            }

            override suspend fun obtenerRoles(): Response<List<RolDto>> {
                return Response.success(
                    listOf(
                        RolDto(1L, "ADMINISTRADOR"),
                        RolDto(2L, "CONDUCTOR")
                    )
                )
            }

            override suspend fun cambiarEstadoUsuario(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoRequest
            ): Response<UsuarioAuthDto> {
                llamadasMutacion++
                return Response.success(usuarioEjemplo(id, activo = if (request.activo) 1 else 0))
            }

            override suspend fun cambiarRolUsuario(
                id: Long,
                idempotencyKey: String,
                request: CambiarRolUsuarioRequest
            ): Response<UsuarioAuthDto> {
                llamadasMutacion++
                return Response.success(usuarioEjemplo(id, activo = 1, rol = "CONDUCTOR"))
            }

            override suspend fun crearEmpresa(
                idempotencyKey: String,
                request: EmpresaRequest
            ): Response<EmpresaDetalleDto> {
                llamadasMutacion++
                return Response.success(201, EmpresaDetalleDto(1L, request.rutEmpresa, request.razonSocial))
            }
        }

        val repo = AdminUsuariosRepository(api, gson = gson)
        val vm = AdminUsuariosViewModel(
            adminRepository = repo,
            catalogoRepository = null,
            currentUserIdProvider = { 1L },
            injectedScope = CoroutineScope(Dispatchers.Unconfined)
        )

        vm.cargarUsuariosYRoles()
        assertEquals(2, vm.usuarios.size)
        assertFalse(vm.modoOffline)

        // Auto-protección: intentar desactivar o cambiar su propio rol sin confirmación
        vm.cambiarEstadoUsuario(usuarioId = 1L, activo = false, confirmarAutoAccion = false)
        assertEquals(0, llamadasMutacion)
        assertEquals(AdminUsuariosViewModel.MENSAJE_PROTECCION_AUTO_DESACTIVACION, vm.mensaje)

        vm.cambiarRolUsuario(usuarioId = 1L, rolId = 2L, confirmarAutoAccion = false)
        assertEquals(0, llamadasMutacion)
        assertEquals(AdminUsuariosViewModel.MENSAJE_PROTECCION_AUTO_ROL, vm.mensaje)

        // Con confirmación explícita sí ejecuta
        vm.cambiarEstadoUsuario(usuarioId = 1L, activo = false, confirmarAutoAccion = true)
        assertEquals(1, llamadasMutacion)

        // Bloqueo offline: impide mutaciones sin llamar al backend
        vm.sincronizarModoOffline(true)
        assertTrue(vm.modoOffline)

        var errorCallback = ""
        vm.crearEmpresa("76123456-7", "Offline Corp", null, null, onError = { errorCallback = it })
        vm.cambiarEstadoUsuario(usuarioId = 2L, activo = false)
        assertEquals(1, llamadasMutacion)
        assertEquals(AdminUsuariosViewModel.MENSAJE_BLOQUEO_OFFLINE, errorCallback)
        assertEquals(AdminUsuariosViewModel.MENSAJE_BLOQUEO_OFFLINE, vm.mensaje)

        // Limpieza total de estado al cerrar sesión / 401
        vm.limpiarEstado()
        assertTrue(vm.usuarios.isEmpty())
        assertTrue(vm.roles.isEmpty())
        assertFalse(vm.modoOffline)
        assertEquals("", vm.mensaje)
    }

    @Test
    fun adminViewModelPodaUsuarioInexistenteEn404() {
        val api = object : StubAdminApiService() {
            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> =
                Response.success(listOf(usuarioEjemplo(9L, activo = 1)))

            override suspend fun obtenerRoles(): Response<List<RolDto>> =
                Response.success(emptyList())

            override suspend fun cambiarEstadoUsuario(
                id: Long,
                idempotencyKey: String,
                request: CambiarEstadoRequest
            ): Response<UsuarioAuthDto> =
                Response.error(404, """{"error":"Usuario no encontrado"}""".toResponseBody("application/json".toMediaType()))
        }

        val vm = AdminUsuariosViewModel(
            adminRepository = AdminUsuariosRepository(api, gson = gson),
            catalogoRepository = null,
            currentUserIdProvider = { 1L },
            injectedScope = CoroutineScope(Dispatchers.Unconfined)
        )

        vm.cargarUsuariosYRoles()
        assertEquals(1, vm.usuarios.size)

        vm.cambiarEstadoUsuario(9L, activo = false)
        assertTrue("404 debe podar el usuario obsoleto de la lista", vm.usuarios.isEmpty())
        assertTrue(vm.mensaje.contains("404"))
    }

    @Test
    fun asignarYDesvincularEmpresaActualizaListadoYSesionPropiaYRefrescaUsuarios() = runBlocking {
        val requestsRecibidos = mutableListOf<Pair<Long, Long?>>()
        var usuariosRemotos = listOf(
            usuarioEjemplo(1L, activo = 1, rol = "ADMINISTRADOR", empresaId = null),
            usuarioEjemplo(2L, activo = 1, rol = "SOLICITANTE", empresaId = 5L)
        )
        var recargasUsuarios = 0

        val api = object : StubAdminApiService() {
            override suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>> {
                recargasUsuarios++
                return Response.success(usuariosRemotos)
            }

            override suspend fun obtenerRoles(): Response<List<RolDto>> =
                Response.success(listOf(RolDto(1L, "ADMINISTRADOR"), RolDto(2L, "SOLICITANTE")))

            override suspend fun obtenerEmpresasAdmin(
                q: String?,
                rut: String?,
                razonSocial: String?,
                soloActivas: Boolean?,
                pagina: Int?,
                tamano: Int?
            ): Response<JsonElement> {
                val json = """
                    {
                      "empresas": [
                        {"idEmpresa": 5, "rutEmpresa": "76111111-1", "razonSocial": "Belmonte SPA", "activa": true},
                        {"idEmpresa": 6, "rutEmpresa": "76222222-2", "razonSocial": "Inactiva Ltda", "activa": false}
                      ],
                      "pagina": 0,
                      "tamano": 100,
                      "total": 2,
                      "totalPaginas": 1,
                      "hayMas": false
                    }
                """.trimIndent()
                return Response.success(JsonParser.parseString(json))
            }

            override suspend fun asignarEmpresaUsuario(
                id: Long,
                request: AsignarEmpresaUsuarioRequest
            ): Response<UsuarioAuthDto> {
                requestsRecibidos.add(id to request.empresaId)
                val actualizado = usuariosRemotos.first { it.idUsuario == id }
                    .copy(empresaId = request.empresaId)
                usuariosRemotos = usuariosRemotos.map {
                    if (it.idUsuario == id) actualizado else it
                }
                return Response.success(actualizado)
            }
        }

        val eventosSesionPropia = mutableListOf<Pair<Long, Long?>>()
        val vm = AdminUsuariosViewModel(
            adminRepository = AdminUsuariosRepository(api, gson = gson),
            catalogoRepository = null,
            currentUserIdProvider = { 1L },
            injectedScope = CoroutineScope(Dispatchers.Unconfined),
            onActualizarEmpresaSesionPropia = { uId, empId ->
                eventosSesionPropia.add(uId to empId)
            }
        )

        vm.cargarUsuariosYRoles()
        vm.cargarEmpresasActivasParaAsignacion()
        assertEquals(1, vm.empresasActivasCatalogo.size)
        assertEquals("Belmonte SPA (76111111-1)", vm.etiquetaEmpresa(5L))
        assertEquals("Empresa #99", vm.etiquetaEmpresa(99L))
        assertNull(vm.etiquetaEmpresa(null))

        // 1) Asignar empresa al propio administrador (id=1): debe sincronizar sesión propia y recargar usuarios
        var exitoAsignacion = false
        vm.asignarEmpresaUsuario(usuarioId = 1L, empresaId = 5L, onSuccess = { exitoAsignacion = true })
        assertTrue(exitoAsignacion)
        assertEquals(listOf(1L to 5L), requestsRecibidos)
        assertEquals(listOf(1L to 5L), eventosSesionPropia)
        assertEquals(5L, vm.usuarios.first { it.idUsuario == 1L }.empresaId)
        assertTrue(vm.mensaje.contains("Belmonte SPA"))

        // 2) Desvincular empresa de otro usuario (id=2): NO debe tocar la sesión del admin actual
        var exitoDesvinculacion = false
        vm.asignarEmpresaUsuario(usuarioId = 2L, empresaId = null, onSuccess = { exitoDesvinculacion = true })
        assertTrue(exitoDesvinculacion)
        assertEquals(listOf(1L to 5L, 2L to null), requestsRecibidos)
        assertEquals(listOf(1L to 5L), eventosSesionPropia)
        assertNull(vm.usuarios.first { it.idUsuario == 2L }.empresaId)
        assertTrue(vm.mensaje.contains("desvinculada"))
        assertEquals(3, recargasUsuarios)
    }

    @Test
    fun asignarEmpresaUsuarioManejaErroresHttpYRed() = runBlocking {
        val api409 = object : StubAdminApiService() {
            override suspend fun asignarEmpresaUsuario(
                id: Long,
                request: AsignarEmpresaUsuarioRequest
            ): Response<UsuarioAuthDto> = Response.error(
                409,
                """{"error":"La empresa seleccionada está inactiva"}""".toResponseBody("application/json".toMediaType())
            )
        }
        val repo409 = AdminUsuariosRepository(api409, gson = gson)
        val res409 = repo409.asignarEmpresaUsuario(1L, 9L)
        assertTrue(res409 is Resultado.ErrorNegocio)
        assertEquals(409, (res409 as Resultado.ErrorNegocio).codigo)
        assertTrue(res409.mensaje.contains("inactiva"))

        val apiRed = object : StubAdminApiService() {
            override suspend fun asignarEmpresaUsuario(
                id: Long,
                request: AsignarEmpresaUsuarioRequest
            ): Response<UsuarioAuthDto> {
                throw IOException("Sin red")
            }
        }
        val repoRed = AdminUsuariosRepository(apiRed, gson = gson)
        val resRed = repoRed.asignarEmpresaUsuario(1L, null)
        assertTrue(resRed is Resultado.ErrorRed)

        val resInvalido = repoRed.asignarEmpresaUsuario(0L, 5L)
        assertTrue(resInvalido is Resultado.ErrorNegocio)
        assertEquals(400, (resInvalido as Resultado.ErrorNegocio).codigo)
    }

    private fun usuarioEjemplo(
        id: Long,
        activo: Int = 1,
        rol: String = "CONDUCTOR",
        empresaId: Long? = null
    ) = UsuarioAuthDto(
        idUsuario = id,
        idPersona = id + 100L,
        nombreCompleto = "Usuario $id",
        email = "usuario$id@belmonte.cl",
        rol = rol,
        activo = activo,
        empresaId = empresaId
    )

    private open class StubAdminApiService : ApiService {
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
