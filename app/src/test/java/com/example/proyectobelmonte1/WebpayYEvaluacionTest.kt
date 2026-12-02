package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.PagoWebpayRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.aViaje
import com.example.proyectobelmonte1.data.local.ViajeDao
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.*
import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.view.components.WebpayBrowserLauncher
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.http.Headers
import java.io.IOException
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

class WebpayYEvaluacionTest {

    private val gson = Gson()

    // --- 1. CONTRATO DTOs, SEGURIDAD Y HEADERS ---

    @Test
    fun serializaYDeserializaDtosWebpayYEvaluacionYRedactaTokensEnToString() {
        val initReq = IniciarWebpayRequest(
            trasladoId = 50L,
            monto = BigDecimal("25000"),
            returnUrl = null
        )
        val initReqJson = gson.toJson(initReq)
        assertTrue(initReqJson.contains("\"trasladoId\":50"))
        assertTrue(initReqJson.contains("\"monto\":25000"))
        assertFalse("returnUrl nulo no debe enviarse", initReqJson.contains("returnUrl"))

        val initRespJson = """
            {
              "trasladoId": 50,
              "monto": 25000,
              "buyOrder": "BEL-50-20261201",
              "sessionId": "SES-SECRET-999",
              "url": "https://webpay3gint.transbank.cl/webpayserver/initTransaction",
              "token": "01ab23cd45ef-TOKEN-SENSIBLE",
              "ambiente": "INTEGRACION"
            }
        """.trimIndent()
        val initResp = gson.fromJson(initRespJson, IniciarWebpayResponse::class.java)
        assertEquals(50L, initResp.trasladoId)
        assertEquals(BigDecimal("25000"), initResp.monto)
        assertEquals("BEL-50-20261201", initResp.buyOrder)
        assertEquals("INTEGRACION", initResp.ambienteSeguro)
        assertEquals("01ab23cd45ef-TOKEN-SENSIBLE", initResp.token)
        assertFalse("toString no debe exponer token", initResp.toString().contains("TOKEN-SENSIBLE"))
        assertFalse("toString no debe exponer sessionId", initResp.toString().contains("SES-SECRET-999"))

        val confReq = ConfirmarWebpayRequest(
            trasladoId = 50L,
            tokenWs = "01ab23cd45ef-TOKEN-SENSIBLE",
            cancelado = false,
            monto = BigDecimal("25000")
        )
        val confReqJson = gson.toJson(confReq)
        assertTrue(confReqJson.contains("\"tokenWs\":\"01ab23cd45ef-TOKEN-SENSIBLE\""))
        assertTrue(confReqJson.contains("\"cancelado\":false"))
        assertTrue(confReqJson.contains("\"monto\":25000"))
        assertFalse("toString no debe exponer tokenWs", confReq.toString().contains("TOKEN-SENSIBLE"))

        val confAprobado = gson.fromJson(
            """
            {
              "pagoId": 901,
              "trasladoId": 50,
              "monto": 25000,
              "metodoPago": "WEBPAY",
              "estadoPago": "APROBADO",
              "numeroBoleta": "BOL-2026-000501",
              "fechaPago": "2026-12-01T13:15:00-03:00"
            }
            """.trimIndent(),
            ConfirmarWebpayResponse::class.java
        )
        assertTrue(confAprobado.estaAprobado)
        assertFalse(confAprobado.estaRechazado)
        assertEquals("BOL-2026-000501", confAprobado.numeroBoleta)
        assertEquals("WEBPAY", confAprobado.metodoPagoSeguro)

        val confRechazado = gson.fromJson(
            """
            {
              "pagoId": 902,
              "trasladoId": 50,
              "monto": 25000,
              "metodoPago": "WEBPAY",
              "estadoPago": "RECHAZADO",
              "numeroBoleta": null,
              "fechaPago": "2026-12-01T13:16:00-03:00"
            }
            """.trimIndent(),
            ConfirmarWebpayResponse::class.java
        )
        assertTrue(confRechazado.estaRechazado)
        assertNull(confRechazado.numeroBoleta)

        val evalReq = EvaluarTrasladoRequest(calificacion = 5, comentario = "Excelente servicio")
        val evalReqJson = gson.toJson(evalReq)
        assertTrue(evalReqJson.contains("\"calificacion\":5"))
        assertTrue(evalReqJson.contains("\"comentario\":\"Excelente servicio\""))

        val evalResp = gson.fromJson(
            """
            {
              "evaluacionId": 301,
              "trasladoId": 50,
              "conductorId": 14,
              "calificacion": 5,
              "comentario": "Excelente servicio",
              "fechaCreacion": "2026-12-01T14:00:00-03:00",
              "promedioCalificacionConductor": 4.85,
              "totalEvaluacionesConductor": 12
            }
            """.trimIndent(),
            EvaluacionTrasladoResponse::class.java
        )
        assertEquals(301L, evalResp.evaluacionId)
        assertEquals(14L, evalResp.conductorId)
        assertEquals(4.85, evalResp.promedioCalificacionConductor ?: 0.0, 0.001)
        assertEquals(12, evalResp.totalEvaluacionesConductor)

        val conductor = gson.fromJson(
            """
            {
              "usuarioId": 14,
              "nombreCompleto": "Carlos Conductor",
              "promedioCalificacionConductor": 4.8,
              "totalEvaluacionesConductor": 12
            }
            """.trimIndent(),
            ConductorDto::class.java
        )
        assertEquals(
            "Carlos Conductor (#14) · ★ 4.8 (12 evaluaciones)",
            FormHelpers.etiquetaConductor(conductor)
        )
    }

