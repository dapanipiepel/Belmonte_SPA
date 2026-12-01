package com.example.proyectobelmonte1.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Registro local persistido en Room para la bandeja/historial de avisos FCM recibidos
 * y eventos relevantes de cambio de estado de traslados reconciliados al volver online.
 *
 * Aislado estrictamente por [ownerUserId] y deduplicado mediante índice único (ownerUserId, dedupeKey).
 */
@Entity(
    tableName = "avisos_notificacion",
    indices = [
        Index(value = ["ownerUserId", "dedupeKey"], unique = true),
        Index(value = ["ownerUserId", "recibidoEnEpochMillis"]),
        Index(value = ["ownerUserId", "trasladoId"])
    ]
)
data class AvisoNotificacion(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val ownerUserId: Long,
    val dedupeKey: String,
    val trasladoId: Long? = null,
    val estado: String? = null,
    val titulo: String,
    val cuerpo: String,
    val origen: String,
    val recibidoEnEpochMillis: Long,
    val leido: Boolean = false
) {
    companion object {
        const val ORIGEN_FCM = "FCM"
        const val ORIGEN_RECONCILIACION = "RECONCILIACION"
    }
}
