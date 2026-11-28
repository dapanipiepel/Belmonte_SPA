package com.example.proyectobelmonte1.data.remote.dto

data class VehiculoDto(
    val id: Long,
    val patente: String,
    val tipo: String? = null,
    val marca: String? = null,
    val modelo: String? = null,
    val anio: Int? = null,
    val capacidadPasajeros: Int? = null,
    val activo: Boolean = true,
    val conductorAsignadoId: Long? = null,
    val conductorAsignadoNombre: String? = null
)

data class CrearVehiculoRequest(
    val patente: String,
    val tipoId: Long? = null,
    val marcaId: Long? = null,
    val modeloId: Long? = null,
    val tipo: String? = null,
    val marca: String? = null,
    val modelo: String? = null,
    val anio: Int? = null,
    val capacidadPasajeros: Int? = null
)

data class CambiarEstadoRequest(
    val activo: Boolean
)

data class TipoVehiculoDto(
    val id: Long,
    val nombre: String
)

data class MarcaVehiculoDto(
    val id: Long,
    val nombre: String
)

data class ModeloVehiculoDto(
    val id: Long,
    val nombre: String,
    val marcaId: Long? = null
)
