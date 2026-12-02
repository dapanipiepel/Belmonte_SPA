package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

// --- ROLES (GET /api/roles) ---

data class RolDto(
    @SerializedName("idRol") val idRol: Long,
    @SerializedName("nombreRol") val nombreRol: String? = null,
    @SerializedName("descripcion") val descripcion: String? = null
) {
    val nombreVisible: String
        get() = nombreRol?.takeIf { it.isNotBlank() } ?: "Rol #$idRol"
}

// --- USUARIOS ADMIN ---

data class PersonaRefRequest(
    @SerializedName("idPersona") val idPersona: Long
)

data class RolRefRequest(
    @SerializedName("idRol") val idRol: Long
)

data class CrearUsuarioDirectoRequest(
    @SerializedName("persona") val persona: PersonaRefRequest,
    @SerializedName("rol") val rol: RolRefRequest,
    @SerializedName("password") val password: String,
    @SerializedName("activo") val activo: Int = 1
)

data class CambiarRolUsuarioRequest(
    @SerializedName("rolId") val rolId: Long
)

/**
 * Solicitud para PATCH /api/usuarios/{id}/empresa.
 * Usa [AsignarEmpresaUsuarioRequestAdapter] para garantizar que `empresaId = null`
 * se serialice explícitamente como `{"empresaId":null}` (y no como `{}`) al desvincular una empresa.
 */
@JsonAdapter(AsignarEmpresaUsuarioRequestAdapter::class)
data class AsignarEmpresaUsuarioRequest(
    @SerializedName("empresaId") val empresaId: Long?
)

class AsignarEmpresaUsuarioRequestAdapter : TypeAdapter<AsignarEmpresaUsuarioRequest>() {
    override fun write(out: JsonWriter, value: AsignarEmpresaUsuarioRequest?) {
        if (value == null) {
            out.nullValue()
            return
        }
        val prevSerializeNulls = out.serializeNulls
        out.serializeNulls = true
        try {
            out.beginObject()
            out.name("empresaId")
            val id = value.empresaId
            if (id != null) {
                out.value(id)
            } else {
                out.nullValue()
            }
            out.endObject()
        } finally {
            out.serializeNulls = prevSerializeNulls
        }
    }

    override fun read(input: JsonReader): AsignarEmpresaUsuarioRequest {
        var empresaId: Long? = null
        input.beginObject()
        while (input.hasNext()) {
            when (input.nextName()) {
                "empresaId" -> {
                    if (input.peek() == JsonToken.NULL) {
                        input.nextNull()
                        empresaId = null
                    } else {
                        empresaId = input.nextLong()
                    }
                }
                else -> input.skipValue()
            }
        }
        input.endObject()
        return AsignarEmpresaUsuarioRequest(empresaId = empresaId)
    }
}

data class SesionesUsuarioAdminResponse(
    @SerializedName("usuarioId") val usuarioId: Long,
    @SerializedName("sesiones") val sesiones: List<ResumenSesionDto>? = emptyList()
)

data class RevocarSesionUsuarioAdminResponse(
    @SerializedName("usuarioId") val usuarioId: Long? = null,
    @SerializedName("sesionId") val sesionId: String? = null,
    @SerializedName("revocada") val revocada: Boolean = false
)

data class RevocarSesionesUsuarioResponse(
    @SerializedName("usuarioId") val usuarioId: Long? = null,
    @SerializedName("sesionesRevocadas") val sesionesRevocadas: Int = 0
)

data class CorreoPruebaRequest(
    @SerializedName("email") val email: String
)

data class CorreoPruebaResponse(
    @SerializedName("mensaje") val mensaje: String? = null,
    @SerializedName("destinatario") val destinatario: String? = null
)

// --- PERSONAS ADMIN (GET/POST /api/personas, GET /api/personas/{id}) ---

data class PersonaResumenDto(
    @SerializedName("idPersona") val idPersona: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("paisDocumentoId") val paisDocumentoId: Long? = null,
    @SerializedName("paisDocumento") val paisDocumento: String? = null,
    @SerializedName("tipoDocumentoId") val tipoDocumentoId: Long? = null,
    @SerializedName("tipoDocumento") val tipoDocumento: String? = null,
    @SerializedName("documentoEnmascarado") val documentoEnmascarado: String? = null,
    @SerializedName("fechaCreacion") val fechaCreacion: String? = null
)

data class PersonasPaginadasResponse(
    @SerializedName("personas") val personas: List<PersonaResumenDto>? = emptyList(),
    @SerializedName("pagina") val pagina: Int = 0,
    @SerializedName("tamano") val tamano: Int = 20,
    @SerializedName("total") val total: Long = 0L,
    @SerializedName("totalPaginas") val totalPaginas: Int = 0,
    @SerializedName("hayMas") val hayMas: Boolean = false
)

data class CrearPersonaRequest(
    @SerializedName("paisDocumento") val paisDocumento: PaisDto,
    @SerializedName("tipoDocumento") val tipoDocumento: TipoDocumentoDto,
    @SerializedName("rutDni") val rutDni: String,
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("telefono") val telefono: String,
    @SerializedName("email") val email: String
)

/**
 * Representa tanto la respuesta puntual de GET /api/personas/{id} como la entidad JPA
 * devuelta por POST /api/personas. Acepta paisDocumento/tipoDocumento como objeto o texto.
 */
