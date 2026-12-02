package com.example.proyectobelmonte1.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.proyectobelmonte1.model.AvisoNotificacion
import com.example.proyectobelmonte1.model.Viaje

@Database(
    entities = [Viaje::class, AvisoNotificacion::class],
    version = 6,
    exportSchema = true
)
@TypeConverters(EstadoViajeConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun viajeDao(): ViajeDao

    abstract fun avisoNotificacionDao(): AvisoNotificacionDao

    companion object {

        @Volatile
        private var INSTANCE: AppDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE viajes ADD COLUMN cantidadPasajeros INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE viajes ADD COLUMN vehiculoId INTEGER"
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
            }
        }

        /**
         * Migración v2 -> v3:
         * - Añade columna ownerUserId y clave primaria compuesta (ownerUserId, id) en `viajes`
         *   para aislar la caché local por usuario (los registros legados sin dueño quedan con ownerUserId = 0).
         * - Elimina la tabla legada `sesion` reemplazada por SessionManager cifrado con Keystore.
         */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `viajes_new` (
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
                    INSERT OR REPLACE INTO `viajes_new` (
                        `id`, `ownerUserId`, `pasajero`, `fecha`, `hora`,
                        `origen`, `latitudOrigen`, `longitudOrigen`,
                        `destino`, `latitudDestino`, `longitudDestino`,
                        `numeroVuelo`, `estado`, `conductor`,
                        `cantidadPasajeros`, `conductorId`, `vehiculoId`
                    )
                    SELECT
                        `id`, 0, `pasajero`, `fecha`, `hora`,
                        `origen`, `latitudOrigen`, `longitudOrigen`,
                        `destino`, `latitudDestino`, `longitudDestino`,
                        `numeroVuelo`, `estado`, `conductor`,
                        `cantidadPasajeros`, `conductorId`, `vehiculoId`
                    FROM `viajes`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `viajes`")
                db.execSQL("ALTER TABLE `viajes_new` RENAME TO `viajes`")
                db.execSQL("DROP TABLE IF EXISTS `sesion`")
            }
        }

        /**
         * Migración v3 -> v4:
         * - Crea tabla `avisos_notificacion` aislada por `ownerUserId` y deduplicada por
         *   `(ownerUserId, dedupeKey)` para persistir avisos FCM y eventos reconciliados de traslados.
         */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `avisos_notificacion` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerUserId` INTEGER NOT NULL,
                        `dedupeKey` TEXT NOT NULL,
                        `trasladoId` INTEGER,
                        `estado` TEXT,
                        `titulo` TEXT NOT NULL,
                        `cuerpo` TEXT NOT NULL,
                        `origen` TEXT NOT NULL,
                        `recibidoEnEpochMillis` INTEGER NOT NULL,
                        `leido` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_avisos_notificacion_ownerUserId_dedupeKey` ON `avisos_notificacion` (`ownerUserId`, `dedupeKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_avisos_notificacion_ownerUserId_recibidoEnEpochMillis` ON `avisos_notificacion` (`ownerUserId`, `recibidoEnEpochMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_avisos_notificacion_ownerUserId_trasladoId` ON `avisos_notificacion` (`ownerUserId`, `trasladoId`)"
                )
            }
        }

        /**
         * Migración v4 -> v5:
         * - Añade columnas de resumen no sensible de pago Webpay (sin token transitorio)
         *   y estado de evaluación del traslado / métricas del conductor en `viajes`.
         */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `estadoPago` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `numeroBoleta` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `fechaPago` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `montoPago` REAL")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `metodoPago` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `evaluado` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `calificacion` INTEGER")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `comentarioEvaluacion` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `fechaEvaluacion` TEXT")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `promedioCalificacionConductor` REAL")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `totalEvaluacionesConductor` INTEGER")
            }
        }

        /**
         * Migración v5 -> v6:
         * - Añade columnas de ruta estimada (distanciaKm, duracionEstimadaMinutos, fuenteRuta)
         *   y tarifa calculada automáticamente (montoCalculado) en la caché local `viajes`.
         */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `distanciaKm` REAL")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `duracionEstimadaMinutos` INTEGER")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `montoCalculado` REAL")
                db.execSQL("ALTER TABLE `viajes` ADD COLUMN `fuenteRuta` TEXT")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instancia = INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "belmonte_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()

                INSTANCE = instancia
                instancia
            }
        }
    }
}
