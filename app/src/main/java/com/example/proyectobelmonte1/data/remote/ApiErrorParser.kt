package com.example.proyectobelmonte1.data.remote

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import retrofit2.Response

/**
 * Parser resiliente para los distintos formatos de error devueltos por gateway,
 * usuarios-service ({"error": "..."}), vehiculos-service (texto plano / Spring default)
 * y viajes-service ({"error": "..."} / Spring default).
 */
object ApiErrorParser {

    private val genericHttpReasons = setOf(
        "bad request",
        "unauthorized",
        "forbidden",
        "not found",
        "conflict",
        "too many requests",
        "internal server error",
        "bad gateway",
        "service unavailable",
        "gateway timeout"
    )

    fun parse(response: Response<*>): String {
        val raw = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        return parseRaw(response.code(), raw)
    }

    fun parseJsonElement(code: Int, element: JsonElement?): String {
        if (element == null || element.isJsonNull) {
            return fallbackMessage(code)
        }
        return parseRaw(code, element.toString())
    }

    fun parseRaw(code: Int, rawBody: String?): String {
        val trimmed = rawBody?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            val fromJson = extractFromJson(trimmed)
            if (!fromJson.isNullOrBlank()) {
                return fromJson
            }
            if (!trimmed.startsWith("<") && !trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                return trimmed.take(300)
            }
        }
        return fallbackMessage(code)
    }

    private fun extractFromJson(raw: String): String? {
        return try {
            val parsed = JsonParser.parseString(raw)
            if (parsed.isJsonPrimitive && parsed.asJsonPrimitive.isString) {
                return parsed.asString.trim().takeIf { it.isNotEmpty() }
            }
            if (!parsed.isJsonObject) return null
            val obj = parsed.asJsonObject

            val candidates = listOf("mensaje", "message", "detail", "error")
                .mapNotNull { key ->
                    val el = obj.get(key)
                    if (el != null && el.isJsonPrimitive && el.asJsonPrimitive.isString) {
                        el.asString.trim().takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                }

            val specific = candidates.firstOrNull { it.lowercase() !in genericHttpReasons }
            specific ?: candidates.firstOrNull()?.takeIf { it.lowercase() !in genericHttpReasons }
        } catch (_: Exception) {
            null
        }
    }

    fun fallbackMessage(code: Int): String = when (code) {
        400 -> "Datos inválidos en la solicitud."
        401 -> "Sesión inválida o expirada. Inicia sesión nuevamente."
        403 -> "No tienes permisos para realizar esta acción."
        404 -> "El recurso solicitado no fue encontrado."
        409 -> "Conflicto de negocio o clave de idempotencia incompatible."
        429 -> "Demasiadas solicitudes. Espera un momento e inténtalo de nuevo."
        503 -> "Servicio temporalmente no disponible o resultado incierto."
        in 500..599 -> "Error interno del servidor ($code)."
        else -> "Error en la solicitud (HTTP $code)."
    }
}
