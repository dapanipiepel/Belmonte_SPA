package com.example.proyectobelmonte1.data.remote

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Conserva la Idempotency-Key por intención lógica para reutilizar exactamente
 * la misma clave en reintentos tras fallos de red o respuestas 503 inciertas.
 */
class IdempotencyKeyStore(
    private val keyGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    private val keysByIntent = ConcurrentHashMap<String, String>()

    fun getOrCreate(intentKey: String): String {
        return keysByIntent.computeIfAbsent(intentKey) { keyGenerator() }
    }

    fun peek(intentKey: String): String? = keysByIntent[intentKey]

    fun clear(intentKey: String) {
        keysByIntent.remove(intentKey)
    }

    fun clearAll() {
        keysByIntent.clear()
    }
}
