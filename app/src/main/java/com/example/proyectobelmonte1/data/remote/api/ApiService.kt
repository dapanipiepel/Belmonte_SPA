package com.example.proyectobelmonte1.data.remote.api

import com.example.proyectobelmonte1.data.remote.dto.ActivarCuentaRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.BusquedaPasajeroResponse
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarPasswordRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.LoginRequest
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.MensajeResponse
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PasajeroDto
import com.example.proyectobelmonte1.data.remote.dto.RevocarOtrasSesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.RevocarSesionResponse
import com.example.proyectobelmonte1.data.remote.dto.SesionesResponse
import com.example.proyectobelmonte1.data.remote.dto.SolicitarRecuperacionRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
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
}
