package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName

data class VehiculoResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("tipoId") val tipoId: Long? = null,
    @SerializedName("tipo") val tipo: String? = null,
    @SerializedName("marcaId") val marcaId: Long? = null,
    @SerializedName("marca") val marca: String? = null,
    @SerializedName("modeloId") val modeloId: Long? = null,
    @SerializedName("modelo") val modelo: String? = null,
    @SerializedName("patente") val patente: String? = null,
    @SerializedName("anio") val anio: Int? = null,
    @SerializedName("color") val color: String? = null,
    @SerializedName("capacidadPasajeros") val capacidadPasajeros: Int? = null,
    @SerializedName("activo") val activo: Boolean = true
)

typealias VehiculoDto = VehiculoResponse

data class VehiculoRequest(
    @SerializedName("tipoId") val tipoId: Long,
    @SerializedName("modeloId") val modeloId: Long,
    @SerializedName("patente") val patente: String,
    @SerializedName("anio") val anio: Int,
    @SerializedName("color") val color: String? = null,
    @SerializedName("capacidadPasajeros") val capacidadPasajeros: Int,
    @SerializedName("activo") val activo: Boolean? = null
)

typealias CrearVehiculoRequest = VehiculoRequest

data class CambiarEstadoRequest(
    @SerializedName("activo") val activo: Boolean
)

data class TipoVehiculoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("descripcion") val descripcion: String? = null
)

data class MarcaVehiculoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("nombre") val nombre: String? = null
)

data class ModeloVehiculoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("marcaId") val marcaId: Long? = null,
    @SerializedName("nombre") val nombre: String? = null
)
