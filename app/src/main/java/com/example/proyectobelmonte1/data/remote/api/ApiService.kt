package com.example.proyectobelmonte1.data.remote.api

import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoEmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarRolUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayRequest
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaRequest
import com.example.proyectobelmonte1.data.remote.dto.CorreoPruebaResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.EvaluarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayRequest
import com.example.proyectobelmonte1.data.remote.dto.IniciarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.QrJwksResponse
import com.example.proyectobelmonte1.data.remote.dto.RegistrarDispositivoRequest
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarInvitacionesPersonaResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionesUsuarioResponse
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesUsuarioAdminResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrRequest
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // --- AUTENTICACIÓN Y SESIONES (usuarios-service) ---

    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<AuthResponse>

    @POST("api/auth/renovar")
    suspend fun renovarSesion(): Response<AuthResponse>

    @POST("api/auth/logout")
    suspend fun logout(): Response<MensajeResponse>

    @GET("api/auth/sesiones")
    suspend fun obtenerSesionesPropias(): Response<SesionesResponse>

    @POST("api/auth/sesiones/revocar-otras")
    suspend fun revocarOtrasSesiones(): Response<RevocarOtrasSesionesResponse>

    @DELETE("api/auth/sesiones/{sesionId}")
    suspend fun revocarSesionPropia(
        @Path("sesionId") sesionId: String
    ): Response<RevocarSesionResponse>

    @POST("api/auth/activar")
    suspend fun activarCuenta(
        @Body request: ActivarCuentaRequest
    ): Response<MensajeResponse>

    @POST("api/auth/recuperacion")
    suspend fun solicitarRecuperacion(
        @Body request: SolicitarRecuperacionRequest
    ): Response<MensajeResponse>

    @POST("api/auth/recuperacion/cambiar")
    suspend fun cambiarPasswordRecuperacion(
        @Body request: CambiarPasswordRecuperacionRequest
    ): Response<MensajeResponse>

    // --- USUARIOS, CATÁLOGOS Y PASAJEROS (usuarios-service) ---

    @GET("api/usuarios")
    suspend fun obtenerUsuarios(): Response<List<UsuarioAuthDto>>

    @GET("api/conductores")
    suspend fun obtenerConductores(): Response<List<ConductorDto>>

    @GET("api/roles")
    suspend fun obtenerRoles(): Response<List<RolDto>>

    @POST("api/usuarios")
    suspend fun crearUsuarioDirecto(
        @Body request: CrearUsuarioDirectoRequest
    ): Response<UsuarioAuthDto>

    @PATCH("api/usuarios/{id}/estado")
    suspend fun cambiarEstadoUsuario(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CambiarEstadoRequest
    ): Response<UsuarioAuthDto>

    @PATCH("api/usuarios/{id}/rol")
    suspend fun cambiarRolUsuario(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CambiarRolUsuarioRequest
    ): Response<UsuarioAuthDto>

    @PATCH("api/usuarios/{id}/empresa")
    suspend fun asignarEmpresaUsuario(
        @Path("id") id: Long,
        @Body request: AsignarEmpresaUsuarioRequest
    ): Response<UsuarioAuthDto>

    @GET("api/usuarios/operaciones/cambio")
    suspend fun consultarOperacionCambioUsuario(
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    @GET("api/usuarios/{id}/sesiones")
    suspend fun obtenerSesionesUsuarioAdmin(
        @Path("id") id: Long
    ): Response<SesionesUsuarioAdminResponse>

    @DELETE("api/usuarios/{id}/sesiones/{sesionId}")
    suspend fun revocarSesionUsuarioAdmin(
        @Path("id") id: Long,
        @Path("sesionId") sesionId: String
    ): Response<RevocarSesionUsuarioAdminResponse>

    @POST("api/usuarios/{id}/revocar-sesiones")
    suspend fun revocarTodasSesionesUsuarioAdmin(
        @Path("id") id: Long
    ): Response<RevocarSesionesUsuarioResponse>

    @POST("api/usuarios/correo-prueba")
    suspend fun enviarCorreoPrueba(
        @Body request: CorreoPruebaRequest
    ): Response<CorreoPruebaResponse>

    // --- PERSONAS E INVITACIONES ADMIN (usuarios-service) ---

    @GET("api/personas")
    suspend fun obtenerPersonas(
        @Query("q") q: String? = null,
        @Query("nombre") nombre: String? = null,
        @Query("email") email: String? = null,
        @Query("documento") documento: String? = null,
        @Query("paisDocumentoId") paisDocumentoId: Long? = null,
        @Query("tipoDocumentoId") tipoDocumentoId: Long? = null,
        @Query("conUsuario") conUsuario: Boolean? = null,
        @Query("pagina") pagina: Int? = null,
        @Query("tamano") tamano: Int? = null
    ): Response<JsonElement>

    @GET("api/personas/{id}")
    suspend fun obtenerPersonaPorId(
        @Path("id") id: Long
    ): Response<PersonaDetalleDto>

    @POST("api/personas")
    suspend fun crearPersona(
        @Body request: CrearPersonaRequest
    ): Response<PersonaDetalleDto>

    @GET("api/invitaciones")
    suspend fun obtenerInvitaciones(
        @Query("personaId") personaId: Long? = null
    ): Response<List<InvitacionDto>>

    @POST("api/invitaciones")
    suspend fun crearInvitacion(
        @Body request: CrearInvitacionRequest
    ): Response<CrearInvitacionResponse>

    @POST("api/invitaciones/{id}/revocar")
    suspend fun revocarInvitacion(
        @Path("id") id: Long
    ): Response<RevocarInvitacionResponse>

    @POST("api/invitaciones/personas/{personaId}/revocar")
    suspend fun revocarInvitacionesPersona(
        @Path("personaId") personaId: Long
    ): Response<RevocarInvitacionesPersonaResponse>

    // --- CATÁLOGOS Y EMPRESAS (usuarios-service) ---

    @GET("api/comunas")
    suspend fun obtenerComunas(): Response<List<ComunaDto>>

    @GET("api/paises")
    suspend fun obtenerPaises(): Response<List<PaisDto>>

    @GET("api/tipos-documento")
    suspend fun obtenerTiposDocumento(): Response<List<TipoDocumentoDto>>

    @GET("api/empresas")
    suspend fun obtenerEmpresas(
        @Query("q") q: String? = null,
        @Query("soloActivas") soloActivas: Boolean? = null
    ): Response<List<EmpresaResumenDto>>

    @GET("api/empresas")
    suspend fun obtenerEmpresasAdmin(
        @Query("q") q: String? = null,
        @Query("rut") rut: String? = null,
        @Query("razonSocial") razonSocial: String? = null,
        @Query("soloActivas") soloActivas: Boolean? = null,
        @Query("pagina") pagina: Int? = null,
        @Query("tamano") tamano: Int? = null
    ): Response<JsonElement>

    @GET("api/empresas/{id}")
    suspend fun obtenerEmpresaPorId(
        @Path("id") id: Long
    ): Response<EmpresaDetalleDto>

    @POST("api/empresas")
    suspend fun crearEmpresa(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: EmpresaRequest
    ): Response<EmpresaDetalleDto>

    @PUT("api/empresas/{id}")
    suspend fun actualizarEmpresa(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: EmpresaRequest
    ): Response<EmpresaDetalleDto>

    @PATCH("api/empresas/{id}/estado")
    suspend fun cambiarEstadoEmpresa(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CambiarEstadoEmpresaRequest
    ): Response<EmpresaDetalleDto>

    @GET("api/empresas/operaciones")
    suspend fun consultarOperacionEmpresa(
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    @POST("api/pasajeros")
    suspend fun crearPasajero(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CrearPasajeroRequest
    ): Response<PasajeroDto>

    @GET("api/pasajeros/operaciones")
    suspend fun consultarOperacionPasajero(
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    @POST("api/pasajeros/busquedas")
    suspend fun buscarPasajeros(
        @Body request: BusquedaPasajeroRequest
    ): Response<BusquedaPasajeroResponse>

    // --- VEHÍCULOS (vehiculos-service) ---

    @GET("api/vehiculos")
    suspend fun obtenerVehiculos(
        @Query("soloActivos") soloActivos: Boolean? = null
    ): Response<List<VehiculoResponse>>

    @GET("api/vehiculos/{id}")
    suspend fun obtenerVehiculoPorId(
        @Path("id") id: Long
    ): Response<VehiculoResponse>

    @POST("api/vehiculos")
    suspend fun crearVehiculo(
        @Body request: VehiculoRequest
    ): Response<VehiculoResponse>

    @PATCH("api/vehiculos/{id}/estado")
    suspend fun cambiarEstadoVehiculo(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CambiarEstadoRequest
    ): Response<VehiculoResponse>

    @GET("api/vehiculos/operaciones/estado")
    suspend fun consultarEstadoOperacionVehiculo(
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    @GET("api/vehiculos/catalogos/tipos")
    suspend fun obtenerTiposVehiculo(): Response<List<TipoVehiculoDto>>

    @GET("api/vehiculos/catalogos/marcas")
    suspend fun obtenerMarcasVehiculo(): Response<List<MarcaVehiculoDto>>

    @GET("api/vehiculos/catalogos/modelos")
    suspend fun obtenerModelosVehiculo(): Response<List<ModeloVehiculoDto>>

    // --- TRASLADOS (viajes-service) ---

    @POST("api/traslados")
    suspend fun crearTraslado(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CrearTrasladoRequest
    ): Response<TrasladoResponse>

    @GET("api/traslados")
    suspend fun obtenerTraslados(): Response<List<TrasladoResponse>>

    @GET("api/traslados/pendientes")
    suspend fun obtenerTrasladosPendientes(): Response<List<TrasladoResponse>>

    @GET("api/traslados/{id}")
    suspend fun obtenerTrasladoPorId(
        @Path("id") id: Long
    ): Response<TrasladoResponse>

    @GET("api/traslados/{id}/historial")
    suspend fun obtenerHistorialTraslado(
        @Path("id") id: Long
    ): Response<List<HistorialTrasladoDto>>

    @PUT("api/traslados/{id}/asignar")
    suspend fun asignarTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: AsignarTrasladoRequest
    ): Response<TrasladoResponse>

    @PATCH("api/traslados/{id}/ruta")
    suspend fun editarRutaTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: EditarTrasladoRequest
    ): Response<TrasladoResponse>

    @PATCH("api/traslados/{id}/estado")
    suspend fun cambiarEstadoTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CambiarEstadoTrasladoRequest
    ): Response<TrasladoResponse>

    @POST("api/traslados/{id}/cancelar")
    suspend fun cancelarTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CancelarTrasladoRequest
    ): Response<TrasladoResponse>

    @GET("api/traslados/operaciones/{tipo}")
    suspend fun consultarOperacionTraslado(
        @Path("tipo") tipo: String,
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    // --- QR FIRMADO Y VERIFICABLE ES256 (viajes-service) ---

    @GET("api/traslados/qr/keys")
    suspend fun obtenerClavesQr(): Response<QrJwksResponse>

    @Headers("Cache-Control: no-store")
    @POST("api/traslados/{id}/qr")
    suspend fun emitirQrTraslado(
        @Path("id") id: Long
    ): Response<EmitirQrResponse>

    @Headers("Cache-Control: no-store")
    @POST("api/traslados/{id}/qr/verificar")
    suspend fun verificarQrTraslado(
        @Path("id") id: Long,
        @Body request: VerificarQrRequest
    ): Response<VerificarQrResponse>

    // --- NOTIFICACIONES PUSH Y DISPOSITIVOS (usuarios-service) ---

    @Headers("Cache-Control: no-store")
    @POST("api/dispositivos")
    suspend fun registrarDispositivo(
        @Body request: RegistrarDispositivoRequest
    ): Response<MensajeResponse>

    @Headers("Cache-Control: no-store")
    @HTTP(method = "DELETE", path = "api/dispositivos", hasBody = true)
    suspend fun desregistrarDispositivo(
        @Body request: RegistrarDispositivoRequest
    ): Response<MensajeResponse>

    // --- CU-13: PAGO WEBPAY INTEGRACIÓN Y BOLETA (vía :8080) ---

    @Headers("Cache-Control: no-store")
    @POST("api/pagos/webpay/iniciar")
    suspend fun iniciarPagoWebpay(
        @Body request: IniciarWebpayRequest
    ): Response<IniciarWebpayResponse>

    @Headers("Cache-Control: no-store")
    @POST("api/pagos/webpay/confirmar")
    suspend fun confirmarPagoWebpay(
        @Body request: ConfirmarWebpayRequest
    ): Response<ConfirmarWebpayResponse>

    // --- CU-14: EVALUACIÓN DE SERVICIO Y CONDUCTOR EN TRASLADO FINALIZADO ---

    @Headers("Cache-Control: no-store")
    @POST("api/traslados/{id}/evaluar")
    suspend fun evaluarTraslado(
        @Path("id") id: Long,
        @Body request: EvaluarTrasladoRequest
    ): Response<EvaluacionTrasladoResponse>
}