    @Test
    fun endpointsSensiblesDeclaranCacheControlNoStoreYAuthInterceptorAdjuntaBearer() {
        val metodosEsperados = listOf("iniciarPagoWebpay", "confirmarPagoWebpay", "evaluarTraslado")
        metodosEsperados.forEach { nombre ->
            val method = ApiService::class.java.declaredMethods.firstOrNull { it.name == nombre }
            assertNotNull("Debe existir el método $nombre en ApiService", method)
            val headers = method!!.getAnnotation(Headers::class.java)?.value?.toList().orEmpty()
            assertTrue(
                "El endpoint $nombre debe incluir Cache-Control: no-store",
                headers.any { it.equals("Cache-Control: no-store", ignoreCase = true) }
            )
        }

        val interceptor = AuthInterceptor(TokenProvider { "jwt-token-valido" })
        listOf(
            "http://10.0.2.2:8080/api/pagos/webpay/iniciar",
            "http://10.0.2.2:8080/api/pagos/webpay/confirmar",
            "http://10.0.2.2:8080/api/traslados/50/evaluar"
        ).forEach { url ->
            val chain = FakeInterceptorChain(Request.Builder().url(url).build())
            interceptor.intercept(chain)
            assertEquals("Bearer jwt-token-valido", chain.proceededRequest?.header("Authorization"))
        }

        // Verificar que la entidad Room Viaje no persiste ningún token transitorio de Webpay
        val camposViaje = Viaje::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(camposViaje.any { it.contains("token") || it.contains("sessionid") })
    }

    // --- 2. CU-13: REPOSITORIO WEBPAY ---

