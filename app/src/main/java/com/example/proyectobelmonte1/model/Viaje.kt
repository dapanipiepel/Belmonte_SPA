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
    val vehiculoId: Long? = null,
    // Datos automáticos de ruta y tarifa calculada del viaje
    val distanciaKm: Double? = null,
    val duracionEstimadaMinutos: Int? = null,
    val montoCalculado: Double? = null,
    val fuenteRuta: String? = null,
    // Resumen no sensible del pago (nunca persistir token transitorio de Webpay)
    val estadoPago: String? = null,
    val numeroBoleta: String? = null,
    val fechaPago: String? = null,
    val montoPago: Double? = null,
    val metodoPago: String? = null,
    // Resumen de evaluación del traslado y métricas del conductor
    val evaluado: Boolean = false,
    val calificacion: Int? = null,
    val comentarioEvaluacion: String? = null,
    val fechaEvaluacion: String? = null,
    val promedioCalificacionConductor: Double? = null,
    val totalEvaluacionesConductor: Int? = null
)
