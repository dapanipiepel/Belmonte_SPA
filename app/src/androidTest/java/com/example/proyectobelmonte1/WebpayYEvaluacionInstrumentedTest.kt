package com.example.proyectobelmonte1

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme
import com.example.proyectobelmonte1.view.components.TarjetaEvaluacionTraslado
import com.example.proyectobelmonte1.view.components.TarjetaPagoWebpay
import com.example.proyectobelmonte1.viewmodel.PagoWebpayPendiente
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

@RunWith(AndroidJUnit4::class)
class WebpayYEvaluacionInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migracion4A5PreservaViajesYPermiteActualizarReputacionAisladaPorOwner() {
        val dbName = "test_belmonte_mig_4_5_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `viajes` (
                                `id` INTEGER NOT NULL,
                                `ownerUserId` INTEGER NOT NULL,
                                `pasajero` TEXT NOT NULL,
                                `fecha` TEXT NOT NULL,
                                `hora` TEXT NOT NULL,
                                `origen` TEXT NOT NULL,
                                `latitudOrigen` REAL,
                                `longitudOrigen` REAL,
                                `destino` TEXT NOT NULL,
                                `latitudDestino` REAL,
                                `longitudDestino` REAL,
                                `numeroVuelo` TEXT,
                                `estado` TEXT NOT NULL,
                                `conductor` TEXT,
                                `cantidadPasajeros` INTEGER NOT NULL,
                                `conductorId` INTEGER,
                                `vehiculoId` INTEGER,
                                PRIMARY KEY(`ownerUserId`, `id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `viajes` (
                                `id`, `ownerUserId`, `pasajero`, `fecha`, `hora`, `origen`, `destino`, `estado`, `cantidadPasajeros`, `conductorId`
                            ) VALUES (50, 10, 'Pasajero #1', '2026-12-01', '10:00', 'Origen', 'Destino', 'FINALIZADO', 1, 7)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val sqlite = helper.writableDatabase
            AppDatabase.MIGRATION_4_5.migrate(sqlite)

            sqlite.query(
                "SELECT estadoPago, numeroBoleta, evaluado, promedioCalificacionConductor FROM viajes WHERE ownerUserId = 10 AND id = 50"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
                assertEquals(0, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun daoActualizaReputacionConductorAisladaPorOwnerUserId() = runBlocking {
        val dao = db.viajeDao()
        dao.insertarViajes(
            listOf(
                Viaje(
                    id = 1L,
                    ownerUserId = 10L,
                    pasajero = "P1",
                    fecha = "2026-12-01",
                    hora = "09:00",
                    origen = "A",
                    destino = "B",
                    estado = EstadoViaje.FINALIZADO,
                    conductorId = 7L,
                    estadoPago = "APROBADO",
                    numeroBoleta = "BOL-2026-000501"
                ),
                Viaje(
                    id = 1L,
                    ownerUserId = 20L,
                    pasajero = "P2",
                    fecha = "2026-12-01",
                    hora = "09:00",
                    origen = "A",
                    destino = "B",
                    estado = EstadoViaje.FINALIZADO,
                    conductorId = 7L
                )
            )
        )

        dao.actualizarReputacionConductor(ownerUserId = 10L, conductorId = 7L, promedio = 4.9, total = 8)

        val u10 = dao.obtenerViajePorId(10L, 1L)
        val u20 = dao.obtenerViajePorId(20L, 1L)
        assertEquals(4.9, u10?.promedioCalificacionConductor ?: 0.0, 0.001)
        assertEquals(8, u10?.totalEvaluacionesConductor)
        assertEquals("BOL-2026-000501", u10?.numeroBoleta)
        assertNull(u20?.promedioCalificacionConductor)
    }

    @Test
    fun tarjetaPagoWebpayAprobadoMuestraBoletaYBloqueaNuevoPago() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaPagoWebpay(
                    trasladoId = 50L,
                    estadoTraslado = "ASIGNADO",
                    esAdministrador = true,
                    modoOffline = false,
                    estadoPago = "APROBADO",
                    numeroBoleta = "BOL-2026-000501",
                    fechaPago = "2026-12-01T13:15:00-03:00",
                    montoPago = BigDecimal("25000"),
                    metodoPago = "WEBPAY",
                    pagoPendiente = null,
                    procesando = false,
                    errorMensaje = null,
                    onIniciarPago = {},
                    onAbrirWebpayNuevamente = {},
                    onConfirmarPago = {},
                    onDescartarPendiente = {},
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Pago APROBADO · WEBPAY").assertIsDisplayed()
        composeRule.onNodeWithText("Boleta: BOL-2026-000501").assertIsDisplayed()
        composeRule.onNodeWithText("Pagar con Webpay (Integración)").assertDoesNotExist()
    }

    @Test
    fun tarjetaPagoWebpayPendienteNoExponeTokenYPermiteConfirmarOCancelar() {
        var ultimoCancelado: Boolean? = null
        val pendiente = PagoWebpayPendiente(
            trasladoId = 50L,
            monto = BigDecimal("25000"),
            buyOrder = "BEL-50",
            sessionId = "SES-OCULTA",
            url = "https://webpay3gint.transbank.cl/init",
            token = "TOKEN-SECRETO-NO-MOSTRAR",
            ambiente = "INTEGRACION"
        )

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaPagoWebpay(
                    trasladoId = 50L,
                    estadoTraslado = "ASIGNADO",
                    esAdministrador = true,
                    modoOffline = false,
                    estadoPago = null,
                    numeroBoleta = null,
                    fechaPago = null,
                    montoPago = null,
                    metodoPago = null,
                    pagoPendiente = pendiente,
                    procesando = false,
                    errorMensaje = null,
                    onIniciarPago = {},
                    onAbrirWebpayNuevamente = {},
                    onConfirmarPago = { ultimoCancelado = it },
                    onDescartarPendiente = {},
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Sesión Webpay en curso (INTEGRACION)").assertIsDisplayed()
        composeRule.onNodeWithText("Orden de compra: BEL-50").assertIsDisplayed()
        composeRule.onNodeWithText("TOKEN-SECRETO-NO-MOSTRAR").assertDoesNotExist()
        composeRule.onNodeWithText("Confirmar pago Webpay").assertIsDisplayed().performClick()
        assertEquals(false, ultimoCancelado)
        composeRule.onNodeWithText("Informar cancelación").assertIsDisplayed().performClick()
        assertEquals(true, ultimoCancelado)
    }

    @Test
    fun tarjetaEvaluacionTrasladoExigeEstrellasYPermiteEnviarConComentarioOpcional() {
        var calificacionEnviada = 0
        var comentarioEnviado: String? = null

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaEvaluacionTraslado(
                    trasladoId = 50L,
                    estadoTraslado = "FINALIZADO",
                    rolUsuario = "SOLICITANTE",
                    modoOffline = false,
                    evaluado = false,
                    calificacionActual = null,
                    comentarioActual = null,
                    fechaEvaluacion = null,
                    conductorNombre = "Carlos Conductor",
                    promedioConductor = 4.5,
                    totalEvaluacionesConductor = 6,
                    enviando = false,
                    errorMensaje = null,
                    onEnviarEvaluacion = { cal, com ->
                        calificacionEnviada = cal
                        comentarioEnviado = com
                    },
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Enviar calificación").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("5 estrellas").performClick()
        composeRule.onNodeWithText("Comentario (opcional)").performTextInput("Excelente viaje")
        composeRule.onNodeWithText("Enviar calificación").assertIsEnabled().performClick()

        assertEquals(5, calificacionEnviada)
        assertEquals("Excelente viaje", comentarioEnviado)
    }

    @Test
    fun migracion5A6PreservaViajesYAgregaColumnasDeRutaYTarifa() {
        val dbName = "test_belmonte_mig_5_6_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `viajes` (
                                `id` INTEGER NOT NULL,
                                `ownerUserId` INTEGER NOT NULL,
                                `pasajero` TEXT NOT NULL,
                                `fecha` TEXT NOT NULL,
                                `hora` TEXT NOT NULL,
                                `origen` TEXT NOT NULL,
                                `latitudOrigen` REAL,
                                `longitudOrigen` REAL,
                                `destino` TEXT NOT NULL,
                                `latitudDestino` REAL,
                                `longitudDestino` REAL,
                                `numeroVuelo` TEXT,
                                `estado` TEXT NOT NULL,
                                `conductor` TEXT,
                                `cantidadPasajeros` INTEGER NOT NULL,
                                `conductorId` INTEGER,
                                `vehiculoId` INTEGER,
                                `estadoPago` TEXT,
                                `numeroBoleta` TEXT,
                                `fechaPago` TEXT,
                                `montoPago` REAL,
                                `metodoPago` TEXT,
                                `evaluado` INTEGER NOT NULL DEFAULT 0,
                                `calificacion` INTEGER,
                                `comentarioEvaluacion` TEXT,
                                `fechaEvaluacion` TEXT,
                                `promedioCalificacionConductor` REAL,
                                `totalEvaluacionesConductor` INTEGER,
                                PRIMARY KEY(`ownerUserId`, `id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `viajes` (
                                `id`, `ownerUserId`, `pasajero`, `fecha`, `hora`, `origen`, `destino`, `estado`, `cantidadPasajeros`, `conductorId`
                            ) VALUES (77, 10, 'Pasajero #1', '2026-12-01', '10:00', 'Providencia', 'Aeropuerto', 'ASIGNADO', 1, 7)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val sqlite = helper.writableDatabase
            AppDatabase.MIGRATION_5_6.migrate(sqlite)

            sqlite.query(
                "SELECT distanciaKm, duracionEstimadaMinutos, montoCalculado, fuenteRuta FROM viajes WHERE ownerUserId = 10 AND id = 77"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun tarjetaPagoWebpayMuestraRutaYMontoCalculadoSinCampoLibreYEnviaMontoCalculado() {
        var montoEnviado: BigDecimal? = null
        val montoSistema = BigDecimal("31500")

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaPagoWebpay(
                    trasladoId = 50L,
                    estadoTraslado = "FINALIZADO",
                    esAdministrador = true,
                    modoOffline = false,
                    estadoPago = null,
                    numeroBoleta = null,
                    fechaPago = null,
                    montoPago = null,
                    metodoPago = null,
                    montoCalculado = montoSistema,
                    distanciaKm = 21.4,
                    duracionEstimadaMinutos = 34,
                    fuenteRuta = "RUTA_VIAL",
                    calculandoRuta = false,
                    pagoPendiente = null,
                    procesando = false,
                    errorMensaje = null,
                    onIniciarPago = { montoEnviado = it },
                    onAbrirWebpayNuevamente = {},
                    onConfirmarPago = {},
                    onDescartarPendiente = {},
                    onLimpiarError = {}
                )
            }
        }

        // No debe existir campo editable manual para que el administrador invente el monto
        composeRule.onNodeWithText("Monto a pagar (CLP)").assertDoesNotExist()
        // Debe mostrar distancia, tiempo, monto calculado y estado de cobro al finalizar
        composeRule.onNodeWithText("Distancia: 21,4 km · Tiempo est.: 34 min").assertIsDisplayed()
        composeRule.onNodeWithText("$31.500").assertIsDisplayed()
        composeRule.onNodeWithText("Viaje finalizado · Pendiente de cobro", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Pagar $31.500 con Webpay (Integración)").assertIsEnabled().performClick()

        assertEquals(montoSistema, montoEnviado)
    }

    @Test
    fun tarjetaEvaluacionTrasladoBloqueaCalificacionParaAdministrador() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaEvaluacionTraslado(
                    trasladoId = 51L,
                    estadoTraslado = "FINALIZADO",
                    rolUsuario = "ADMINISTRADOR",
                    modoOffline = false,
                    evaluado = false,
                    calificacionActual = null,
                    comentarioActual = null,
                    fechaEvaluacion = null,
                    conductorNombre = "Carlos Conductor",
                    promedioConductor = 4.5,
                    totalEvaluacionesConductor = 6,
                    enviando = false,
                    errorMensaje = null,
                    onEnviarEvaluacion = { _, _ -> },
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Solo el pasajero puede calificar este traslado. Aún no registra evaluación.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Enviar calificación").assertDoesNotExist()
    }

    @Test
    fun tarjetaEvaluacionTrasladoYaEvaluadoReemplazaFormularioYNoPermiteRecalificar() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaEvaluacionTraslado(
                    trasladoId = 52L,
                    estadoTraslado = "FINALIZADO",
                    rolUsuario = "SOLICITANTE",
                    modoOffline = false,
                    evaluado = true,
                    calificacionActual = 4,
                    comentarioActual = "Muy buen trato",
                    fechaEvaluacion = "2026-12-01T14:30:00Z",
                    conductorNombre = "Carlos Conductor",
                    promedioConductor = 4.6,
                    totalEvaluacionesConductor = 7,
                    enviando = false,
                    errorMensaje = null,
                    onEnviarEvaluacion = { _, _ -> },
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Traslado evaluado · 4 / 5 estrellas").assertIsDisplayed()
        composeRule.onNodeWithText("Ya registraste tu calificación. Solo se permite una calificación por traslado.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Enviar calificación").assertDoesNotExist()
    }

    @Test
    fun tarjetaPagoWebpaySolicitanteMuestraPagadoYNoPendienteDeCobro() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaPagoWebpay(
                    trasladoId = 53L,
                    estadoTraslado = "FINALIZADO",
                    esAdministrador = false,
                    modoOffline = false,
                    estadoPago = "APROBADO",
                    numeroBoleta = "BOL-2026-000777",
                    fechaPago = "2026-12-01T16:00:00-03:00",
                    montoPago = BigDecimal("25000"),
                    metodoPago = "WEBPAY",
                    montoCalculado = BigDecimal("25000"),
                    distanciaKm = 18.0,
                    duracionEstimadaMinutos = 25,
                    fuenteRuta = "RUTA_VIAL",
                    calculandoRuta = false,
                    pagoPendiente = null,
                    procesando = false,
                    errorMensaje = null,
                    onIniciarPago = {},
                    onAbrirWebpayNuevamente = {},
                    onConfirmarPago = {},
                    onDescartarPendiente = {},
                    onLimpiarError = {}
                )
            }
        }

        composeRule.onNodeWithText("Pagado · Boleta BOL-2026-000777", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Boleta: BOL-2026-000777").assertIsDisplayed()
        composeRule.onNodeWithText("Pendiente de cobro", substring = true).assertDoesNotExist()
    }
}