    @Test
    fun pagoWebpayIniciarYConfirmarAprobadoEmiteBoletaYActualizaCacheLocalSinToken() = runBlocking {
        val dao = InMemoryViajeDao()
        dao.insertarViaje(viajeDemo(id = 50L, ownerUserId = 10L, estado = EstadoViaje.ASIGNADO))
        dao.insertarViaje(viajeDemo(id = 50L, ownerUserId = 99L, estado = EstadoViaje.ASIGNADO))

        var capturedConfirmReq: ConfirmarWebpayRequest? = null
        val api = object : StubApiService() {
            override suspend fun iniciarPagoWebpay(request: IniciarWebpayRequest): Response<IniciarWebpayResponse> {
                assertEquals(50L, request.trasladoId)
                assertEquals(BigDecimal("25000"), request.monto)
                return Response.success(
                    IniciarWebpayResponse(
                        trasladoId = 50L,
                        monto = BigDecimal("25000"),
                        buyOrder = "BEL-50",
                        sessionId = "SES-1",
                        url = "https://webpay3gint.transbank.cl/webpayserver/initTransaction",
                        token = "tok-transitorio-123",
                        ambiente = "INTEGRACION"
                    )
                )
            }

            override suspend fun confirmarPagoWebpay(request: ConfirmarWebpayRequest): Response<ConfirmarWebpayResponse> {
                capturedConfirmReq = request
                return Response.success(
                    ConfirmarWebpayResponse(
                        pagoId = 700L,
                        trasladoId = 50L,
                        monto = BigDecimal("25000"),
                        metodoPago = "WEBPAY",
                        estadoPago = "APROBADO",
                        numeroBoleta = "BOL-2026-000501",
                        fechaPago = "2026-12-01T13:15:00-03:00"
                    )
                )
            }
        }

        val repo = PagoWebpayRepository(apiService = api, viajeDao = dao, ownerUserIdProvider = { 10L })

        val initRes = repo.iniciarPagoWebpay(trasladoId = 50L, monto = BigDecimal("25000"))
        assertTrue(initRes is Resultado.Exito)
        val inicio = (initRes as Resultado.Exito).datos
        assertEquals("INTEGRACION", inicio.ambienteSeguro)
        assertEquals("tok-transitorio-123", inicio.token)

        val confRes = repo.confirmarPagoWebpay(
            trasladoId = 50L,
            tokenWs = inicio.token!!,
            cancelado = false,
            monto = BigDecimal("25000")
        )
        assertTrue(confRes is Resultado.Exito)
        val confirmacion = (confRes as Resultado.Exito).datos
        assertEquals("APROBADO", confirmacion.estadoPagoNormalizado)
        assertEquals("BOL-2026-000501", confirmacion.numeroBoleta)
        assertEquals(false, capturedConfirmReq?.cancelado)

        // Verifica caché local actualizada para ownerUserId = 10 sin afectar al usuario 99
        val cached10 = dao.obtenerViajePorId(10L, 50L)
        val cached99 = dao.obtenerViajePorId(99L, 50L)
        assertEquals("APROBADO", cached10?.estadoPago)
        assertEquals("BOL-2026-000501", cached10?.numeroBoleta)
        assertEquals("WEBPAY", cached10?.metodoPago)
        assertNull("El aislamiento por ownerUserId no debe contaminar al usuario 99", cached99?.estadoPago)
    }