data class PersonaDetalleDto(
    @SerializedName("idPersona") val idPersona: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("rutDni") val rutDni: String? = null,
    @SerializedName("telefono") val telefono: String? = null,
    @SerializedName("paisDocumentoId") val paisDocumentoId: Long? = null,
    @SerializedName("paisDocumento") val paisDocumento: JsonElement? = null,
    @SerializedName("tipoDocumentoId") val tipoDocumentoId: Long? = null,
    @SerializedName("tipoDocumento") val tipoDocumento: JsonElement? = null,
    @SerializedName("fechaCreacion") val fechaCreacion: String? = null
) {
    val paisDocumentoNombre: String?
        get() = extraerTextoOPropiedad(paisDocumento, "nombrePais")

    val paisDocumentoIdResuelto: Long?
        get() = paisDocumentoId ?: extraerLongPropiedad(paisDocumento, "idPais")

    val tipoDocumentoNombre: String?
        get() = extraerTextoOPropiedad(tipoDocumento, "codigoTipo", "descripcion")

    val tipoDocumentoIdResuelto: Long?
        get() = tipoDocumentoId ?: extraerLongPropiedad(tipoDocumento, "idTipoDocumento")

    companion object {
        private fun extraerTextoOPropiedad(element: JsonElement?, vararg keys: String): String? {
            if (element == null || element.isJsonNull) return null
            if (element.isJsonPrimitive) {
                return element.asString.takeIf { it.isNotBlank() }
            }
            if (element.isJsonObject) {
                val obj = element.asJsonObject
                for (key in keys) {
                    val field = obj.get(key)
                    if (field != null && !field.isJsonNull && field.isJsonPrimitive) {
                        val value = field.asString.trim()
                        if (value.isNotEmpty()) return value
                    }
                }
            }
            return null
        }

        private fun extraerLongPropiedad(element: JsonElement?, key: String): Long? {
            if (element == null || !element.isJsonObject) return null
            val field = element.asJsonObject.get(key) ?: return null
            if (field.isJsonNull || !field.isJsonPrimitive) return null
            return runCatching { field.asLong }.getOrNull()
        }
    }
}

// --- INVITACIONES ADMIN ---

data class CrearInvitacionRequest(
    @SerializedName("personaId") val personaId: Long,
    @SerializedName("rolId") val rolId: Long
)

data class CrearInvitacionResponse(
    @SerializedName("idInvitacion") val idInvitacion: Long,
    @SerializedName("fechaExpiracion") val fechaExpiracion: String? = null
)

data class InvitacionDto(
    @SerializedName("idInvitacion") val idInvitacion: Long,
    @SerializedName("personaId") val personaId: Long? = null,
    @SerializedName("emailDestinatario") val emailDestinatario: String? = null,
    @SerializedName("rol") val rol: String? = null,
    @SerializedName("fechaCreacion") val fechaCreacion: String? = null,
    @SerializedName("fechaExpiracion") val fechaExpiracion: String? = null,
    @SerializedName("estado") val estado: String? = null,
    @SerializedName("usada") val usada: Boolean = false,
    @SerializedName("fechaUso") val fechaUso: String? = null,
    @SerializedName("revocada") val revocada: Boolean = false,
    @SerializedName("fechaRevocacion") val fechaRevocacion: String? = null
) {
    val estadoNormalizado: String
        get() = estado?.trim()?.uppercase()?.ifBlank { null }
            ?: when {
                usada -> "USADA"
                revocada -> "REVOCADA"
                else -> "PENDIENTE"
            }

    val esPendiente: Boolean
        get() = estadoNormalizado == "PENDIENTE" && !usada && !revocada
}

data class RevocarInvitacionResponse(
    @SerializedName("idInvitacion") val idInvitacion: Long? = null,
    @SerializedName("revocada") val revocada: Boolean = false,
    @SerializedName("fechaRevocacion") val fechaRevocacion: String? = null
)

data class RevocarInvitacionesPersonaResponse(
    @SerializedName("personaId") val personaId: Long? = null,
    @SerializedName("invitacionesRevocadas") val invitacionesRevocadas: Int = 0
)

// --- EMPRESAS ADMIN ---

data class EmpresaDetalleDto(
    @SerializedName("idEmpresa") val idEmpresa: Long,
    @SerializedName("rutEmpresa") val rutEmpresa: String,
    @SerializedName("razonSocial") val razonSocial: String,
    @SerializedName("telefono") val telefono: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("activa") val activa: Boolean = true
) {
    fun aResumen(): EmpresaResumenDto = EmpresaResumenDto(
        idEmpresa = idEmpresa,
        rutEmpresa = rutEmpresa,
        razonSocial = razonSocial,
        activa = activa
    )
}

data class EmpresasPaginadasResponse(
    @SerializedName("empresas") val empresas: List<EmpresaResumenDto>? = emptyList(),
    @SerializedName("pagina") val pagina: Int = 0,
    @SerializedName("tamano") val tamano: Int = 20,
    @SerializedName("total") val total: Long = 0L,
    @SerializedName("totalPaginas") val totalPaginas: Int = 0,
    @SerializedName("hayMas") val hayMas: Boolean = false
)

data class EmpresaRequest(
    @SerializedName("rutEmpresa") val rutEmpresa: String,
    @SerializedName("razonSocial") val razonSocial: String,
    @SerializedName("telefono") val telefono: String? = null,
    @SerializedName("email") val email: String? = null
)

data class CambiarEstadoEmpresaRequest(
    @SerializedName("activa") val activa: Boolean
)
