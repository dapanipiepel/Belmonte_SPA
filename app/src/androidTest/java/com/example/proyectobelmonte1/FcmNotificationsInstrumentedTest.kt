package com.example.proyectobelmonte1

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyectobelmonte1.data.fcm.FcmPayloadParser
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.model.AvisoNotificacion
import com.example.proyectobelmonte1.service.BelmonteNotificationHelper
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme
import com.example.proyectobelmonte1.view.components.BandejaAvisosDialog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FcmNotificationsInstrumentedTest {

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
    fun avisoNotificacionDaoAislaPorUsuarioYDeduplicaCorrectamente() = runBlocking {
        val dao = db.avisoNotificacionDao()

        val id1 = dao.insertarAviso(
            AvisoNotificacion(
                ownerUserId = 10L,
                dedupeKey = "fcm:msg-1",
                trasladoId = 42L,
                estado = "ASIGNADO",
                titulo = "Traslado #42 asignado",
                cuerpo = "Nuevo traslado asignado.",
                origen = AvisoNotificacion.ORIGEN_FCM,
                recibidoEnEpochMillis = 1_700_000_000_000L
            )
        )
        val idDup = dao.insertarAviso(
            AvisoNotificacion(
                ownerUserId = 10L,
                dedupeKey = "fcm:msg-1",
                trasladoId = 42L,
                estado = "ASIGNADO",
                titulo = "Duplicado",
                cuerpo = "No debe insertarse",
                origen = AvisoNotificacion.ORIGEN_FCM,
                recibidoEnEpochMillis = 1_700_000_000_000L
            )
        )
        val idOtroUsuario = dao.insertarAviso(
            AvisoNotificacion(
                ownerUserId = 20L,
                dedupeKey = "fcm:msg-1",
                trasladoId = 42L,
                estado = "ASIGNADO",
                titulo = "Otro usuario",
                cuerpo = "Aislado",
                origen = AvisoNotificacion.ORIGEN_FCM,
                recibidoEnEpochMillis = 1_700_000_000_000L
            )
        )

        assertTrue(id1 > 0L)
        assertEquals(-1L, idDup)
        assertTrue(idOtroUsuario > 0L)

        assertEquals(1, dao.obtenerAvisos(10L).size)
        assertEquals(1, dao.obtenerAvisos(20L).size)
        assertEquals(1, dao.contarPorTrasladoYEstado(10L, 42L, "ASIGNADO"))
        assertEquals(0, dao.contarPorTrasladoYEstado(10L, 42L, "FINALIZADO"))

        dao.marcarTrasladoComoLeido(10L, 42L)
        assertTrue(dao.obtenerAvisos(10L).first().leido)
        assertTrue(!dao.obtenerAvisos(20L).first().leido)
    }

    @Test
    fun migracion3A4CreaTablaAvisosNotificacionYPreservaViajes() {
        val dbName = "test_belmonte_mig_3_4_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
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
                                `id`, `ownerUserId`, `pasajero`, `fecha`, `hora`, `origen`, `destino`, `estado`, `cantidadPasajeros`
                            ) VALUES (55, 7, 'Pasajero Vigente', '2026-12-01', '08:00', 'A', 'B', 'ASIGNADO', 1)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val sqlite = helper.writableDatabase
            AppDatabase.MIGRATION_3_4.migrate(sqlite)

            sqlite.query("SELECT pasajero FROM viajes WHERE ownerUserId = 7 AND id = 55").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Pasajero Vigente", c.getString(0))
            }

            sqlite.execSQL(
                """
                INSERT INTO `avisos_notificacion` (
                    `ownerUserId`, `dedupeKey`, `trasladoId`, `estado`, `titulo`, `cuerpo`, `origen`, `recibidoEnEpochMillis`, `leido`
                ) VALUES (7, 'reconciliacion:55:EN_CURSO:h1', 55, 'EN_CURSO', 'Traslado #55 en curso', 'Recuperado', 'RECONCILIACION', 1700000000000, 0)
                """.trimIndent()
            )
            sqlite.query("SELECT COUNT(*) FROM avisos_notificacion WHERE ownerUserId = 7").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun helperCreaCanalNotificacionesYConstruyeIntentNavegable() {
        BelmonteNotificationHelper.asegurarCanalNotificaciones(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = manager.getNotificationChannel(BelmonteNotificationHelper.CHANNEL_ID)
            assertNotNull(channel)
            assertEquals(BelmonteNotificationHelper.CHANNEL_NAME, channel.name.toString())
        }

        val parsed = FcmPayloadParser.parse(
            notificationTitle = "Traslado #64 en curso",
            notificationBody = "Tu traslado está en camino",
            data = mapOf("trasladoId" to "64", "estado" to "EN_CURSO"),
            messageId = "msg-64"
        )
        val intent = BelmonteNotificationHelper.crearIntentNavegacion(context, parsed)
        val extraido = FcmPayloadParser.parseDesdeIntent(intent)
        assertNotNull(extraido)
        assertEquals(64L, extraido?.trasladoId)
        assertEquals("EN_CURSO", extraido?.estado)
        assertEquals("fcm:msg-64", extraido?.dedupeKey)
    }

    @Test
    fun bandejaAvisosDialogMuestraAvisosYPermiteNavegarAlTraslado() {
        var abiertoTrasladoId: Long? = null
        var marcadosTodos = false
        var sincronizados = 0

        val avisos = listOf(
            AvisoNotificacion(
                id = 1L,
                ownerUserId = 10L,
                dedupeKey = "fcm:1",
                trasladoId = 42L,
                estado = "ASIGNADO",
                titulo = "Traslado #42 asignado",
                cuerpo = "Conductor asignado para tu viaje.",
                origen = AvisoNotificacion.ORIGEN_FCM,
                recibidoEnEpochMillis = 1_700_000_000_000L,
                leido = false
            ),
            AvisoNotificacion(
                id = 2L,
                ownerUserId = 10L,
                dedupeKey = "reconciliacion:43:FINALIZADO:h2",
                trasladoId = 43L,
                estado = "FINALIZADO",
                titulo = "Traslado #43 finalizado",
                cuerpo = "Recuperado tras reconexión.",
                origen = AvisoNotificacion.ORIGEN_RECONCILIACION,
                recibidoEnEpochMillis = 1_700_000_120_000L,
                leido = true
            )
        )

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                BandejaAvisosDialog(
                    avisos = avisos,
                    noLeidos = 1,
                    reconciliando = false,
                    onSincronizar = { sincronizados++ },
                    onMarcarTodosLeidos = { marcadosTodos = true },
                    onAbrirAviso = { abiertoTrasladoId = it.trasladoId },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Bandeja de avisos (1 sin leer)").assertIsDisplayed()
        composeRule.onNodeWithText("Traslado #42 asignado").assertIsDisplayed()
        composeRule.onNodeWithText("Traslado #43 finalizado").assertIsDisplayed()
        composeRule.onNodeWithText("Sincronizar").performClick()
        composeRule.onNodeWithText("Marcar leídos").performClick()
        composeRule.onNodeWithText("Ver traslado #42").performClick()

        assertEquals(1, sincronizados)
        assertTrue(marcadosTodos)
        assertEquals(42L, abiertoTrasladoId)
    }
}
