package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.AuthRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import com.example.proyectobelmonte1.data.InMemoryBaselineStore
import com.example.proyectobelmonte1.data.NotificacionesRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.fcm.FcmDeviceSyncCoordinator
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.fcm.FcmTokenPersistence
import com.example.proyectobelmonte1.data.fcm.FcmTokenState
import com.example.proyectobelmonte1.data.local.AvisoNotificacionDao
import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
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
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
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
import com.example.proyectobelmonte1.data.remote.dto.QrJwksResponse
import com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest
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
import com.example.proyectobelmonte1.data.remote.dto.UbicacionResponseDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrRequest
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.example.proyectobelmonte1.data.session.SessionPersistence
import com.example.proyectobelmonte1.data.session.UserSession
import com.example.proyectobelmonte1.model.AvisoNotificacion
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.http.HTTP
import retrofit2.http.Headers
import retrofit2.http.POST
import java.io.IOException
import java.util.concurrent.TimeUnit

class FcmRecoverableNotificationsTest {

    private val gson = Gson()

    @Test
    fun endpointsDispositivosDeclaranCacheControlNoStoreYContratoCorrecto() {
        val registrarMethod = ApiService::class.java.declaredMethods
            .first { it.name == "registrarDispositivo" }
        val registrarHeaders = registrarMethod.getAnnotation(Headers::class.java)?.value?.toList().orEmpty()
        val postAnnotation = registrarMethod.getAnnotation(POST::class.java)
        assertTrue(
            "POST /api/dispositivos debe declarar Cache-Control: no-store",
            registrarHeaders.contains("Cache-Control: no-store")
        )
        assertEquals("api/dispositivos", postAnnotation?.value)

        val desregistrarMethod = ApiService::class.java.declaredMethods
            .first { it.name == "desregistrarDispositivo" }
        val desregistrarHeaders = desregistrarMethod.getAnnotation(Headers::class.java)?.value?.toList().orEmpty()
        val httpAnnotation = desregistrarMethod.getAnnotation(HTTP::class.java)
        assertTrue(
            "DELETE /api/dispositivos debe declarar Cache-Control: no-store",
            desregistrarHeaders.contains("Cache-Control: no-store")
        )
        assertEquals("DELETE", httpAnnotation?.method)
        assertEquals("api/dispositivos", httpAnnotation?.path)
        assertTrue(httpAnnotation?.hasBody == true)

        val json = gson.toJson(RegistrarDispositivoRequest(token = "fcm-tok-123"))
        assertTrue(json.contains("\"token\":\"fcm-tok-123\""))
        assertTrue(json.contains("\"plataforma\":\"ANDROID\""))
    }

