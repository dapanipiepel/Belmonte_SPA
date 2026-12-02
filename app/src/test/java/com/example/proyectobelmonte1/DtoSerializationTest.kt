package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.aViaje
import com.example.proyectobelmonte1.data.remote.dto.AsignarEmpresaUsuarioRequest
import com.example.proyectobelmonte1.data.remote.dto.AsignarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.dto.CrearPasajeroRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.EditarTrasladoRequest
import com.example.proyectobelmonte1.data.remote.dto.HistorialTrasladoDto
import com.example.proyectobelmonte1.data.remote.dto.OperacionEstadoResponse
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TrasladoResponse
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.data.session.UserSession
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class DtoSerializationTest {

    private val gson = Gson()

    @Test
    fun deserializaAuthResponseConExpiresInEnSegundosYActivoEntero() {
        val json = """
            {
              "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzZXNzaW9uSWQiOiJzZXMtMTIzIn0.sig",
              "tokenType": "Bearer",
              "expiresIn": 43200,
              "usuario": {
                "idUsuario": 7,
                "idPersona": 12,
                "nombreCompleto": "Ana Admin",
                "email": "admin@belmonte.cl",
                "rol": "ADMINISTRADOR",
                "activo": 1
              }
            }
        """.trimIndent()

        val resp = gson.fromJson(json, AuthResponse::class.java)
        assertEquals(43200L, resp.expiresIn)
        assertEquals(7L, resp.usuario.idUsuario)
        assertEquals(12L, resp.usuario.idPersona)
        assertEquals(1, resp.usuario.activo)
        assertTrue(resp.usuario.esActivo)
        assertEquals("ses-123", SessionManager.extraerSessionIdDesdeJwt(resp.accessToken))
    }

    @Test
    fun deserializaTrasladoResponseSoloConIdsSinNpe() {
        val json = """
            {
              "id": 105,
              "solicitanteId": 10,
              "conductorId": 15,
              "vehiculoId": 3,
              "origen": { "id": 1, "comunaId": 15, "direccion": "Av. Providencia 1234", "latitud": -33.4262, "longitud": -70.6128 },
              "destino": { "id": 2, "comunaId": 22, "direccion": "Aeropuerto Pudahuel", "latitud": null, "longitud": null },
              "fechaHoraViaje": "2026-10-20T08:30:00-03:00",
              "fechaHoraTerminoEstimado": "2026-10-20T09:30:00-03:00",
              "numeroVuelo": "LA2401",
              "pasajeroIds": [1, 2],
              "estado": "ASIGNADO"
            }
        """.trimIndent()

        val traslado = gson.fromJson(json, TrasladoResponse::class.java)
        assertEquals(105L, traslado.id)
        assertEquals(listOf(1L, 2L), traslado.pasajerosSeguros)
        assertEquals("ASIGNADO", traslado.estadoSeguro)
        assertEquals(15L, traslado.origen?.comunaId)
        assertNull(traslado.destino?.latitud)

        val viaje = traslado.aViaje()
        assertEquals(105L, viaje.id)
        assertEquals(2, viaje.cantidadPasajeros)
        assertEquals("Av. Providencia 1234", viaje.origen)
    }

    @Test
    fun serializaCrearTrasladoYAsignacionConCamposExactosDeBackend() {
        val crear = CrearTrasladoRequest(
            origen = UbicacionRequestDto(comunaId = 15L, direccion = "Providencia 1234"),
            destino = UbicacionRequestDto(comunaId = 22L, direccion = "Aeropuerto"),
            fechaHoraViaje = "2026-10-20T08:30:00-03:00",
            fechaHoraTerminoEstimado = "2026-10-20T09:30:00-03:00",
            numeroVuelo = "LA2401",
            pasajeroIds = listOf(1L, 2L)
        )
        val jsonCrear = gson.toJson(crear)
        assertTrue(jsonCrear.contains("\"comunaId\":15"))
        assertTrue(jsonCrear.contains("\"fechaHoraTerminoEstimado\":\"2026-10-20T09:30:00-03:00\""))
        assertTrue(jsonCrear.contains("\"pasajeroIds\":[1,2]"))

        val crearConComunaNueva = CrearTrasladoRequest(
            origen = UbicacionRequestDto(comuna = "Ñuñoa", direccion = "Av. Irarrázaval 1500"),
            destino = UbicacionRequestDto(comuna = "Las Condes", direccion = "Av. Apoquindo 4500"),
            fechaHoraViaje = "2026-10-20T08:30:00-03:00",
            fechaHoraTerminoEstimado = "2026-10-20T09:30:00-03:00",
            numeroVuelo = null,
            pasajeroIds = listOf(1L)
        )
        val jsonCrearComunaNueva = gson.toJson(crearConComunaNueva)
        assertTrue(jsonCrearComunaNueva.contains("\"comuna\":\"Ñuñoa\""))
        assertTrue(jsonCrearComunaNueva.contains("\"comuna\":\"Las Condes\""))
        assertTrue(!jsonCrearComunaNueva.contains("\"comunaId\""))

        val editarMixto = EditarTrasladoRequest(
            origen = UbicacionRequestDto(comunaId = 15L, direccion = "Providencia 1234"),
            destino = UbicacionRequestDto(comuna = "Puerto Varas", direccion = "Costanera 500"),
            fechaHoraViaje = "2026-10-20T08:30:00-03:00",
            fechaHoraTerminoEstimado = "2026-10-20T09:30:00-03:00",
            numeroVuelo = null,
            motivo = "Cambio a comuna nueva"
        )
        val jsonEditarMixto = gson.toJson(editarMixto)
        assertTrue(jsonEditarMixto.contains("\"comunaId\":15"))
        assertTrue(jsonEditarMixto.contains("\"comuna\":\"Puerto Varas\""))

        val asignar = AsignarTrasladoRequest(conductorId = 15L, vehiculoId = 3L, motivo = "Reasignacion")
        val jsonAsignar = gson.toJson(asignar)
        assertTrue(jsonAsignar.contains("\"conductorId\":15"))
        assertTrue(jsonAsignar.contains("\"vehiculoId\":3"))
    }

    @Test
    fun deserializaHistorialVehiculoTipoYOperacionEstado() {
        val histJson = """
            {
              "id": 9,
              "tipo": "REASIGNACION",
              "estado": "ASIGNADO",
              "usuarioId": 1,
              "fechaHora": "2026-10-20T07:00:00Z",
              "motivo": "Reasignacion: cambio turno",
              "conductorAnteriorId": 5,
              "conductorNuevoId": 15,
              "vehiculoAnteriorId": 2,
              "vehiculoNuevoId": 3
            }
        """.trimIndent()
        val hist = gson.fromJson(histJson, HistorialTrasladoDto::class.java)
        assertEquals("REASIGNACION", hist.tipo)
        assertEquals(5L, hist.conductorAnteriorId)
        assertEquals(15L, hist.conductorNuevoId)

        val vehJson = """
            {
              "id": 4, "tipoId": 1, "tipo": "Van", "marcaId": 2, "marca": "Toyota",
              "modeloId": 5, "modelo": "HiAce", "patente": "ABCD12", "anio": 2024,
              "color": "Negro", "capacidadPasajeros": 10, "activo": true
            }
        """.trimIndent()
        val veh = gson.fromJson(vehJson, VehiculoResponse::class.java)
        assertEquals("Negro", veh.color)
        assertEquals(10, veh.capacidadPasajeros)

        val tipo = gson.fromJson("""{"id":1,"codigo":"VAN","descripcion":"Van Ejecutiva"}""", TipoVehiculoDto::class.java)
        assertEquals("VAN", tipo.codigo)
        assertEquals("Van Ejecutiva", tipo.descripcion)

        val reqVeh = gson.toJson(VehiculoRequest(1L, 5L, "ABCD12", 2024, "Negro", 10, true))
        assertTrue(reqVeh.contains("\"tipoId\":1"))
        assertTrue(reqVeh.contains("\"modeloId\":5"))
        assertTrue(reqVeh.contains("\"anio\":2024"))

        val reqVehTextoLibre = gson.toJson(
            VehiculoRequest(
                tipo = "Minibús Ejecutivo",
                marca = "Toyota",
                modelo = "Hiace GL",
                patente = "EFGH34",
                anio = 2025,
                color = "Blanco",
                capacidadPasajeros = 12,
                activo = true
            )
        )
        assertTrue(reqVehTextoLibre.contains("\"tipo\":\"Minibús Ejecutivo\""))
        assertTrue(reqVehTextoLibre.contains("\"marca\":\"Toyota\""))
        assertTrue(reqVehTextoLibre.contains("\"modelo\":\"Hiace GL\""))
        assertTrue(!reqVehTextoLibre.contains("\"tipoId\""))
        assertTrue(!reqVehTextoLibre.contains("\"marcaId\""))
        assertTrue(!reqVehTextoLibre.contains("\"modeloId\""))

        val reqVehMixto = gson.toJson(
            VehiculoRequest(
                tipoId = 1L,
                marcaId = 2L,
                modelo = "Coaster",
                patente = "IJKL56",
                anio = 2025,
                capacidadPasajeros = 24,
                activo = true
            )
        )
        assertTrue(reqVehMixto.contains("\"tipoId\":1"))
        assertTrue(reqVehMixto.contains("\"marcaId\":2"))
        assertTrue(reqVehMixto.contains("\"modelo\":\"Coaster\""))
        assertTrue(!reqVehMixto.contains("\"modeloId\""))

        val op = gson.fromJson("""{"estado":"COMPLETADA","codigo":201,"resultado":{"id":99}}""", OperacionEstadoResponse::class.java)
        assertEquals("COMPLETADA", op.estado)
        assertEquals(201, op.codigo)
        assertNotNull(op.resultado)

        // Verifica extracción JWT con payload Base64URL sin padding
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sessionId":"abc-999"}""".toByteArray(StandardCharsets.UTF_8))
        assertEquals("abc-999", SessionManager.extraerSessionIdDesdeJwt("hdr.$payload.sig"))
    }

    @Test
    fun serializaYDeserializaCatalogosPasajeroYEdicionRuta() {
        val pais = gson.fromJson("""{"idPais":6,"nombrePais":"Chile"}""", PaisDto::class.java)
        assertEquals(6L, pais.idPais)
        assertEquals("Chile", pais.nombrePais)

        val tipoDoc = gson.fromJson(
            """{"idTipoDocumento":6,"codigoTipo":"RUT","descripcion":"Rol Único Tributario"}""",
            TipoDocumentoDto::class.java
        )
        assertEquals(6L, tipoDoc.idTipoDocumento)
        assertEquals("RUT", tipoDoc.codigoTipo)

        val crearPas = gson.toJson(
            CrearPasajeroRequest(
                nombreCompleto = "Juan Pérez",
                paisDocumentoId = 6L,
                tipoDocumentoId = 6L,
                numeroDocumento = "14.444.444-4",
                email = "juan@belmonte.cl",
                telefono = "+56910000004",
                empresaId = 1L
            )
        )
        assertTrue(crearPas.contains("\"paisDocumentoId\":6"))
        assertTrue(crearPas.contains("\"tipoDocumentoId\":6"))
        assertTrue(crearPas.contains("\"empresaId\":1"))

        val editarSinVuelo = gson.toJson(
            EditarTrasladoRequest(
                origen = UbicacionRequestDto(2L, "Providencia 1234"),
                destino = UbicacionRequestDto(4L, "Aeropuerto"),
                fechaHoraViaje = "2026-11-29T10:00:00-03:00",
                fechaHoraTerminoEstimado = "2026-11-29T11:00:00-03:00",
                numeroVuelo = null,
                motivo = "Ajuste horario"
            )
        )
        assertTrue(editarSinVuelo.contains("\"motivo\":\"Ajuste horario\""))
        assertTrue(!editarSinVuelo.contains("\"numeroVuelo\""))

        val editarConVuelo = gson.toJson(
            EditarTrasladoRequest(
                origen = UbicacionRequestDto(2L, "Providencia 1234"),
                destino = UbicacionRequestDto(4L, "Aeropuerto"),
                fechaHoraViaje = "2026-11-29T10:00:00-03:00",
                fechaHoraTerminoEstimado = "2026-11-29T11:00:00-03:00",
                numeroVuelo = "LA100",
                motivo = null
            )
        )
        assertTrue(editarConVuelo.contains("\"numeroVuelo\":\"LA100\""))
    }

    @Test
    fun serializaYDeserializaEmpresaIdEnUsuarioSesionYRequestPatch() {
        val authJsonConEmpresa = """
            {
              "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzZXNzaW9uSWQiOiJzZXMtZW1wIn0.sig",
              "tokenType": "Bearer",
              "expiresIn": 3600,
              "usuario": {
                "idUsuario": 1,
                "idPersona": 10,
                "nombreCompleto": "Admin Empresa",
                "email": "admin@belmonte.cl",
                "rol": "ADMINISTRADOR",
                "activo": 1,
                "empresaId": 7
              }
            }
        """.trimIndent()

        val authConEmpresa = gson.fromJson(authJsonConEmpresa, AuthResponse::class.java)
        assertEquals(7L, authConEmpresa.usuario.empresaId)

        val usuarioSinEmpresa = gson.fromJson(
            """{"idUsuario":2,"idPersona":11,"nombreCompleto":"Sin Emp","email":"s@b.cl","rol":"SOLICITANTE","activo":1,"empresaId":null}""",
            UsuarioAuthDto::class.java
        )
        assertNull(usuarioSinEmpresa.empresaId)

        val sesionJson = gson.toJson(
            UserSession(
                accessToken = "tok",
                expiresAtEpochMillis = 9999999999L,
                idUsuario = 1L,
                idPersona = 10L,
                nombreCompleto = "Admin Empresa",
                email = "admin@belmonte.cl",
                rol = "ADMINISTRADOR",
                activo = 1,
                empresaId = 7L
            )
        )
        val sesionRestaurada = gson.fromJson(sesionJson, UserSession::class.java)
        assertEquals(7L, sesionRestaurada.empresaId)

        // PATCH /api/usuarios/{id}/empresa con Long
        val reqAsignarJson = gson.toJson(AsignarEmpresaUsuarioRequest(empresaId = 7L))
        assertEquals("""{"empresaId":7}""", reqAsignarJson)
        val reqAsignarParsed = gson.fromJson(reqAsignarJson, AsignarEmpresaUsuarioRequest::class.java)
        assertEquals(7L, reqAsignarParsed.empresaId)

        // PATCH /api/usuarios/{id}/empresa con null debe incluir explícitamente {"empresaId":null}
        val reqDesvincularJson = gson.toJson(AsignarEmpresaUsuarioRequest(empresaId = null))
        assertEquals("""{"empresaId":null}""", reqDesvincularJson)
        val jsonObj = JsonParser.parseString(reqDesvincularJson).asJsonObject
        assertTrue(jsonObj.has("empresaId"))
        assertTrue(jsonObj.get("empresaId").isJsonNull)
        val reqDesvincularParsed = gson.fromJson(reqDesvincularJson, AsignarEmpresaUsuarioRequest::class.java)
        assertNull(reqDesvincularParsed.empresaId)
    }
}
