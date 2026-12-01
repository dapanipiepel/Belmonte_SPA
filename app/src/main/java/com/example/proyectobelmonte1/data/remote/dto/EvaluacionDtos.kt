package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Solicitud para calificar el servicio y al conductor de un traslado FINALIZADO (CU-14).
 * Endpoint: POST /api/traslados/{id}/evaluar
 */
data class EvaluarTrasladoRequest(
    @SerializedName("calificacion") val calificacion: Int,
    @SerializedName("comentario") val comentario: String? = null
)

/**
 * Respuesta 201 Created al registrar la evaluación de un traslado finalizado.
 * Incluye las métricas agregadas actualizadas del conductor.
 */
data class EvaluacionTrasladoResponse(
    @SerializedName("evaluacionId") val evaluacionId: Long,
    @SerializedName("trasladoId") val trasladoId: Long,
    @SerializedName("conductorId") val conductorId: Long? = null,
    @SerializedName("calificacion") val calificacion: Int,
    @SerializedName("comentario") val comentario: String? = null,
    @SerializedName("fechaCreacion") val fechaCreacion: String? = null,
    @SerializedName("promedioCalificacionConductor") val promedioCalificacionConductor: Double? = null,
    @SerializedName("totalEvaluacionesConductor") val totalEvaluacionesConductor: Int? = null
)
