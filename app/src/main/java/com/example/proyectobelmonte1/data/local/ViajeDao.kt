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

    @Query("SELECT * FROM viajes ORDER BY id DESC")
    suspend fun obtenerViajes(): List<Viaje>

    @Query("SELECT * FROM viajes WHERE estado = :estado ORDER BY id DESC")
    suspend fun obtenerViajesPorEstado(
        estado: EstadoViaje
    ): List<Viaje>

    @Query("SELECT * FROM viajes WHERE id = :id LIMIT 1")
    suspend fun obtenerViajePorId(id: Long): Viaje?

    @Update
    suspend fun actualizarViaje(viaje: Viaje)

    @Delete
    suspend fun eliminarViaje(viaje: Viaje)

    @Query("DELETE FROM viajes")
    suspend fun eliminarTodosViajes()

    @Transaction
    suspend fun sincronizarViajes(viajes: List<Viaje>) {
        eliminarTodosViajes()
        insertarViajes(viajes)
    }
}