    @Test
    fun pagoWebpayConfirmarRechazadoOCanceladoSinBoletaYManejoErroresHttpYRed() = runBlocking {
        val dao = InMemoryViajeDao()
        dao.insertarViaje(viajeDemo(id = 60L, ownerUserId = 10L, estado = EstadoViaje.EN_CURSO))

        // Rechazado / cancelado
        val apiRechazo = object : StubApiService() {
            override suspend fun confirmarPagoWebpay(request: ConfirmarWebpayRequest): Response<ConfirmarWebpayResponse> {
                assertTrue(request.cancelado)
                return Response.success(
                    ConfirmarWebpayResponse(
                        pagoId = 701L,
                        trasladoId = 60L,
                        monto = BigDecimal("18000"),
                        metodoPago = "WEBPAY",
                        estadoPago = "RECHAZADO",
                        numeroBoleta = null,
                        fechaPago = "2026-12-01T13:20:00-03:00"
                    )
                )
            }
        }
        val repoRechazo = PagoWebpayRepository(apiRechazo, dao) { 10L }
        val resRechazo = repoRechazo.confirmarPagoWebpay(60L, "tok-cancel", cancelado = true, monto = BigDecimal("18000"))
        assertTrue(resRechazo is Resultado.Exito)
        assertTrue((resRechazo as Resultado.Exito).datos.estaRechazado)
        assertNull(resRechazo.datos.numeroBoleta)
        assertEquals("RECHAZADO", dao.obtenerViajePorId(10L, 60L)?.estadoPago)
        assertNull(dao.obtenerViajePorId(10L, 60L)?.numeroBoleta)

        // Validaciones locales
        assertTrue(repoRechazo.iniciarPagoWebpay(60L, BigDecimal.ZERO) is Resultado.ErrorNegocio)
        assertTrue(repoRechazo.confirmarPagoWebpay(60L, "   ", false, BigDecimal("1000")) is Resultado.ErrorNegocio)

        // Errores HTTP 403, 404, 409, 503 y fallo de red
        for (code in listOf(403, 404, 409, 503)) {
            val apiErr = object : StubApiService() {
                override suspend fun iniciarPagoWebpay(request: IniciarWebpayRequest): Response<IniciarWebpayResponse> =
                    Response.error(code, """{"error":""}""".toResponseBody("application/json".toMediaType()))

                override suspend fun confirmarPagoWebpay(request: ConfirmarWebpayRequest): Response<ConfirmarWebpayResponse> =
                    Response.error(code, """{"error":""}""".toResponseBody("application/json".toMediaType()))
            }
            val repoErr = PagoWebpayRepository(apiErr, dao) { 10L }
            val rInit = repoErr.iniciarPagoWebpay(60L, BigDecimal("18000"))
            val rConf = repoErr.confirmarPagoWebpay(60L, "tok", false, BigDecimal("18000"))
            assertEquals(code, (rInit as Resultado.ErrorNegocio).codigo)
            assertTrue(rInit.mensaje.isNotBlank())
            assertEquals(code, (rConf as Resultado.ErrorNegocio).codigo)
            assertTrue(rConf.mensaje.isNotBlank())
        }

        val apiRed = object : StubApiService() {
            override suspend fun iniciarPagoWebpay(request: IniciarWebpayRequest): Response<IniciarWebpayResponse> {
                throw IOException("Sin red")
            }
            override suspend fun confirmarPagoWebpay(request: ConfirmarWebpayRequest): Response<ConfirmarWebpayResponse> {
                throw IOException("Sin red")
            }
        }
        val repoRed = PagoWebpayRepository(apiRed, dao) { 10L }
        assertTrue(repoRed.iniciarPagoWebpay(60L, BigDecimal("10000")) is Resultado.ErrorRed)
        assertTrue(repoRed.confirmarPagoWebpay(60L, "tok", false, BigDecimal("10000")) is Resultado.ErrorRed)
    }

    // --- 3. CU-14: EVALUACIÓN DE TRASLADOS FINALIZADOS ---

