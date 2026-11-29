package com.example.proyectobelmonte1.model

import androidx.room.Entity

@Entity(
    tableName = "viajes",
    primaryKeys = ["ownerUserId", "id"]
)
data class Viaje(
    val id: Long = 0L,
    val ownerUserId: Long = 0L,
    val pasajero: String,
    val fecha: String,
    val hora: String,
    val origen: String,
    val latitudOrigen: Double? = null,
    val longitudOrigen: Double? = null,
    val destino: String,
    val latitudDestino: Double? = null,
    val longitudDestino: Double? = null,
    val numeroVuelo: String? = null,
    val estado: EstadoViaje = EstadoViaje.PENDIENTE,
    val conductor: String? = null,
    val cantidadPasajeros: Int = 1,
    val conductorId: Long? = null,
    val vehiculoId: Long? = null
)
