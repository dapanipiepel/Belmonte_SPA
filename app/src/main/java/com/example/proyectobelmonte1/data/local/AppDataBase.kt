package com.example.proyectobelmonte1.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.proyectobelmonte1.model.Viaje

@Database(
    entities = [Viaje::class],
    version = 3,
    exportSchema = true
)
@TypeConverters(EstadoViajeConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun viajeDao(): ViajeDao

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

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instancia = INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "belmonte_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()

                INSTANCE = instancia
                instancia
            }
        }
    }
}
