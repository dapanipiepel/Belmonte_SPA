package com.example.proyectobelmonte1

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomOwnerIsolationInstrumentedTest {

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
    fun aislamientoEstrictoPorOwnerUserIdYClaveCompuesta() = runBlocking {
        val dao = db.viajeDao()

        val viajeUsuarioA = viajeDemo(id = 10L, ownerUserId = 101L, pasajero = "Pasajero A", estado = EstadoViaje.ASIGNADO)
        val viajeUsuarioB = viajeDemo(id = 10L, ownerUserId = 202L, pasajero = "Pasajero B", estado = EstadoViaje.EN_CURSO)

        dao.insertarViajes(listOf(viajeUsuarioA, viajeUsuarioB))

        val listaA = dao.obtenerViajes(101L)
        val listaB = dao.obtenerViajes(202L)

        assertEquals(1, listaA.size)
        assertEquals("Pasajero A", listaA.first().pasajero)
        assertEquals(EstadoViaje.ASIGNADO, listaA.first().estado)

        assertEquals(1, listaB.size)
        assertEquals("Pasajero B", listaB.first().pasajero)
        assertEquals(EstadoViaje.EN_CURSO, listaB.first().estado)

        assertEquals("Pasajero A", dao.obtenerViajePorId(101L, 10L)?.pasajero)
        assertEquals("Pasajero B", dao.obtenerViajePorId(202L, 10L)?.pasajero)
        assertNull(dao.obtenerViajePorId(303L, 10L))
    }

    @Test
    fun sincronizarYEliminarPorUsuarioNoAfectaAOtroUsuario() = runBlocking {
        val dao = db.viajeDao()

        dao.insertarViajes(
            listOf(
                viajeDemo(id = 1L, ownerUserId = 101L, pasajero = "A1"),
                viajeDemo(id = 2L, ownerUserId = 101L, pasajero = "A2"),
                viajeDemo(id = 1L, ownerUserId = 202L, pasajero = "B1")
            )
        )

        dao.sincronizarViajes(101L, emptyList())
        assertTrue(dao.obtenerViajes(101L).isEmpty())
        assertEquals(1, dao.obtenerViajes(202L).size)
        assertEquals("B1", dao.obtenerViajes(202L).first().pasajero)

        dao.eliminarViajesDeUsuario(202L)
        assertTrue(dao.obtenerViajes(202L).isEmpty())
    }

    @Test
    fun estadoDesconocidoEnSqliteUsaFallbackSeguroAPendiente() = runBlocking {
        db.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO viajes (
                id, ownerUserId, pasajero, fecha, hora, origen, destino, estado, cantidadPasajeros, evaluado
            ) VALUES (99, 101, 'Pasajero Futuro', '2026-11-29', '10:00', 'Origen', 'Destino', 'NUEVO_ESTADO_API', 1, 0)
            """.trimIndent()
        )

        val recuperado = db.viajeDao().obtenerViajePorId(101L, 99L)
        assertNotNull(recuperado)
        assertEquals(EstadoViaje.PENDIENTE, recuperado?.estado)
    }

    @Test
    fun migracion2A3PreservaViajesConOwnerCeroYEliminaTablaSesion() {
        val dbName = "test_belmonte_mig_2_3_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `viajes` (
                                `id` INTEGER NOT NULL,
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
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `sesion` (
                                `id` INTEGER NOT NULL,
                                `correo` TEXT NOT NULL,
                                `rol` TEXT NOT NULL,
                                `token` TEXT,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `viajes` (
                                `id`, `pasajero`, `fecha`, `hora`, `origen`, `destino`, `estado`, `cantidadPasajeros`
                            ) VALUES (15, 'Legado', '2026-11-01', '09:00', 'A', 'B', 'PENDIENTE', 2)
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO `sesion` (`id`, `correo`, `rol`, `token`) VALUES (1, 'a@b.cl', 'ADMIN', 'tok')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val sqlite = helper.writableDatabase
            AppDatabase.MIGRATION_2_3.migrate(sqlite)

            sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='sesion'").use { cursor ->
                assertFalse("La tabla legada sesion debe eliminarse en v3", cursor.moveToFirst())
            }

            sqlite.query("SELECT ownerUserId, pasajero FROM viajes WHERE id = 15").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0L, cursor.getLong(0))
                assertEquals("Legado", cursor.getString(1))
            }

            // Verifica que la PK compuesta (ownerUserId, id) permite el mismo id para otro usuario
            sqlite.execSQL(
                """
                INSERT INTO `viajes` (
                    `id`, `ownerUserId`, `pasajero`, `fecha`, `hora`, `origen`, `destino`, `estado`, `cantidadPasajeros`
                ) VALUES (15, 77, 'Usuario Nuevo', '2026-11-29', '11:00', 'C', 'D', 'ASIGNADO', 1)
                """.trimIndent()
            )

            sqlite.query("SELECT COUNT(*) FROM viajes WHERE id = 15").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun appContainerFactoryCreaAuthYViajeViewModel() {
        val app = context.applicationContext as Application
        val factory = AppContainerProvider.get(app).viewModelFactory(app)

        val authVm = factory.create(AuthViewModel::class.java)
        val viajeVm = factory.create(ViajeViewModel::class.java)
        val adminVm = factory.create(AdminUsuariosViewModel::class.java)

        assertNotNull(authVm)
        assertNotNull(viajeVm)
        assertNotNull(adminVm)
    }

    private fun viajeDemo(
        id: Long,
        ownerUserId: Long,
        pasajero: String,
        estado: EstadoViaje = EstadoViaje.PENDIENTE
    ) = Viaje(
        id = id,
        ownerUserId = ownerUserId,
        pasajero = pasajero,
        fecha = "2026-11-29",
        hora = "09:30",
        origen = "Av. Providencia 100",
        destino = "Aeropuerto SCL",
        estado = estado,
        cantidadPasajeros = 1
    )
}