    @Test
    fun evaluarTrasladoFinalizado201ActualizaCacheLocalYPromedioConductorAisladoPorUsuario() = runBlocking {
        val dao = InMemoryViajeDao()
        // Dos traslados del mismo conductor para el usuario 10, y uno para el usuario 20
        dao.insertarViajes(
            listOf(
                viajeDemo(id = 100L, ownerUserId = 10L, estado = EstadoViaje.FINALIZADO, conductorId = 7L),
                viajeDemo(id = 101L, ownerUserId = 10L, estado = EstadoViaje.ASIGNADO, conductorId = 7L),
                viajeDemo(id = 100L, ownerUserId = 20L, estado = EstadoViaje.FINALIZADO, conductorId = 7L)
            )
        )

        var reqRecibido: EvaluarTrasladoRequest? = null
        val api = object : StubApiService() {
            override suspend fun evaluarTraslado(
                id: Long,
                request: EvaluarTrasladoRequest
            ): Response<EvaluacionTrasladoResponse> {
                assertEquals(100L, id)
                reqRecibido = request
                return Response.success(
                    201,
                    EvaluacionTrasladoResponse(
                        evaluacionId = 555L,
                        trasladoId = 100L,
                        conductorId = 7L,
                        calificacion = request.calificacion,
                        comentario = request.comentario,
                        fechaCreacion = "2026-12-01T14:30:00-03:00",
                        promedioCalificacionConductor = 4.75,
                        totalEvaluacionesConductor = 4
                    )
                )
            }
        }

        val repo = ViajeRepository(viajeDao = dao, apiService = api, ownerUserIdProvider = { 10L })
        val res = repo.evaluarTraslado(
            trasladoId = 100L,
            calificacion = 5,
            comentario = "   Muy puntual y cordial   "
        )

        assertTrue(res is Resultado.Exito)
        assertEquals("Muy puntual y cordial", reqRecibido?.comentario)

        val v100 = dao.obtenerViajePorId(10L, 100L)
        val v101 = dao.obtenerViajePorId(10L, 101L)
        val vOtroUsuario = dao.obtenerViajePorId(20L, 100L)

        assertEquals(true, v100?.evaluado)
        assertEquals(5, v100?.calificacion)
        assertEquals("Muy puntual y cordial", v100?.comentarioEvaluacion)
        assertEquals(4.75, v100?.promedioCalificacionConductor ?: 0.0, 0.001)
        assertEquals(4, v100?.totalEvaluacionesConductor)

        // El otro traslado del mismo conductor en el mismo usuario recibe la reputación actualizada
        assertEquals(4.75, v101?.promedioCalificacionConductor ?: 0.0, 0.001)
        assertEquals(4, v101?.totalEvaluacionesConductor)

        // El otro usuario permanece completamente aislado
        assertFalse(vOtroUsuario?.evaluado == true)
        assertNull(vOtroUsuario?.promedioCalificacionConductor)
    }

    @Test
    fun evaluarTrasladoValidaRangoYComentarioOpcionalYManejaErrores400_403_404_409() = runBlocking {
        val dao = InMemoryViajeDao()
        dao.insertarViaje(viajeDemo(id = 200L, ownerUserId = 10L, estado = EstadoViaje.FINALIZADO, conductorId = 7L))

        var ultimoComentarioEnviado: String? = "no-llamado"
        val apiOkSinComentario = object : StubApiService() {
            override suspend fun evaluarTraslado(
                id: Long,
                request: EvaluarTrasladoRequest
            ): Response<EvaluacionTrasladoResponse> {
                ultimoComentarioEnviado = request.comentario
                return Response.success(
                    201,
                    EvaluacionTrasladoResponse(
                        evaluacionId = 556L,
                        trasladoId = id,
                        conductorId = 7L,
                        calificacion = request.calificacion,
                        comentario = null,
                        fechaCreacion = "2026-12-01T15:00:00-03:00",
                        promedioCalificacionConductor = 4.0,
                        totalEvaluacionesConductor = 1
                    )
                )
            }
        }
        val repoOk = ViajeRepository(dao, apiOkSinComentario) { 10L }

        // Validaciones rango 1..5 y máximo 255 chars
        assertEquals(400, (repoOk.evaluarTraslado(200L, 0, null) as Resultado.ErrorNegocio).codigo)
        assertEquals(400, (repoOk.evaluarTraslado(200L, 6, null) as Resultado.ErrorNegocio).codigo)
        assertEquals(400, (repoOk.evaluarTraslado(200L, 4, "a".repeat(256)) as Resultado.ErrorNegocio).codigo)

        // Comentario en blanco se envía como null (opcional)
        val okRes = repoOk.evaluarTraslado(200L, 4, "   ")
        assertTrue(okRes is Resultado.Exito)
        assertNull(ultimoComentarioEnviado)

        // Errores HTTP 400, 403, 404 (borra caché obsoleta) y 409
        for (code in listOf(400, 403, 409, 404)) {
            val apiErr = object : StubApiService() {
                override suspend fun evaluarTraslado(
                    id: Long,
                    request: EvaluarTrasladoRequest
                ): Response<EvaluacionTrasladoResponse> =
                    Response.error(code, """{"error":""}""".toResponseBody("application/json".toMediaType()))
            }
            val repoErr = ViajeRepository(dao, apiErr) { 10L }
            val r = repoErr.evaluarTraslado(200L, 5, "ok")
            assertEquals(code, (r as Resultado.ErrorNegocio).codigo)
            assertTrue(r.mensaje.isNotBlank())
        }
        assertNull("Ante 404 debe eliminarse el traslado obsoleto de la caché local", dao.obtenerViajePorId(10L, 200L))
    }

