package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.ApiErrorParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorParserTest {

    @Test
    fun parseaErrorJsonDeUsuariosService() {
        val mensaje = ApiErrorParser.parseRaw(401, """{"error":"Correo o contrasena incorrectos"}""")
        assertEquals("Correo o contrasena incorrectos", mensaje)
    }

    @Test
    fun parseaTextoPlanoDeVehiculosService() {
        val mensaje = ApiErrorParser.parseRaw(409, "Conflicto de integridad de datos")
        assertEquals("Conflicto de integridad de datos", mensaje)
    }

    @Test
    fun priorizaMensajeEspecificoSobreErrorGenericoSpringBoot() {
        val body = """{"timestamp":"2026-11-28T10:00:00Z","status":409,"error":"Conflict","message":"Conductor ocupado en el horario solicitado","path":"/api/traslados/1/asignar"}"""
        val mensaje = ApiErrorParser.parseRaw(409, body)
        assertEquals("Conductor ocupado en el horario solicitado", mensaje)
    }

    @Test
    fun usaFallbackPorCodigoCuandoErrorEsGenericoSpringBootSinMessage() {
        val body = """{"timestamp":"2026-11-28T10:00:00Z","status":503,"error":"Service Unavailable","path":"/api/traslados"}"""
        val mensaje = ApiErrorParser.parseRaw(503, body)
        assertTrue(mensaje.contains("no disponible", ignoreCase = true))
    }

    @Test
    fun usaFallbackParaTodosLosCodigosCriticos() {
        listOf(400, 401, 403, 404, 409, 429, 503).forEach { code ->
            val msg = ApiErrorParser.parseRaw(code, null)
            assertTrue("Fallback vacío para $code", msg.isNotBlank())
        }
    }
}
