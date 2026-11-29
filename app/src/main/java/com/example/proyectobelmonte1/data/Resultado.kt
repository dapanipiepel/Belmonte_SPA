package com.example.proyectobelmonte1.data

sealed class Resultado<out T> {
    data class Exito<T>(val datos: T) : Resultado<T>()
    data class ErrorRed(val mensaje: String, val idempotencyKey: String? = null) : Resultado<Nothing>()
    data class ErrorNegocio(
        val codigo: Int,
        val mensaje: String,
        val sesionExpirada: Boolean = codigo == 401
    ) : Resultado<Nothing>()
    data class OperacionPendiente(val idempotencyKey: String, val mensaje: String) : Resultado<Nothing>()
    data class ResultadoIncierto(val idempotencyKey: String, val mensaje: String) : Resultado<Nothing>()
}