    // --- 4. REGLAS UI Y HELPERS ---

    @Test
    fun reglasElegibilidadWebpayYEvaluacionYActualizacionPromedioConductor() {
        // CU-13: solo ADMINISTRADOR, no CANCELADO, no APROBADO, con red
        assertTrue(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "PENDIENTE", null, modoOffline = false))
        assertTrue(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "ASIGNADO", "RECHAZADO", modoOffline = false))
        assertTrue(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "FINALIZADO", null, modoOffline = false))
        assertFalse(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "ASIGNADO", "APROBADO", modoOffline = false))
        assertFalse(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "CANCELADO", null, modoOffline = false))
        assertFalse(TrasladoUiRules.puedePagarWebpay("ADMINISTRADOR", "ASIGNADO", null, modoOffline = true))
        assertFalse(TrasladoUiRules.puedePagarWebpay("SOLICITANTE", "ASIGNADO", null, modoOffline = false))
        assertFalse(TrasladoUiRules.puedePagarWebpay("CONDUCTOR", "ASIGNADO", null, modoOffline = false))

        // CU-14: solo FINALIZADO, no evaluado previamente, únicamente SOLICITANTE (pasajero), con red
        assertTrue(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "FINALIZADO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("ADMINISTRADOR", "FINALIZADO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "FINALIZADO", evaluado = true, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "EN_CURSO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "ASIGNADO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "CANCELADO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("CONDUCTOR", "FINALIZADO", evaluado = false, modoOffline = false))
        assertFalse(TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", "FINALIZADO", evaluado = false, modoOffline = true))

        // Validación de monto y formato CLP
        assertEquals(BigDecimal("25000"), TrasladoUiRules.validarMontoWebpay("25.000"))
        assertEquals(BigDecimal("25000"), TrasladoUiRules.validarMontoWebpay("$25000"))
        assertNull(TrasladoUiRules.validarMontoWebpay("0"))
        assertNull(TrasladoUiRules.validarMontoWebpay("-500"))
        assertEquals("$25.000", TrasladoUiRules.formatearMontoClp(BigDecimal("25000")))

        // Formato reputación conductor
        assertEquals("★ 5.0 (1 evaluación)", TrasladoUiRules.formatearReputacionConductor(5.0, 1))
        assertEquals("★ 4.8 (12 evaluaciones)", TrasladoUiRules.formatearReputacionConductor(4.8, 12))
        assertNull(TrasladoUiRules.formatearReputacionConductor(4.8, 0))

        // Propagación de evaluación y reputación en lista de traslados
        val t1 = TrasladoResponse(id = 1L, conductorId = 7L, estado = "FINALIZADO")
        val t2 = TrasladoResponse(id = 2L, conductorId = 7L, estado = "ASIGNADO")
        val t3 = TrasladoResponse(id = 3L, conductorId = 9L, estado = "ASIGNADO")
        val eval = EvaluacionTrasladoResponse(
            evaluacionId = 10L,
            trasladoId = 1L,
            conductorId = 7L,
            calificacion = 5,
            comentario = "Impecable",
            fechaCreacion = "2026-12-01T14:00:00Z",
            promedioCalificacionConductor = 4.9,
            totalEvaluacionesConductor = 10
        )
        val t1Actualizado = TrasladoUiRules.aplicarEvaluacionEnTraslado(t1, eval)
        assertTrue(t1Actualizado.estaEvaluado)
        assertEquals(5, t1Actualizado.calificacion)
        val listaPropagada = TrasladoUiRules.aplicarReputacionConductorEnLista(
            listOf(t1Actualizado, t2, t3),
            conductorId = 7L,
            promedio = 4.9,
            totalEvaluaciones = 10
        )
        assertEquals(4.9, listaPropagada[1].promedioCalificacionConductor ?: 0.0, 0.001)
        assertEquals(10, listaPropagada[1].totalEvaluacionesConductor)
        assertNull(listaPropagada[2].promedioCalificacionConductor)

        // Mapeo aViaje incluye resumen no sensible de pago y evaluación
        val conPagoYEval = TrasladoUiRules.aplicarPagoEnTraslado(
            t1Actualizado,
            ConfirmarWebpayResponse(
                pagoId = 1L,
                trasladoId = 1L,
                monto = BigDecimal("30000"),
                metodoPago = "WEBPAY",
                estadoPago = "APROBADO",
                numeroBoleta = "BOL-2026-000501",
                fechaPago = "2026-12-01T14:10:00Z"
            )
        )
        val viaje = conPagoYEval.aViaje(ownerUserId = 10L)
        assertEquals("APROBADO", viaje.estadoPago)
        assertEquals("BOL-2026-000501", viaje.numeroBoleta)
        assertTrue(viaje.evaluado)
        assertEquals(5, viaje.calificacion)
        assertEquals(4.9, viaje.promedioCalificacionConductor ?: 0.0, 0.001)

        // Validación segura de URL Webpay y construcción de URL de checkout con token_ws
        assertNotNull(WebpayBrowserLauncher.validarUrlWebpay("https://webpay3gint.transbank.cl/init", isDebug = false))
        assertNull(WebpayBrowserLauncher.validarUrlWebpay("http://10.0.2.2:8080/webpay", isDebug = false))
        assertNotNull(WebpayBrowserLauncher.validarUrlWebpay("http://10.0.2.2:8080/webpay", isDebug = true))
        assertNull(WebpayBrowserLauncher.validarUrlWebpay("javascript:alert(1)", isDebug = true))

        assertEquals(
            "https://webpay3gint.transbank.cl/webpayserver/initTransaction?token_ws=abc123",
            WebpayBrowserLauncher.construirUrlCheckoutWebpay(
                rawUrl = "https://webpay3gint.transbank.cl/webpayserver/initTransaction",
                token = "abc123",
                isDebug = false
            )
        )
        assertEquals(
            "https://webpay3gint.transbank.cl/webpayserver/initTransaction?token_ws=existente",
            WebpayBrowserLauncher.construirUrlCheckoutWebpay(
                rawUrl = "https://webpay3gint.transbank.cl/webpayserver/initTransaction?token_ws=existente",
                token = "nuevo",
                isDebug = false
            )
        )
        assertNull(
            WebpayBrowserLauncher.construirUrlCheckoutWebpay(
                rawUrl = "javascript:alert(1)",
                token = "abc123",
                isDebug = true
            )
        )
    }

    @Test
    fun normalizacionDtoSoportaFormatosAlternativosDePagoYEvaluacionYEstadoCobroSolicitante() {
        val gson = Gson()

        val jsonPagadoAlternativo = """
            {
              "id": 301,
              "estado": "FINALIZADO",
              "estado_pago": "PAGADO",
              "numero_boleta": "BOL-2026-000801",
              "monto_pago": 28500
            }
        """.trimIndent()
        val tPagado = gson.fromJson(jsonPagadoAlternativo, TrasladoResponse::class.java)
        assertEquals("APROBADO", tPagado.estadoPagoNormalizado)
        assertTrue(tPagado.pagoAprobado)
        assertEquals("BOL-2026-000801", tPagado.numeroBoletaEfectivo)
        assertEquals(
            "Pagado · Boleta BOL-2026-000801",
            TrasladoUiRules.estadoCobroViaje(tPagado.estadoSeguro, tPagado.estadoPagoNormalizado, tPagado.numeroBoletaEfectivo)
        )

        val jsonAnidado = """
            {
              "id": 302,
              "estado": "FINALIZADO",
              "pago": {
                "pagoId": 99,
                "estado": "COMPLETADO",
                "numeroBoleta": "BOL-2026-000802",
                "monto": 19900
              },
              "evaluacion": {
                "id": 44,
                "calificacion": 5,
                "comentario": "Excelente servicio"
              }
            }
        """.trimIndent()
        val tAnidado = gson.fromJson(jsonAnidado, TrasladoResponse::class.java)
        assertEquals("APROBADO", tAnidado.estadoPagoNormalizado)
        assertEquals("BOL-2026-000802", tAnidado.numeroBoletaEfectivo)
        assertTrue(tAnidado.estaEvaluado)
        assertEquals(5, tAnidado.calificacionEfectiva)
        assertEquals("Excelente servicio", tAnidado.comentarioEvaluacionEfectivo)
        assertFalse(
            TrasladoUiRules.puedeEvaluarTraslado("SOLICITANTE", tAnidado.estadoSeguro, tAnidado.estaEvaluado, modoOffline = false)
        )
    }

    @Test
    fun obtenerTrasladosRemotosPreservaPagoAprobadoYEvaluacionPorOwnerSinAfectarOtroUsuario() = runBlocking {
        val dao = InMemoryViajeDao()
        dao.insertarViajes(
            listOf(
                viajeDemo(id = 400L, ownerUserId = 10L, estado = EstadoViaje.FINALIZADO).copy(
                    estadoPago = "APROBADO",
                    numeroBoleta = "BOL-2026-000400",
                    evaluado = true,
                    calificacion = 5,
                    numeroVuelo = "LA123"
                ),
                viajeDemo(id = 400L, ownerUserId = 20L, estado = EstadoViaje.FINALIZADO)
            )
        )

        val api = object : StubApiService() {
            override suspend fun obtenerTraslados(): Response<List<TrasladoResponse>> =
                Response.success(
                    listOf(
                        TrasladoResponse(
                            id = 400L,
                            estado = "FINALIZADO",
                            numeroVuelo = null,
                            estadoPago = null,
                            evaluado = null
                        )
                    )
                )
        }

        val repoOwner10 = ViajeRepository(viajeDao = dao, apiService = api, ownerUserIdProvider = { 10L })
        val res10 = repoOwner10.obtenerTrasladosRemotos(10L) as Resultado.Exito
        val t10 = res10.datos.first()
        assertEquals("APROBADO", t10.estadoPagoNormalizado)
        assertEquals("BOL-2026-000400", t10.numeroBoletaEfectivo)
        assertTrue(t10.estaEvaluado)
        assertEquals(5, t10.calificacionEfectiva)
        assertNull("numeroVuelo limpiado en servidor no debe restaurarse desde caché", t10.numeroVuelo)

        // Usuario 20 permanece aislado sin recibir datos de Room del usuario 10
        val cached20 = dao.obtenerViajePorId(20L, 400L)
        assertNull(cached20?.estadoPago)
        assertFalse(cached20?.evaluado == true)
    }

    private fun viajeDemo(
        id: Long,
        ownerUserId: Long,
        estado: EstadoViaje,
        conductorId: Long? = null
    ) = Viaje(
        id = id,
        ownerUserId = ownerUserId,
        pasajero = "Pasajero #1",
        fecha = "2026-12-01",
        hora = "10:00",
        origen = "Providencia 1234",
        destino = "Aeropuerto SCL",
        estado = estado,
        conductorId = conductorId
    )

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
