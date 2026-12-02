package com.example.proyectobelmonte1.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.proyectobelmonte1.model.AvisoNotificacion
import kotlinx.coroutines.flow.Flow

@Dao
interface AvisoNotificacionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarAviso(aviso: AvisoNotificacion): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarAvisos(avisos: List<AvisoNotificacion>): List<Long>

    @Query(
        """
        SELECT * FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId
        ORDER BY recibidoEnEpochMillis DESC, id DESC
        LIMIT :limite
        """
    )
    fun observarAvisos(ownerUserId: Long, limite: Int = 100): Flow<List<AvisoNotificacion>>

    @Query(
        """
        SELECT * FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId
        ORDER BY recibidoEnEpochMillis DESC, id DESC
        LIMIT :limite
        """
    )
    suspend fun obtenerAvisos(ownerUserId: Long, limite: Int = 100): List<AvisoNotificacion>

    @Query(
        """
        SELECT COUNT(*) FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId AND leido = 0
        """
    )
    fun observarNoLeidos(ownerUserId: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId AND trasladoId = :trasladoId AND estado = :estado
        """
    )
    suspend fun contarPorTrasladoYEstado(
        ownerUserId: Long,
        trasladoId: Long,
        estado: String
    ): Int

    @Query(
        """
        UPDATE avisos_notificacion
        SET leido = 1
        WHERE ownerUserId = :ownerUserId AND id = :avisoId
        """
    )
    suspend fun marcarComoLeido(ownerUserId: Long, avisoId: Long)

    @Query(
        """
        UPDATE avisos_notificacion
        SET leido = 1
        WHERE ownerUserId = :ownerUserId AND trasladoId = :trasladoId AND leido = 0
        """
    )
    suspend fun marcarTrasladoComoLeido(ownerUserId: Long, trasladoId: Long)

    @Query(
        """
        UPDATE avisos_notificacion
        SET leido = 1
        WHERE ownerUserId = :ownerUserId
          AND trasladoId = :trasladoId
          AND estado IN (:estados)
          AND leido = 0
        """
    )
    suspend fun marcarEstadosComoLeidos(
        ownerUserId: Long,
        trasladoId: Long,
        estados: List<String>
    )

    @Query(
        """
        UPDATE avisos_notificacion
        SET leido = 1
        WHERE ownerUserId = :ownerUserId AND leido = 0
        """
    )
    suspend fun marcarTodosComoLeidos(ownerUserId: Long)

    @Query(
        """
        DELETE FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId AND trasladoId = :trasladoId
        """
    )
    suspend fun eliminarAvisosDeTraslado(ownerUserId: Long, trasladoId: Long)

    @Query(
        """
        DELETE FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId
          AND trasladoId = :trasladoId
          AND estado IN (:estados)
        """
    )
    suspend fun eliminarAvisosDeTrasladoPorEstados(
        ownerUserId: Long,
        trasladoId: Long,
        estados: List<String>
    )

    @Query(
        """
        DELETE FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId AND trasladoId IS NOT NULL
        """
    )
    suspend fun eliminarAvisosConTrasladoDeUsuario(ownerUserId: Long)

    @Query(
        """
        DELETE FROM avisos_notificacion
        WHERE ownerUserId = :ownerUserId
          AND trasladoId IS NOT NULL
          AND trasladoId NOT IN (:trasladoIds)
        """
    )
    suspend fun eliminarAvisosFueraDeTraslados(ownerUserId: Long, trasladoIds: List<Long>)

    @Query("DELETE FROM avisos_notificacion WHERE ownerUserId = :ownerUserId")
    suspend fun eliminarAvisosDeUsuario(ownerUserId: Long)

    @Query("DELETE FROM avisos_notificacion")
    suspend fun eliminarTodosAvisos()
}
