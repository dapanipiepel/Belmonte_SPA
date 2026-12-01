package com.example.proyectobelmonte1.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.proyectobelmonte1.model.EstadoViaje
import com.example.proyectobelmonte1.model.Viaje

@Dao
interface ViajeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarViaje(viaje: Viaje): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarViajes(viajes: List<Viaje>)

    @Query("SELECT * FROM viajes WHERE ownerUserId = :ownerUserId ORDER BY id DESC")
    suspend fun obtenerViajes(ownerUserId: Long): List<Viaje>

    @Query("SELECT * FROM viajes WHERE ownerUserId = :ownerUserId AND estado = :estado ORDER BY id DESC")
    suspend fun obtenerViajesPorEstado(
        ownerUserId: Long,
        estado: EstadoViaje
    ): List<Viaje>

    @Query("SELECT * FROM viajes WHERE ownerUserId = :ownerUserId AND id = :id LIMIT 1")
    suspend fun obtenerViajePorId(ownerUserId: Long, id: Long): Viaje?

    @Update
    suspend fun actualizarViaje(viaje: Viaje)

    @Delete
    suspend fun eliminarViaje(viaje: Viaje)

    @Query("DELETE FROM viajes WHERE ownerUserId = :ownerUserId")
    suspend fun eliminarViajesDeUsuario(ownerUserId: Long)

    @Query("DELETE FROM viajes")
    suspend fun eliminarTodosViajes()

    @Query(
        "UPDATE viajes SET promedioCalificacionConductor = :promedio, totalEvaluacionesConductor = :total " +
            "WHERE ownerUserId = :ownerUserId AND conductorId = :conductorId"
    )
    suspend fun actualizarReputacionConductor(
        ownerUserId: Long,
        conductorId: Long,
        promedio: Double?,
        total: Int?
    )

    @Transaction
    suspend fun sincronizarViajes(ownerUserId: Long, viajes: List<Viaje>) {
        eliminarViajesDeUsuario(ownerUserId)
        insertarViajes(viajes)
    }
}
