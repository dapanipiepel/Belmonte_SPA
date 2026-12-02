package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class UsuarioAuthDto(
    @SerializedName("idUsuario") val idUsuario: Long,
    @SerializedName("idPersona") val idPersona: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("rol") val rol: String? = null,
    @SerializedName("activo") val activo: Int = 1,
    @SerializedName(value = "promedioCalificacionConductor", alternate = ["promedioCalificacion"])
    val promedioCalificacionConductor: Double? = null,
    @SerializedName(value = "totalEvaluacionesConductor", alternate = ["totalEvaluaciones"])
    val totalEvaluacionesConductor: Int? = null,
    @SerializedName("empresaId") val empresaId: Long? = null
) {
    val esActivo: Boolean
        get() = activo == 1
}

data class ConductorDto(
    @SerializedName("usuarioId") val usuarioId: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String? = null,
    @SerializedName(value = "promedioCalificacionConductor", alternate = ["promedioCalificacion"])
    val promedioCalificacionConductor: Double? = null,
    @SerializedName(value = "totalEvaluacionesConductor", alternate = ["totalEvaluaciones"])
    val totalEvaluacionesConductor: Int? = null
)

data class AuthResponse(
    @SerializedName("accessToken") val accessToken: String,
    @SerializedName("tokenType") val tokenType: String? = "Bearer",
    @SerializedName("expiresIn") val expiresIn: Long,
    @SerializedName("usuario") val usuario: UsuarioAuthDto
)

data class MensajeResponse(
    @SerializedName("mensaje") val mensaje: String? = null
)

data class ResumenSesionDto(
    @SerializedName("sesionId") val sesionId: String,
    @SerializedName("fechaInicio") val fechaInicio: String? = null,
    @SerializedName("fechaExpiracion") val fechaExpiracion: String? = null,
    @SerializedName("actual") val actual: Boolean = false
)

data class SesionesResponse(
    @SerializedName("sesionActualId") val sesionActualId: String? = null,
    @SerializedName("sesiones") val sesiones: List<ResumenSesionDto>? = emptyList()
)

data class RevocarOtrasSesionesResponse(
    @SerializedName("sesionActualId") val sesionActualId: String? = null,
    @SerializedName("sesionesRevocadas") val sesionesRevocadas: Int = 0
)

data class RevocarSesionResponse(
    @SerializedName("sesionId") val sesionId: String? = null,
    @SerializedName("revocada") val revocada: Boolean = false
)

data class ActivarCuentaRequest(
    @SerializedName("token") val token: String,
    @SerializedName("password") val password: String
)

data class SolicitarRecuperacionRequest(
    @SerializedName("email") val email: String
)

data class CambiarPasswordRecuperacionRequest(
    @SerializedName("token") val token: String,
    @SerializedName("password") val password: String
)

data class PaisDto(
    @SerializedName("idPais") val idPais: Long,
    @SerializedName("nombrePais") val nombrePais: String
)

data class TipoDocumentoDto(
    @SerializedName("idTipoDocumento") val idTipoDocumento: Long,
    @SerializedName("codigoTipo") val codigoTipo: String,
    @SerializedName("descripcion") val descripcion: String? = null
)

data class ComunaDto(
    @SerializedName("idComuna") val idComuna: Long,
    @SerializedName("nombreComuna") val nombreComuna: String,
    @SerializedName("idRegion") val idRegion: Long,
    @SerializedName("nombreRegion") val nombreRegion: String? = null,
    @SerializedName("idPais") val idPais: Long
)

data class EmpresaResumenDto(
    @SerializedName("idEmpresa") val idEmpresa: Long,
    @SerializedName("rutEmpresa") val rutEmpresa: String,
    @SerializedName("razonSocial") val razonSocial: String,
    @SerializedName("activa") val activa: Boolean = true
)

data class CrearPasajeroRequest(
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("paisDocumentoId") val paisDocumentoId: Long,
    @SerializedName("tipoDocumentoId") val tipoDocumentoId: Long,
    @SerializedName("numeroDocumento") val numeroDocumento: String,
    @SerializedName("email") val email: String,
    @SerializedName("telefono") val telefono: String,
    @SerializedName("empresaId") val empresaId: Long
)

data class PasajeroDto(
    @SerializedName("idPasajero") val idPasajero: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String? = null,
    @SerializedName("paisDocumentoId") val paisDocumentoId: Long? = null,
    @SerializedName("tipoDocumentoId") val tipoDocumentoId: Long? = null,
    @SerializedName("numeroDocumento") val numeroDocumento: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("telefono") val telefono: String? = null,
    @SerializedName("empresaId") val empresaId: Long? = null,
    @SerializedName("empresa") val empresa: String? = null
)

data class BusquedaPasajeroRequest(
    @SerializedName("campo") val campo: String,
    @SerializedName("texto") val texto: String,
    @SerializedName("pagina") val pagina: Int = 0,
    @SerializedName("tamano") val tamano: Int = 20
)

data class BusquedaPasajeroResponse(
    @SerializedName("pasajeros") val pasajeros: List<PasajeroDto>? = emptyList(),
    @SerializedName("pagina") val pagina: Int = 0,
    @SerializedName("hayMas") val hayMas: Boolean = false
)
