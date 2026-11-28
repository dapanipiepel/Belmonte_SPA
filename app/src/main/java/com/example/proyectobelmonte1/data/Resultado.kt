package com.example.proyectobelmonte1.data

sealed class Resultado<out T> {
    data class Exito<T>(val datos: T) : Resultado<T>()
    data class ErrorRed(val mensaje: String) : Resultado<Nothing>()
    data class ErrorNegocio(val codigo: Int, val mensaje: String) : Resultado<Nothing>()
    object PendienteConfirmacion : Resultado<Nothing>()
}
