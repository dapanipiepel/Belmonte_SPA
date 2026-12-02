package com.example.proyectobelmonte1.data

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import com.example.proyectobelmonte1.data.remote.IdempotencyKeyStore
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoEmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarRolUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaRequest
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresasPaginadasResponse
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.PersonasPaginadasResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionesPersonaResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionesUsuarioResponse
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.SesionesUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import retrofit2.Response
import java.io.IOException

/**
 * Repositorio administrativo de usuarios-service (Usuarios, Roles, Personas, Invitaciones y Empresas).
 * Respeta Cache-Control: no-store sin persistir PII administrativa en Room.
 */
class AdminUsuariosRepository(
    private val apiService: ApiService,
    private val keyStore: IdempotencyKeyStore = IdempotencyKeyStore(),
    private val gson: Gson = Gson()
) {

    // --- USUARIOS Y ROLES ---

    suspend fun obtenerUsuarios(): Resultado<List<UsuarioAuthDto>> =
        ejecutarLectura("Sin conexión al cargar usuarios.") {
            apiService.obtenerUsuarios()
        }.mapOrDefault { it ?: emptyList() }

    suspend fun obtenerRoles(): Resultado<List<RolDto>> =
        ejecutarLectura("Sin conexión al cargar roles.") {
            apiService.obtenerRoles()
        }.mapOrDefault { it ?: emptyList() }

    suspend fun crearUsuarioDirecto(request: CrearUsuarioDirectoRequest): Resultado<UsuarioAuthDto> {
        return try {
            val response = apiService.crearUsuarioDirecto(request)
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                val msg = if (response.code() == 403) {
                    val detalle = ApiErrorParser.parse(response)
                    if (detalle.contains("deshabilit", ignoreCase = true) || detalle.contains("permis", ignoreCase = true)) {
                        detalle
                    } else {
                        "Alta directa de usuarios deshabilitada o sin permisos (403). Usa invitaciones."
                    }
                } else {
                    ApiErrorParser.parse(response)
                }
                Resultado.ErrorNegocio(response.code(), msg)
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al crear usuario.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al crear usuario.")
        }
    }

    suspend fun cambiarEstadoUsuario(
        usuarioId: Long,
        activo: Boolean,
        idempotencyKey: String? = null
    ): Resultado<UsuarioAuthDto> {
        val intentKey = "admin:usuario:estado:$usuarioId:$activo"
        return ejecutarOperacionIdempotenteUsuario(
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { clave ->
            apiService.cambiarEstadoUsuario(
                id = usuarioId,
                idempotencyKey = clave,
                request = CambiarEstadoRequest(activo = activo)
            )
        }
    }

    suspend fun cambiarRolUsuario(
        usuarioId: Long,
        rolId: Long,
        idempotencyKey: String? = null
    ): Resultado<UsuarioAuthDto> {
        val intentKey = "admin:usuario:rol:$usuarioId:$rolId"
        return ejecutarOperacionIdempotenteUsuario(
            intentKey = intentKey,
            explicitKey = idempotencyKey
        ) { clave ->
            apiService.cambiarRolUsuario(
                id = usuarioId,
                idempotencyKey = clave,
                request = CambiarRolUsuarioRequest(rolId = rolId)
            )
        }
    }

    suspend fun asignarEmpresaUsuario(
        usuarioId: Long,
        empresaId: Long?
    ): Resultado<UsuarioAuthDto> {
        if (usuarioId <= 0L) {
            return Resultado.ErrorNegocio(400, "Identificador de usuario inválido.")
        }
        if (empresaId != null && empresaId <= 0L) {
            return Resultado.ErrorNegocio(400, "Identificador de empresa inválido.")
        }
        return ejecutarLecturaRequerida("Sin conexión al actualizar la empresa del usuario.") {
            apiService.asignarEmpresaUsuario(
                id = usuarioId,
                request = AsignarEmpresaUsuarioRequest(empresaId = empresaId)
            )
        }
    }

    suspend fun obtenerSesionesUsuario(usuarioId: Long): Resultado<SesionesUsuarioAdminResponse> =
        ejecutarLecturaRequerida("Sin conexión al consultar sesiones del usuario.") {
            apiService.obtenerSesionesUsuarioAdmin(usuarioId)
        }

    suspend fun revocarSesionUsuario(
        usuarioId: Long,
        sesionId: String
    ): Resultado<RevocarSesionUsuarioAdminResponse> =
        ejecutarLecturaRequerida("Sin conexión al revocar la sesión del usuario.") {
            apiService.revocarSesionUsuarioAdmin(usuarioId, sesionId)
        }

    suspend fun revocarTodasSesionesUsuario(usuarioId: Long): Resultado<RevocarSesionesUsuarioResponse> =
        ejecutarLecturaRequerida("Sin conexión al revocar las sesiones del usuario.") {
            apiService.revocarTodasSesionesUsuarioAdmin(usuarioId)
        }

    suspend fun enviarCorreoPrueba(email: String): Resultado<CorreoPruebaResponse> =
        ejecutarLecturaRequerida("Sin conexión al enviar correo de prueba SMTP.") {
            apiService.enviarCorreoPrueba(CorreoPruebaRequest(email = email.trim()))
        }

    // --- PERSONAS ---

    suspend fun obtenerPersonas(
        q: String? = null,
        nombre: String? = null,
        email: String? = null,
        documento: String? = null,
        paisDocumentoId: Long? = null,
        tipoDocumentoId: Long? = null,
        conUsuario: Boolean? = null,
        pagina: Int? = 0,
        tamano: Int? = 20
    ): Resultado<PersonasPaginadasResponse> {
        return try {
            val response = apiService.obtenerPersonas(
                q = q?.trim()?.takeIf { it.isNotEmpty() },
                nombre = nombre?.trim()?.takeIf { it.isNotEmpty() },
                email = email?.trim()?.takeIf { it.isNotEmpty() },
                documento = documento?.trim()?.takeIf { it.isNotEmpty() },
                paisDocumentoId = paisDocumentoId,
                tipoDocumentoId = tipoDocumentoId,
                conUsuario = conUsuario,
                pagina = pagina,
                tamano = tamano
            )
            if (response.isSuccessful) {
                Resultado.Exito(parsearPersonasRespuesta(response.body()))
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar personas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar personas.")
        }
    }

    suspend fun obtenerPersonaDetalle(personaId: Long): Resultado<PersonaDetalleDto> =
        ejecutarLecturaRequerida("Sin conexión al consultar detalle de la persona.") {
            apiService.obtenerPersonaPorId(personaId)
        }

    suspend fun crearPersona(request: CrearPersonaRequest): Resultado<PersonaDetalleDto> =
        ejecutarLecturaRequerida("Sin conexión al registrar persona.") {
            apiService.crearPersona(request)
        }

    // --- INVITACIONES ---

    suspend fun obtenerInvitaciones(personaId: Long? = null): Resultado<List<InvitacionDto>> =
        ejecutarLectura("Sin conexión al cargar invitaciones.") {
            apiService.obtenerInvitaciones(personaId)
        }.mapOrDefault { it ?: emptyList() }

    suspend fun crearInvitacion(personaId: Long, rolId: Long): Resultado<CrearInvitacionResponse> =
        ejecutarLecturaRequerida("Sin conexión al emitir invitación.") {
            apiService.crearInvitacion(CrearInvitacionRequest(personaId = personaId, rolId = rolId))
        }

    suspend fun revocarInvitacion(invitacionId: Long): Resultado<RevocarInvitacionResponse> =
        ejecutarLecturaRequerida("Sin conexión al revocar invitación.") {
            apiService.revocarInvitacion(invitacionId)
        }

    suspend fun revocarInvitacionesPersona(personaId: Long): Resultado<RevocarInvitacionesPersonaResponse> =
        ejecutarLecturaRequerida("Sin conexión al revocar invitaciones de la persona.") {
            apiService.revocarInvitacionesPersona(personaId)
        }

    // --- EMPRESAS ---

    suspend fun obtenerEmpresas(
        q: String? = null,
        rut: String? = null,
        razonSocial: String? = null,
        soloActivas: Boolean = false,
        pagina: Int? = 0,
        tamano: Int? = 20
    ): Resultado<EmpresasPaginadasResponse> {
        return try {
            val response = apiService.obtenerEmpresasAdmin(
                q = q?.trim()?.takeIf { it.isNotEmpty() },
                rut = rut?.trim()?.takeIf { it.isNotEmpty() },
                razonSocial = razonSocial?.trim()?.takeIf { it.isNotEmpty() },
                soloActivas = soloActivas,
                pagina = pagina,
                tamano = tamano
            )
            if (response.isSuccessful) {
                Resultado.Exito(parsearEmpresasRespuesta(response.body()))
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed("Sin conexión al cargar empresas.")
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al cargar empresas.")
        }
    }

    suspend fun obtenerEmpresaDetalle(empresaId: Long): Resultado<EmpresaDetalleDto> =
        ejecutarLecturaRequerida("Sin conexión al consultar detalle de la empresa.") {
            apiService.obtenerEmpresaPorId(empresaId)
        }

    suspend fun crearEmpresa(
        request: EmpresaRequest,
        idempotencyKey: String? = null
    ): Resultado<EmpresaDetalleDto> {
        val intentKey = "admin:empresa:crear:${request.rutEmpresa.trim().uppercase()}:${request.razonSocial.trim()}"
        return ejecutarOperacionIdempotenteEmpresa(
            intentKey = intentKey,
            explicitKey = idempotencyKey,
            defaultSuccessCode = 201
        ) { clave ->
            apiService.crearEmpresa(clave, request)
        }
    }

    suspend fun actualizarEmpresa(
        empresaId: Long,
        request: EmpresaRequest,
        idempotencyKey: String? = null
    ): Resultado<EmpresaDetalleDto> {
        val intentKey = "admin:empresa:editar:$empresaId:${request.hashCode()}"
        return ejecutarOperacionIdempotenteEmpresa(
            intentKey = intentKey,
            explicitKey = idempotencyKey,
            defaultSuccessCode = 200
        ) { clave ->
            apiService.actualizarEmpresa(empresaId, clave, request)
        }
    }

    suspend fun cambiarEstadoEmpresa(
        empresaId: Long,
        activa: Boolean,
        idempotencyKey: String? = null
    ): Resultado<EmpresaDetalleDto> {
        val intentKey = "admin:empresa:estado:$empresaId:$activa"
        return ejecutarOperacionIdempotenteEmpresa(
            intentKey = intentKey,
            explicitKey = idempotencyKey,
            defaultSuccessCode = 200
        ) { clave ->
            apiService.cambiarEstadoEmpresa(
                id = empresaId,
                idempotencyKey = clave,
                request = CambiarEstadoEmpresaRequest(activa = activa)
            )
        }
    }

    // --- HELPERS IDEMPOTENTES Y PARSEO ---

    private suspend fun ejecutarOperacionIdempotenteUsuario(
        intentKey: String,
        explicitKey: String?,
        call: suspend (String) -> Response<UsuarioAuthDto>
    ): Resultado<UsuarioAuthDto> {
        val clave = explicitKey ?: keyStore.getOrCreate(intentKey)
        return try {
            val response = call(clave)
            when {
                response.isSuccessful && response.body() != null -> {
                    keyStore.clear(intentKey)
                    Resultado.Exito(response.body()!!)
                }
                response.code() in CODIGOS_RESULTADO_INCIERTO -> {
                    consultarOperacionCambioUsuario(clave, intentKey)
                }
                else -> {
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacionCambioUsuario(clave, intentKey)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado al actualizar usuario.")
        }
    }

    private suspend fun consultarOperacionCambioUsuario(
        clave: String,
        intentKey: String
    ): Resultado<UsuarioAuthDto> {
        return try {
            val resp = apiService.consultarOperacionCambioUsuario(clave)
            if (!resp.isSuccessful || resp.body() == null) {
                if (resp.code() == 401) {
                    return Resultado.ErrorNegocio(401, ApiErrorParser.parse(resp))
                }
                return Resultado.ResultadoIncierto(
                    clave,
                    "No se pudo verificar el cambio del usuario. Se conservó la clave para reintentar."
                )
            }
            interpretarOperacion(
                op = resp.body()!!,
                clave = clave,
                intentKey = intentKey,
                defaultSuccessCode = 200,
                clazz = UsuarioAuthDto::class.java,
                etiqueta = "cambio de usuario"
            )
        } catch (_: IOException) {
            Resultado.ResultadoIncierto(
                clave,
                "Sin conexión al verificar el cambio de usuario. Se conservó la clave para reintentar."
            )
        } catch (_: Exception) {
            Resultado.ResultadoIncierto(
                clave,
                "No se pudo interpretar el estado del cambio de usuario."
            )
        }
    }

    private suspend fun ejecutarOperacionIdempotenteEmpresa(
        intentKey: String,
        explicitKey: String?,
        defaultSuccessCode: Int,
        call: suspend (String) -> Response<EmpresaDetalleDto>
    ): Resultado<EmpresaDetalleDto> {
        val clave = explicitKey ?: keyStore.getOrCreate(intentKey)
        return try {
            val response = call(clave)
            when {
                response.isSuccessful && response.body() != null -> {
                    keyStore.clear(intentKey)
                    Resultado.Exito(response.body()!!)
                }
                response.code() in CODIGOS_RESULTADO_INCIERTO -> {
                    consultarOperacionEmpresa(clave, intentKey, defaultSuccessCode)
                }
                else -> {
                    keyStore.clear(intentKey)
                    Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
                }
            }
        } catch (_: IOException) {
            consultarOperacionEmpresa(clave, intentKey, defaultSuccessCode)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado en operación de empresa.")
        }
    }

    private suspend fun consultarOperacionEmpresa(
        clave: String,
        intentKey: String,
        defaultSuccessCode: Int
    ): Resultado<EmpresaDetalleDto> {
        return try {
            val resp = apiService.consultarOperacionEmpresa(clave)
            if (!resp.isSuccessful || resp.body() == null) {
                if (resp.code() == 401) {
                    return Resultado.ErrorNegocio(401, ApiErrorParser.parse(resp))
                }
                return Resultado.ResultadoIncierto(
                    clave,
                    "No se pudo verificar la operación de empresa. Se conservó la clave para reintentar."
                )
            }
            interpretarOperacion(
                op = resp.body()!!,
                clave = clave,
                intentKey = intentKey,
                defaultSuccessCode = defaultSuccessCode,
                clazz = EmpresaDetalleDto::class.java,
                etiqueta = "operación de empresa"
            )
        } catch (_: IOException) {
            Resultado.ResultadoIncierto(
                clave,
                "Sin conexión al verificar la operación de empresa. Se conservó la clave para reintentar."
            )
        } catch (_: Exception) {
            Resultado.ResultadoIncierto(
                clave,
                "No se pudo interpretar el estado de la operación de empresa."
            )
        }
    }

    private fun <T> interpretarOperacion(
        op: OperacionEstadoResponse,
        clave: String,
        intentKey: String,
        defaultSuccessCode: Int,
        clazz: Class<T>,
        etiqueta: String
    ): Resultado<T> {
        return when (op.estado?.trim()?.uppercase()) {
            "COMPLETADA" -> {
                val code = op.codigo ?: defaultSuccessCode
                keyStore.clear(intentKey)
                if (code in 200..299 && op.resultado != null && !op.resultado.isJsonNull) {
                    val dto = gson.fromJson(op.resultado, clazz)
                    Resultado.Exito(dto)
                } else {
                    Resultado.ErrorNegocio(code, ApiErrorParser.parseJsonElement(code, op.resultado))
                }
            }
            "PENDIENTE" -> Resultado.OperacionPendiente(
                clave,
                "La $etiqueta sigue pendiente de confirmación en el servidor. Reintenta con la misma clave más tarde."
            )
            else -> Resultado.ResultadoIncierto(
                clave,
                "Resultado incierto (NO_DISPONIBLE) en $etiqueta: no asumas fracaso; verifica el listado o reintenta con la misma clave."
            )
        }
    }

    internal fun parsearPersonasRespuesta(body: JsonElement?): PersonasPaginadasResponse {
        if (body == null || body.isJsonNull) {
            return PersonasPaginadasResponse()
        }
        if (body.isJsonArray) {
            val type = object : TypeToken<List<PersonaResumenDto>>() {}.type
            val lista: List<PersonaResumenDto> = gson.fromJson(body, type) ?: emptyList()
            return PersonasPaginadasResponse(
                personas = lista,
                pagina = 0,
                tamano = lista.size,
                total = lista.size.toLong(),
                totalPaginas = if (lista.isEmpty()) 0 else 1,
                hayMas = false
            )
        }
        return gson.fromJson(body, PersonasPaginadasResponse::class.java) ?: PersonasPaginadasResponse()
    }

    internal fun parsearEmpresasRespuesta(body: JsonElement?): EmpresasPaginadasResponse {
        if (body == null || body.isJsonNull) {
            return EmpresasPaginadasResponse()
        }
        if (body.isJsonArray) {
            val type = object : TypeToken<List<EmpresaResumenDto>>() {}.type
            val lista: List<EmpresaResumenDto> = gson.fromJson(body, type) ?: emptyList()
            return EmpresasPaginadasResponse(
                empresas = lista,
                pagina = 0,
                tamano = lista.size,
                total = lista.size.toLong(),
                totalPaginas = if (lista.isEmpty()) 0 else 1,
                hayMas = false
            )
        }
        return gson.fromJson(body, EmpresasPaginadasResponse::class.java) ?: EmpresasPaginadasResponse()
    }

    private suspend fun <T> ejecutarLectura(
        errorRedMensaje: String,
        call: suspend () -> Response<T>
    ): Resultado<T?> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                Resultado.Exito(response.body())
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed(errorRedMensaje)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado.")
        }
    }

    private suspend fun <T> ejecutarLecturaRequerida(
        errorRedMensaje: String,
        call: suspend () -> Response<T>
    ): Resultado<T> {
        return try {
            val response = call()
            if (response.isSuccessful && response.body() != null) {
                Resultado.Exito(response.body()!!)
            } else {
                Resultado.ErrorNegocio(response.code(), ApiErrorParser.parse(response))
            }
        } catch (_: IOException) {
            Resultado.ErrorRed(errorRedMensaje)
        } catch (e: Exception) {
            Resultado.ErrorNegocio(500, e.localizedMessage ?: "Error inesperado.")
        }
    }

    private inline fun <T, R> Resultado<T>.mapOrDefault(transform: (T) -> R): Resultado<R> {
        return when (this) {
            is Resultado.Exito -> Resultado.Exito(transform(datos))
            is Resultado.ErrorRed -> this
            is Resultado.ErrorNegocio -> this
            is Resultado.OperacionPendiente -> this
            is Resultado.ResultadoIncierto -> this
        }
    }

    companion object {
        private val CODIGOS_RESULTADO_INCIERTO = setOf(502, 503, 504)
    }
}