    @Test
    fun authInterceptorAdjuntaBearerEnPostYDeleteDispositivos() {
        val interceptor = AuthInterceptor(
            tokenProvider = { "jwt-vigente-123" }
        )

        val postChain = FakeInterceptorChain(
            Request.Builder().url("http://10.0.2.2:8080/api/dispositivos").build()
        )
        interceptor.intercept(postChain)
        assertEquals("Bearer jwt-vigente-123", postChain.proceededRequest?.header("Authorization"))

        val deleteChain = FakeInterceptorChain(
            Request.Builder().url("http://10.0.2.2:8080/api/dispositivos").delete().build()
        )
        interceptor.intercept(deleteChain)
        assertEquals("Bearer jwt-vigente-123", deleteChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun tokenAntesDeLoginQuedaPendienteYSeSincronizaAlAutenticarse() = runBlocking {
        val persistence = InMemoryFcmTokenPersistence()
        var sesionActiva: UserSession? = null
        val registrados = mutableListOf<RegistrarDispositivoRequest>()

        val api = object : StubFcmApiService() {
            override suspend fun registrarDispositivo(request: RegistrarDispositivoRequest): Response<MensajeResponse> {
                registrados.add(request)
                return Response.success(MensajeResponse("Registrado"))
            }
        }
        val authRepo = AuthRepository(api, FakeSessionPersistence())

        val coordinator = FcmDeviceSyncCoordinator(
            tokenPersistence = persistence,
            activeSessionProvider = { sesionActiva },
            registrarDispositivo = { authRepo.registrarDispositivo(it) },
            desregistrarDispositivo = { authRepo.desregistrarDispositivo(it) },
            remoteTokenFetcher = { null }
        )

        // 1) onNewToken llega antes de iniciar sesión
        val syncedBeforeLogin = coordinator.onNuevoTokenRecibido("fcm-early-token")
        assertFalse(syncedBeforeLogin)
        assertTrue(registrados.isEmpty())
        assertEquals("fcm-early-token", persistence.state.token)
        assertTrue(persistence.state.pendienteSincronizacion)

        // 2) Usuario inicia sesión y dispara sincronización
        sesionActiva = sesionActivaDemo(idUsuario = 55L)
        val syncedAfterLogin = coordinator.sincronizarDispositivoSiCorresponde(forzarConsultaFirebase = false)
        assertTrue(syncedAfterLogin)
        assertEquals(1, registrados.size)
        assertEquals("fcm-early-token", registrados.first().token)
        assertEquals("ANDROID", registrados.first().plataforma)
        assertFalse(persistence.state.pendienteSincronizacion)
        assertEquals("fcm-early-token", persistence.state.ultimoTokenSincronizado)
        assertEquals(55L, persistence.state.usuarioSincronizadoId)
    }

    @Test
    fun falloDeRedConservaTokenPendienteYRotacionReenviaNuevoToken() = runBlocking {
        val persistence = InMemoryFcmTokenPersistence()
        val sesion = sesionActivaDemo(idUsuario = 10L)
        var fallarRed = true
        val tokensEnviados = mutableListOf<String>()

        val api = object : StubFcmApiService() {
            override suspend fun registrarDispositivo(request: RegistrarDispositivoRequest): Response<MensajeResponse> {
                if (fallarRed) throw IOException("Sin red")
                tokensEnviados.add(request.token)
                return Response.success(MensajeResponse("OK"))
            }
        }
        val authRepo = AuthRepository(api, FakeSessionPersistence())
        val coordinator = FcmDeviceSyncCoordinator(
            tokenPersistence = persistence,
            activeSessionProvider = { sesion },
            registrarDispositivo = { authRepo.registrarDispositivo(it) },
            desregistrarDispositivo = { authRepo.desregistrarDispositivo(it) },
            remoteTokenFetcher = { null }
        )

        // Falla por red -> sigue pendiente
        assertFalse(coordinator.onNuevoTokenRecibido("tok-v1"))
        assertTrue(persistence.state.pendienteSincronizacion)
        assertEquals("tok-v1", persistence.state.token)

        // Recupera red -> sincroniza tok-v1
        fallarRed = false
        assertTrue(coordinator.sincronizarDispositivoSiCorresponde(forzarConsultaFirebase = false))
        assertEquals(listOf("tok-v1"), tokensEnviados)
        assertFalse(persistence.state.pendienteSincronizacion)

        // Rotación de token -> registra tok-v2
        assertTrue(coordinator.onNuevoTokenRecibido("tok-v2"))
        assertEquals(listOf("tok-v1", "tok-v2"), tokensEnviados)
        assertEquals("tok-v2", persistence.state.ultimoTokenSincronizado)
        assertFalse(persistence.state.pendienteSincronizacion)
    }

    @Test
    fun logoutEjecutaDeleteDispositivosAntesDeAuthLogoutYLimpiaEstadoLocal() = runBlocking {
        val persistence = InMemoryFcmTokenPersistence(
            FcmTokenState(
                token = "tok-logout-99",
                pendienteSincronizacion = false,
                ultimoTokenSincronizado = "tok-logout-99",
                usuarioSincronizadoId = 7L
            )
        )
        val eventos = mutableListOf<String>()
        var bearerVigente = true
        val sessionPersistence = FakeSessionPersistence(
            onCerrarSesion = {
                bearerVigente = false
                eventos.add("SESSION_CLOSED")
            }
        )

        val api = object : StubFcmApiService() {
            override suspend fun desregistrarDispositivo(request: RegistrarDispositivoRequest): Response<MensajeResponse> {
                assertTrue("DELETE /api/dispositivos debe ejecutarse mientras el Bearer siga vigente", bearerVigente)
                assertEquals("tok-logout-99", request.token)
                assertEquals("ANDROID", request.plataforma)
                eventos.add("DELETE /api/dispositivos")
                return Response.success(MensajeResponse("Desregistrado"))
            }

            override suspend fun logout(): Response<MensajeResponse> {
                eventos.add("POST /api/auth/logout")
                return Response.success(MensajeResponse("Logout OK"))
            }
        }
        val authRepo = AuthRepository(api, sessionPersistence)
        val coordinator = FcmDeviceSyncCoordinator(
            tokenPersistence = persistence,
            activeSessionProvider = { if (bearerVigente) sesionActivaDemo(7L) else null },
            registrarDispositivo = { authRepo.registrarDispositivo(it) },
            desregistrarDispositivo = { authRepo.desregistrarDispositivo(it) },
            remoteTokenFetcher = { null }
        )

        val desregistrado = coordinator.desregistrarAntesDeLogout()
        authRepo.logout()

        assertTrue(desregistrado)
        assertEquals(
            listOf("DELETE /api/dispositivos", "POST /api/auth/logout", "SESSION_CLOSED"),
            eventos
        )
        assertNull(persistence.state.token)
        assertNull(persistence.state.ultimoTokenSincronizado)
        assertNull(persistence.state.usuarioSincronizadoId)
        assertFalse(persistence.state.pendienteSincronizacion)
    }

    @Test
    fun parseoFcmDataSoportaLosCuatroEstadosYFallbackSeguro() {
        val estados = listOf("ASIGNADO", "EN_CURSO", "FINALIZADO", "CANCELADO")
        estados.forEach { estado ->
            val parsed = FcmPayloadParser.parse(
                notificationTitle = "Actualización de traslado",
                notificationBody = "Tu traslado cambió a $estado",
                data = mapOf("trasladoId" to "42", "estado" to estado.lowercase()),
                messageId = "msg-$estado",
                sentTimeMillis = 1_700_000_000_000L
            )
            assertEquals(42L, parsed.trasladoId)
            assertEquals(estado, parsed.estado)
            assertTrue(parsed.esEstadoNotificable)
            assertEquals("Actualización de traslado", parsed.titulo)
            assertEquals("Tu traslado cambió a $estado", parsed.cuerpo)
            assertEquals("fcm:msg-$estado", parsed.dedupeKey)
        }

        // Sin notification -> usa textos por defecto claros
        val soloData = FcmPayloadParser.parse(
            notificationTitle = null,
            notificationBody = null,
            data = mapOf("trasladoId" to "91", "estado" to "CANCELADO"),
            messageId = null,
            sentTimeMillis = 1_700_000_060_000L
        )
        assertEquals(91L, soloData.trasladoId)
        assertEquals("CANCELADO", soloData.estado)
        assertEquals("Traslado #91 cancelado", soloData.titulo)
        assertTrue(soloData.cuerpo.contains("#91"))

        // Extras de Intent al abrir notificación desde bandeja del sistema
        val desdeExtras = FcmPayloadParser.parseDesdeMapaExtras(
            mapOf(
                "trasladoId" to "108",
                "estado" to "EN_CURSO",
                "google.message_id" to "sys-msg-108"
            )
        )
        assertNotNull(desdeExtras)
        assertEquals(108L, desdeExtras?.trasladoId)
        assertEquals("EN_CURSO", desdeExtras?.estado)
        assertEquals("fcm:sys-msg-108", desdeExtras?.dedupeKey)

        // Intent sin extras FCM -> null
        assertNull(FcmPayloadParser.parseDesdeMapaExtras(mapOf("otro" to "valor")))
    }

    @Test
    fun reconciliacionRecuperaCambiosDeEstadoOfflineSinDuplicarAvisosFcm() = runBlocking {
        val ownerId = 33L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        // Estado previo guardado en Room antes de quedar offline: traslado #50 en ASIGNADO
        viajeDao.insertarViaje(
            Viaje(
                id = 50L,
                ownerUserId = ownerId,
                pasajero = "Pasajero #1",
                fecha = "2026-12-01",
                hora = "10:00",
                origen = "Providencia 100",
                destino = "Aeropuerto SCL",
                estado = EstadoViaje.ASIGNADO,
                cantidadPasajeros = 1
            )
        )
        baselineStore.marcarLineaBaseTraslados(ownerId)

        // Aviso FCM previo para ASIGNADO ya existe en bandeja local
        val repoInit = NotificacionesRepository(
            avisoDao = avisoDao,
            viajeRepository = ViajeRepository(viajeDao, null, ownerUserIdProvider = { ownerId }),
            baselineStore = baselineStore
        )
        assertTrue(
            repoInit.registrarAvisoFcm(
                ownerId,
                FcmPayloadParser.parse(
                    notificationTitle = "Traslado #50 asignado",
                    notificationBody = "Asignado a conductor",
                    data = mapOf("trasladoId" to "50", "estado" to "ASIGNADO"),
                    messageId = "fcm-50-asig"
                )
            )
        )

        // Mientras el dispositivo estuvo offline, #50 pasó por EN_CURSO -> FINALIZADO,
        // y además se asignó un nuevo traslado #51 (ASIGNADO).
        val detalleCalls = mutableListOf<Long>()
        val historialCalls = mutableListOf<Long>()
        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> {
                return Response.success(
                    listOf(
                        trasladoDemo(50L, "FINALIZADO"),
                        trasladoDemo(51L, "ASIGNADO")
                    )
                )
            }

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> {
                detalleCalls.add(id)
                val estado = if (id == 50L) "FINALIZADO" else "ASIGNADO"
                return Response.success(trasladoDemo(id, estado))
            }

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> {
                historialCalls.add(id)
                return if (id == 50L) {
                    Response.success(
                        listOf(
                            HistorialTrasladoDto(id = 1L, estado = "ASIGNADO", fechaHora = "2026-12-01T10:00:00Z"),
                            HistorialTrasladoDto(id = 2L, estado = "EN_CURSO", fechaHora = "2026-12-01T10:15:00Z", motivo = "Inicio en aeropuerto"),
                            HistorialTrasladoDto(id = 3L, estado = "FINALIZADO", fechaHora = "2026-12-01T10:55:00Z", motivo = "Pasajero dejado en destino")
                        )
                    )
                } else {
                    Response.success(
                        listOf(
                            HistorialTrasladoDto(id = 10L, estado = "ASIGNADO", fechaHora = "2026-12-01T11:00:00Z")
                        )
                    )
                }
            }
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        val resultado1 = notifRepo.reconciliarTraslados(ownerId)
        assertTrue(resultado1.resultadoLista is Resultado.Exito)
        assertEquals(listOf(50L, 51L), detalleCalls)
        assertEquals(listOf(50L, 51L), historialCalls)

        // Room quedó actualizado con el estado autoritativo
        assertEquals(EstadoViaje.FINALIZADO, viajeDao.obtenerViajePorId(ownerId, 50L)?.estado)
        assertEquals(EstadoViaje.ASIGNADO, viajeDao.obtenerViajePorId(ownerId, 51L)?.estado)

        // En la bandeja local:
        // - #50 ASIGNADO (FCM, NO duplicado por reconciliación)
        // - #50 EN_CURSO (RECONCILIACION)
        // - #50 FINALIZADO (RECONCILIACION)
        // - #51 ASIGNADO (RECONCILIACION)
        val avisos = notifRepo.obtenerAvisos(ownerId)
        assertEquals(4, avisos.size)
        assertEquals(1, avisos.count { it.trasladoId == 50L && it.estado == "ASIGNADO" })
        assertEquals(1, avisos.count { it.trasladoId == 50L && it.estado == "EN_CURSO" && it.origen == AvisoNotificacion.ORIGEN_RECONCILIACION })
        assertEquals(1, avisos.count { it.trasladoId == 50L && it.estado == "FINALIZADO" && it.origen == AvisoNotificacion.ORIGEN_RECONCILIACION })
        assertEquals(1, avisos.count { it.trasladoId == 51L && it.estado == "ASIGNADO" && it.origen == AvisoNotificacion.ORIGEN_RECONCILIACION })

        // Reconciliar nuevamente sin cambios no duplica avisos
        val resultado2 = notifRepo.reconciliarTraslados(ownerId)
        assertTrue(resultado2.avisosNuevos.isEmpty())
        assertEquals(4, notifRepo.obtenerAvisos(ownerId).size)

        // Aislamiento estricto por usuario: otro usuario no ve los avisos del owner 33
        assertTrue(notifRepo.obtenerAvisos(999L).isEmpty())
    }

    @Test
    fun reconciliacionDetectaCanceladoSinHistorialYActualizaRoom() = runBlocking {
        val ownerId = 88L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        viajeDao.insertarViaje(
            Viaje(
                id = 77L,
                ownerUserId = ownerId,
                pasajero = "Pasajero #2",
                fecha = "2026-12-01",
                hora = "12:00",
                origen = "Las Condes",
                destino = "Aeropuerto SCL",
                estado = EstadoViaje.EN_CURSO,
                cantidadPasajeros = 1
            )
        )
        baselineStore.marcarLineaBaseTraslados(ownerId)

        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoDemo(77L, "CANCELADO")))

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                Response.success(trasladoDemo(id, "CANCELADO"))

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(emptyList())
        }

