package com.example.proyectobelmonte1.data.remote.api

import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoRequest
import com.example.proyectobelmonte1.data.remote.dto.CambiarEstadoTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CancelarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearVehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.VehiculoDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // --- VEHÍCULOS ---

    @GET("api/vehiculos")
    suspend fun obtenerVehiculos(
        @Query("soloActivos") soloActivos: Boolean? = null
    ): Response<List<VehiculoDto>>

    @GET("api/vehiculos/{id}")
    suspend fun obtenerVehiculoPorId(
        @Path("id") id: Long
    ): Response<VehiculoDto>

    @POST("api/vehiculos")
    suspend fun crearVehiculo(
        @Body request: CrearVehiculoRequest
    ): Response<VehiculoDto>

    @PATCH("api/vehiculos/{id}/estado")
    suspend fun cambiarEstadoVehiculo(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String? = null,
        @Body request: CambiarEstadoRequest
    ): Response<VehiculoDto>

    @GET("api/vehiculos/operaciones/estado")
    suspend fun consultarEstadoOperacionVehiculo(
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>

    @GET("api/vehiculos/catalogos/tipos")
    suspend fun obtenerTiposVehiculo(): Response<List<TipoVehiculoDto>>

    @GET("api/vehiculos/catalogos/marcas")
    suspend fun obtenerMarcasVehiculo(): Response<List<MarcaVehiculoDto>>

    @GET("api/vehiculos/catalogos/modelos")
    suspend fun obtenerModelosVehiculo(
        @Query("marcaId") marcaId: Long? = null
    ): Response<List<ModeloVehiculoDto>>

    // --- TRASLADOS ---

    @POST("api/traslados")
    suspend fun crearTraslado(
        @Header("Idempotency-Key") idempotencyKey: String? = null,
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
        @Header("Idempotency-Key") idempotencyKey: String? = null,
        @Body request: AsignarTrasladoRequest
    ): Response<TrasladoResponse>

    @PATCH("api/traslados/{id}/ruta")
    suspend fun editarRutaTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String? = null,
        @Body request: EditarTrasladoRequest
    ): Response<TrasladoResponse>

    @PATCH("api/traslados/{id}/estado")
    suspend fun cambiarEstadoTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String? = null,
        @Body request: CambiarEstadoTrasladoRequest
    ): Response<TrasladoResponse>

    @POST("api/traslados/{id}/cancelar")
    suspend fun cancelarTraslado(
        @Path("id") id: Long,
        @Header("Idempotency-Key") idempotencyKey: String? = null,
        @Body request: CancelarTrasladoRequest
    ): Response<TrasladoResponse>

    @GET("api/traslados/operaciones/{tipo}")
    suspend fun consultarOperacionTraslado(
        @Path("tipo") tipo: String,
        @Query("clave") clave: String
    ): Response<OperacionEstadoResponse>
}
