package com.example.proyectobelmonte1.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "viajes")
data class Viaje(
    @PrimaryKey(autoGenerate = false)
    val id: Long = 0,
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
<<<<<<< HEAD
    val cantidadPasajeros: Int = 1,
    val vehiculoId: Long? = null

=======
    val conductorId: Long? = null,
    val vehiculoId: Long? = null
>>>>>>> c6b50be (feat(android): integra flota, traslados idempotentes, historial, navegacion y QR real)
)