        val notifRepo = NotificacionesRepository(
            avisoDao = avisoDao,
            viajeRepository = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId }),
            baselineStore = baselineStore
        )

        val rec = notifRepo.reconciliarTraslados(ownerId)
        assertEquals(1, rec.avisosNuevos.size)
        assertEquals("CANCELADO", rec.avisosNuevos.first().estado)
        assertEquals(EstadoViaje.CANCELADO, viajeDao.obtenerViajePorId(ownerId, 77L)?.estado)
    }

    @Test
    fun reconciliacionPurgaAvisosFueraDeAlcanceYDescartaPushDeOtroContexto() = runBlocking {
        val ownerId = 41L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoDemo(10L, "ASIGNADO")))

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                if (id == 10L) {
                    Response.success(trasladoDemo(10L, "ASIGNADO"))
                } else {
                    Response.error(403, """{"error":"Sin permisos"}""".toResponseBody("application/json".toMediaType()))
                }

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(emptyList())
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        // Sembramos un aviso vigente (#10) y otro obsoleto (#999 que ya no pertenece al usuario)
        notifRepo.registrarAvisoFcm(
            ownerId,
            FcmPayloadParser.parse("Traslado #10", "Asignado", mapOf("trasladoId" to "10", "estado" to "ASIGNADO"), "m10")
        )
        notifRepo.registrarAvisoFcm(
            ownerId,
            FcmPayloadParser.parse("Traslado #999", "De otro perfil", mapOf("trasladoId" to "999", "estado" to "EN_CURSO"), "m999")
        )

        // Un push verificado para un traslado 403 se descarta sin insertarse
        val aceptadoAjeno = notifRepo.registrarAvisoFcmVerificado(
            ownerId,
            FcmPayloadParser.parse("Traslado #888", "Ajeno", mapOf("trasladoId" to "888", "estado" to "FINALIZADO"), "m888")
        )
        assertFalse(aceptadoAjeno)

        // Al reconciliar la lista autoritativa, #999 se purga y #10 se conserva
        val rec = notifRepo.reconciliarTraslados(ownerId)
        assertTrue(rec.resultadoLista is Resultado.Exito)
        val avisosRestantes = notifRepo.obtenerAvisos(ownerId)
        assertEquals(1, avisosRestantes.size)
        assertEquals(10L, avisosRestantes.first().trasladoId)
    }

    @Test
    fun reconciliacionPreservaSnapshotTrasLimpiarRoomYDetectaPagoAprobado() = runBlocking {
        val ownerId = 55L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        var pagadoEnServidor = false
        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> {
                val traslado = trasladoDemo(200L, "FINALIZADO").let { base ->
                    if (pagadoEnServidor) {
                        base.copy(
                            estadoPago = "APROBADO",
                            numeroBoleta = "BOL-2026-000999",
                            fechaPago = "2026-12-01T15:30:00Z"
                        )
                    } else {
                        base
                    }
                }
                return Response.success(listOf(traslado))
            }

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                Response.success(obtenerTraslados().body()!!.first())

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(emptyList())
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        // Primera sincronización establece línea base y snapshot (sin inundar avisos viejos)
        val primera = notifRepo.reconciliarTraslados(ownerId)
        assertTrue(primera.avisosNuevos.isEmpty())

        // Simulamos cierre de sesión que limpia Room del usuario, y posterior re-login tras pago
        viajeRepo.limpiarCacheUsuario(ownerId)
        pagadoEnServidor = true

        val segunda = notifRepo.reconciliarTraslados(ownerId)
        assertEquals(1, segunda.avisosNuevos.size)
        assertEquals(FcmPayloadParser.ESTADO_PAGO_APROBADO, segunda.avisosNuevos.first().estado)
        assertTrue(segunda.avisosNuevos.first().cuerpo.contains("BOL-2026-000999"))
        assertEquals("APROBADO", viajeDao.obtenerViajePorId(ownerId, 200L)?.estadoPago)
    }

    @Test
    fun reconciliacionPrioritariaSinCambioDeEstadoNoResucitaAvisosHistoricosObsoletos() = runBlocking {
        val ownerId = 71L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        val trasladoFinalizado = trasladoDemo(300L, "FINALIZADO").copy(
            estadoPago = "APROBADO",
            numeroBoleta = "BOL-2026-300"
        )
        val historialCompleto = listOf(
            HistorialTrasladoDto(id = 1L, estado = "ASIGNADO", fechaHora = "2026-12-01T09:00:00Z"),
            HistorialTrasladoDto(id = 2L, estado = "EN_CURSO", fechaHora = "2026-12-01T09:30:00Z"),
            HistorialTrasladoDto(id = 3L, estado = "FINALIZADO", fechaHora = "2026-12-01T10:00:00Z")
        )
        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoFinalizado))

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                Response.success(trasladoFinalizado)

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(historialCompleto)
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        // El usuario ya realizó/conoció la acción (p. ej. confirmó pago sobre un traslado FINALIZADO)
        notifRepo.registrarAccionPropiaTraslado(ownerId, trasladoFinalizado, marcarAvisosComoLeidos = true)

        // Reconciliar con trasladoPrioritarioId cuando el estado no avanzó NO debe resucitar
        // ASIGNADO / EN_CURSO / FINALIZADO desde el historial.
        val rec = notifRepo.reconciliarTraslados(ownerId, trasladoPrioritarioId = 300L)
        assertTrue("No debe emitir avisos obsoletos cuando no hubo avance de estado", rec.avisosNuevos.isEmpty())
        assertTrue(notifRepo.obtenerAvisos(ownerId).isEmpty())

        // Tampoco reconciliarDetalleTraslado debe resucitar avisos pasados
        val recDet = notifRepo.reconciliarDetalleTraslado(ownerId, 300L)
        assertTrue(recDet.avisosNuevos.isEmpty())
        assertTrue(notifRepo.obtenerAvisos(ownerId).isEmpty())
    }

    @Test
    fun primeraSincronizacionCreaAvisoParaTrasladosActivosSinInundarFinalizados() = runBlocking {
        val ownerId = 72L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(
                    listOf(
                        trasladoDemo(401L, "ASIGNADO").copy(conductorId = ownerId),
                        trasladoDemo(402L, "EN_CURSO").copy(conductorId = ownerId),
                        trasladoDemo(403L, "FINALIZADO").copy(conductorId = ownerId),
                        trasladoDemo(404L, "CANCELADO").copy(conductorId = ownerId)
                    )
                )

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                Response.success(obtenerTraslados().body()!!.first { it.id == id })

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(emptyList())
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        val primera = notifRepo.reconciliarTraslados(ownerId, rolUsuario = "CONDUCTOR")
        val estadosNuevos = primera.avisosNuevos.map { it.trasladoId to it.estado }.toSet()
        assertEquals(
            setOf(401L to "ASIGNADO", 402L to "EN_CURSO"),
            estadosNuevos
        )

        // Segunda sincronización sin cambios no duplica avisos
        val segunda = notifRepo.reconciliarTraslados(ownerId, rolUsuario = "CONDUCTOR")
        assertTrue(segunda.avisosNuevos.isEmpty())
        assertEquals(2, notifRepo.obtenerAvisos(ownerId).size)
    }

    @Test
    fun reconciliacionMarcaEstadosSuperadosComoLeidosYAccionPropiaLimpiaNoLeidos() = runBlocking {
        val ownerId = 73L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        var estadoServidor = "ASIGNADO"
        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(listOf(trasladoDemo(501L, estadoServidor).copy(conductorId = ownerId)))

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> =
                Response.success(trasladoDemo(id, estadoServidor).copy(conductorId = ownerId))

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(
                    when (estadoServidor) {
                        "FINALIZADO" -> listOf(
                            HistorialTrasladoDto(id = 1L, estado = "ASIGNADO", fechaHora = "2026-12-01T10:00:00Z"),
                            HistorialTrasladoDto(id = 2L, estado = "EN_CURSO", fechaHora = "2026-12-01T10:10:00Z"),
                            HistorialTrasladoDto(id = 3L, estado = "FINALIZADO", fechaHora = "2026-12-01T10:40:00Z")
                        )
                        else -> listOf(
                            HistorialTrasladoDto(id = 1L, estado = "ASIGNADO", fechaHora = "2026-12-01T10:00:00Z")
                        )
                    }
                )
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { ownerId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        // Primera sync -> 1 aviso activo sin leer (ASIGNADO)
        notifRepo.reconciliarTraslados(ownerId, rolUsuario = "CONDUCTOR")
        assertEquals(1, notifRepo.obtenerAvisos(ownerId).count { !it.leido })

        // El traslado avanza a FINALIZADO -> ASIGNADO y EN_CURSO quedan marcados como leídos (superados)
        // y solo FINALIZADO queda sin leer.
        estadoServidor = "FINALIZADO"
        notifRepo.reconciliarTraslados(ownerId, rolUsuario = "CONDUCTOR")
        val avisos = notifRepo.obtenerAvisos(ownerId)
        val noLeidos = avisos.filter { !it.leido }
        assertEquals(1, noLeidos.size)
        assertEquals("FINALIZADO", noLeidos.first().estado)

        // Acción propia del usuario sobre el traslado marca sus avisos como leídos
        notifRepo.registrarAccionPropiaTraslado(ownerId, trasladoDemo(501L, "FINALIZADO").copy(conductorId = ownerId))
        assertEquals(0, notifRepo.obtenerAvisos(ownerId).count { !it.leido })
    }

    @Test
    fun reconciliarDetalleDetectaPagoOmitidoEnListaYPurgaEn403YFiltraRolConductor() = runBlocking {
        val conductorId = 74L
        val viajeDao = InMemoryViajeDao()
        val avisoDao = InMemoryAvisoDao()
        val baselineStore = InMemoryBaselineStore()

        var devolver403EnDetalle = false
        var reasignadoAOtroConductor = false
        val api = object : StubFcmApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> {
                val traslado = trasladoDemo(601L, "FINALIZADO").copy(
                    conductorId = if (reasignadoAOtroConductor) 999L else conductorId
                )
                return Response.success(listOf(traslado))
            }

            override suspend fun obtenerTrasladoPorId(id: Long): Response<TrasladoResponse> {
                if (devolver403EnDetalle) {
                    return Response.error(403, """{"error":"Forbidden"}""".toResponseBody("application/json".toMediaType()))
                }
                // El detalle sí trae el estadoPago APROBADO que GET /api/traslados omitió
                return Response.success(
                    trasladoDemo(id, "FINALIZADO").copy(
                        conductorId = conductorId,
                        estadoPago = "APROBADO",
                        numeroBoleta = "BOL-2026-601"
                    )
                )
            }

            override suspend fun obtenerHistorialTraslado(id: Long): Response<List<HistorialTrasladoDto>> =
                Response.success(emptyList())
        }

        val viajeRepo = ViajeRepository(viajeDao, api, ownerUserIdProvider = { conductorId })
        val notifRepo = NotificacionesRepository(avisoDao, viajeRepo, baselineStore)

        // 1) Lista establece línea base sin pago
        notifRepo.reconciliarTraslados(conductorId, rolUsuario = "CONDUCTOR")
        assertTrue(notifRepo.obtenerAvisos(conductorId).isEmpty())

        // 2) Hidratación de detalle descubre PAGO_APROBADO -> genera aviso sin omitirlo
        val det = notifRepo.reconciliarDetalleTraslado(
            ownerUserId = conductorId,
            trasladoId = 601L,
            rolUsuario = "CONDUCTOR",
            incluirHistorial = false,
            marcarComoLeido = false
        )
        assertEquals(1, det.avisosNuevos.size)
        assertEquals(FcmPayloadParser.ESTADO_PAGO_APROBADO, det.avisosNuevos.first().estado)
        assertEquals(1, notifRepo.obtenerAvisos(conductorId).size)

        // 3) Si el traslado se reasigna a otro conductor, la reconciliación purga el aviso obsoleto
        reasignadoAOtroConductor = true
        notifRepo.reconciliarTraslados(conductorId, rolUsuario = "CONDUCTOR")
        assertTrue(notifRepo.obtenerAvisos(conductorId).isEmpty())

        // 4) Si un traslado devuelve 403 en detalle, se purga cualquier aviso residual
        notifRepo.registrarAvisoFcm(
            conductorId,
            FcmPayloadParser.parse("Traslado #601", "Aviso residual", mapOf("trasladoId" to "601", "estado" to "FINALIZADO"), "m601")
        )
        assertEquals(1, notifRepo.obtenerAvisos(conductorId).size)
        devolver403EnDetalle = true
        notifRepo.reconciliarDetalleTraslado(conductorId, 601L, rolUsuario = "CONDUCTOR")
        assertTrue(notifRepo.obtenerAvisos(conductorId).isEmpty())
    }

    // --- Helpers y Fakes en memoria ---

    private fun sesionActivaDemo(idUsuario: Long) = UserSession(
        accessToken = "jwt-demo-$idUsuario",
        expiresAtEpochMillis = System.currentTimeMillis() + 3_600_000L,
        idUsuario = idUsuario,
        idPersona = idUsuario,
        nombreCompleto = "Usuario $idUsuario",
        email = "user$idUsuario@belmonte.cl",
        rol = "CONDUCTOR",
        activo = 1
    )

    private fun trasladoDemo(id: Long, estado: String) = TrasladoResponse(
        id = id,
        solicitanteId = 1L,
        conductorId = 33L,
        vehiculoId = 5L,
        origen = UbicacionResponseDto(direccion = "Av. Providencia 100"),
        destino = UbicacionResponseDto(direccion = "Aeropuerto SCL"),
        fechaHoraViaje = "2026-12-01T10:00:00",
        estado = estado,
        pasajeroIds = listOf(1L)
    )

    private class InMemoryFcmTokenPersistence(
        var state: FcmTokenState = FcmTokenState()
    ) : FcmTokenPersistence {
        override suspend fun obtenerEstadoFcm(): FcmTokenState = state
        override suspend fun guardarEstadoFcm(state: FcmTokenState) {
            this.state = state
        }
        override suspend fun limpiarEstadoFcm() {
            this.state = FcmTokenState()
        }
    }

    private class FakeSessionPersistence(
        private val onCerrarSesion: () -> Unit = {}
    ) : SessionPersistence {
        override suspend fun guardarSesionAuth(response: AuthResponse, ahoraMillis: Long): UserSession =
            TODO("No requerido en esta prueba")

        override suspend fun cerrarSesion() {
            onCerrarSesion()
        }
    }

    private class InMemoryViajeDao : ViajeDao {
        private val items = mutableListOf<Viaje>()

        override suspend fun insertarViaje(viaje: Viaje): Long {
            items.removeAll { it.ownerUserId == viaje.ownerUserId && it.id == viaje.id }
            items.add(viaje)
            return viaje.id
        }

        override suspend fun insertarViajes(viajes: List<Viaje>) {
            viajes.forEach { insertarViaje(it) }
        }

        override suspend fun obtenerViajes(ownerUserId: Long): List<Viaje> =
            items.filter { it.ownerUserId == ownerUserId }.sortedByDescending { it.id }

        override suspend fun obtenerViajesPorEstado(ownerUserId: Long, estado: EstadoViaje): List<Viaje> =
            items.filter { it.ownerUserId == ownerUserId && it.estado == estado }

        override suspend fun obtenerViajePorId(ownerUserId: Long, id: Long): Viaje? =
            items.find { it.ownerUserId == ownerUserId && it.id == id }

        override suspend fun actualizarViaje(viaje: Viaje) {
            insertarViaje(viaje)
        }

        override suspend fun eliminarViaje(viaje: Viaje) {
            items.removeAll { it.ownerUserId == viaje.ownerUserId && it.id == viaje.id }
        }

        override suspend fun eliminarViajesDeUsuario(ownerUserId: Long) {
            items.removeAll { it.ownerUserId == ownerUserId }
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
            for (i in items.indices) {
                val item = items[i]
                if (item.ownerUserId == ownerUserId && item.conductorId == conductorId) {
                    items[i] = item.copy(
                        promedioCalificacionConductor = promedio,
                        totalEvaluacionesConductor = total
                    )
                }
            }
        }
    }

    private class InMemoryAvisoDao : AvisoNotificacionDao {
        private var seq = 1L
        private val state = MutableStateFlow<List<AvisoNotificacion>>(emptyList())

        override suspend fun insertarAviso(aviso: AvisoNotificacion): Long {
            val lista = state.value
            val duplicado = lista.any { it.ownerUserId == aviso.ownerUserId && it.dedupeKey == aviso.dedupeKey }
            if (duplicado) return -1L
            val nuevoId = seq++
            state.value = lista + aviso.copy(id = nuevoId)
            return nuevoId
        }

        override suspend fun insertarAvisos(avisos: List<AvisoNotificacion>): List<Long> =
            avisos.map { insertarAviso(it) }

        override fun observarAvisos(ownerUserId: Long, limite: Int): Flow<List<AvisoNotificacion>> =
            state.map { list ->
                list.filter { it.ownerUserId == ownerUserId }
                    .sortedWith(compareByDescending<AvisoNotificacion> { it.recibidoEnEpochMillis }.thenByDescending { it.id })
                    .take(limite)
            }

        override suspend fun obtenerAvisos(ownerUserId: Long, limite: Int): List<AvisoNotificacion> =
            state.value.filter { it.ownerUserId == ownerUserId }
                .sortedWith(compareByDescending<AvisoNotificacion> { it.recibidoEnEpochMillis }.thenByDescending { it.id })
                .take(limite)

        override fun observarNoLeidos(ownerUserId: Long): Flow<Int> =
            state.map { list -> list.count { it.ownerUserId == ownerUserId && !it.leido } }

        override suspend fun contarPorTrasladoYEstado(ownerUserId: Long, trasladoId: Long, estado: String): Int =
            state.value.count { it.ownerUserId == ownerUserId && it.trasladoId == trasladoId && it.estado == estado }

        override suspend fun marcarComoLeido(ownerUserId: Long, avisoId: Long) {
            state.value = state.value.map {
                if (it.ownerUserId == ownerUserId && it.id == avisoId) it.copy(leido = true) else it
            }
        }

        override suspend fun marcarTrasladoComoLeido(ownerUserId: Long, trasladoId: Long) {
            state.value = state.value.map {
                if (it.ownerUserId == ownerUserId && it.trasladoId == trasladoId) it.copy(leido = true) else it
            }
        }

        override suspend fun marcarEstadosComoLeidos(ownerUserId: Long, trasladoId: Long, estados: List<String>) {
            val objetivos = estados.toSet()
            state.value = state.value.map {
                if (it.ownerUserId == ownerUserId && it.trasladoId == trasladoId && it.estado in objetivos) {
                    it.copy(leido = true)
                } else {
                    it
                }
            }
        }

        override suspend fun marcarTodosComoLeidos(ownerUserId: Long) {
            state.value = state.value.map {
                if (it.ownerUserId == ownerUserId) it.copy(leido = true) else it
            }
        }

        override suspend fun eliminarAvisosDeTraslado(ownerUserId: Long, trasladoId: Long) {
            state.value = state.value.filterNot {
                it.ownerUserId == ownerUserId && it.trasladoId == trasladoId
            }
        }

        override suspend fun eliminarAvisosDeTrasladoPorEstados(
            ownerUserId: Long,
            trasladoId: Long,
            estados: List<String>
        ) {
            val objetivos = estados.toSet()
            state.value = state.value.filterNot {
                it.ownerUserId == ownerUserId && it.trasladoId == trasladoId && it.estado in objetivos
            }
        }

        override suspend fun eliminarAvisosConTrasladoDeUsuario(ownerUserId: Long) {
            state.value = state.value.filterNot {
                it.ownerUserId == ownerUserId && it.trasladoId != null
            }
        }

        override suspend fun eliminarAvisosFueraDeTraslados(ownerUserId: Long, trasladoIds: List<Long>) {
            val permitidos = trasladoIds.toSet()
            state.value = state.value.filterNot {
                it.ownerUserId == ownerUserId && it.trasladoId != null && it.trasladoId !in permitidos
            }
        }

        override suspend fun eliminarAvisosDeUsuario(ownerUserId: Long) {
            state.value = state.value.filterNot { it.ownerUserId == ownerUserId }
        }

        override suspend fun eliminarTodosAvisos() {
            state.value = emptyList()
        }
    }

    private class FakeInterceptorChain(
        private val initialRequest: Request
    ) : Interceptor.Chain {
        var proceededRequest: Request? = null

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): okhttp3.Response {
            proceededRequest = request
            return okhttp3.Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }

    private open class StubFcmApiService : ApiService {
        override suspend fun obtenerConductores(): Response<List<ConductorDto>> = TODO()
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
        override suspend fun asignarEmpresaUsuario(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest): Response<UsuarioAuthDto> = TODO()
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
        override suspend fun iniciarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayResponse> = TODO()
        override suspend fun confirmarPagoWebpay(request: com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayRequest): Response<com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse> = TODO()
        override suspend fun evaluarTraslado(id: Long, request: com.example.proyectobelmonte1.data.remote.dto.EvaluarTrasladoRequest): Response<com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse> = TODO()
    }
}
