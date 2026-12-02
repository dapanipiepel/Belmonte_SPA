package com.example.proyectobelmonte1.data.fcm

import android.content.Intent

/**
 * Representación normalizada de un mensaje push FCM emitido por el backend de Belmonte SPA.
 *
 * Contrato real del backend:
 * - `notification`: `title`, `body`
 * - `data`: `trasladoId`, `estado` (`ASIGNADO`, `EN_CURSO`, `FINALIZADO`, `CANCELADO`)
 */
data class ParsedFcmNotification(
    val trasladoId: Long?,
    val estado: String?,
    val titulo: String,
    val cuerpo: String,
    val messageId: String?,
    val recibidoEnEpochMillis: Long,
    val dedupeKey: String
) {
    val esEstadoNotificable: Boolean
        get() = estado != null && estado in FcmPayloadParser.ESTADOS_NOTIFICABLES
}

object FcmPayloadParser {

    val ESTADOS_NOTIFICABLES: Set<String> = setOf(
        "ASIGNADO",
        "EN_CURSO",
        "FINALIZADO",
        "CANCELADO"
    )

    const val EXTRA_TRASLADO_ID = "trasladoId"
    const val EXTRA_ESTADO = "estado"
    const val EXTRA_TITULO = "belmonte_titulo"
    const val EXTRA_CUERPO = "belmonte_cuerpo"
    const val EXTRA_MESSAGE_ID = "belmonte_message_id"

    fun normalizarEstado(raw: String?): String? {
        val limpio = raw?.trim()?.uppercase().orEmpty()
        return limpio.ifEmpty { null }
    }

    fun parsearTrasladoId(raw: String?): Long? {
        val parsed = raw?.trim()?.toLongOrNull() ?: return null
        return parsed.takeIf { it > 0L }
    }

    fun parse(
        notificationTitle: String?,
        notificationBody: String?,
        data: Map<String, String>,
        messageId: String? = null,
        sentTimeMillis: Long = System.currentTimeMillis()
    ): ParsedFcmNotification {
        val trasladoId = parsearTrasladoId(
            data["trasladoId"] ?: data["traslado_id"] ?: data["viajeId"]
        )
        val estado = normalizarEstado(data["estado"] ?: data["status"])
        val timestamp = if (sentTimeMillis > 0L) sentTimeMillis else System.currentTimeMillis()

        val titulo = notificationTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["title"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["titulo"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tituloPorDefecto(trasladoId, estado)

        val cuerpo = notificationBody?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["body"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["mensaje"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: cuerpoPorDefecto(trasladoId, estado)

        val cleanMessageId = messageId?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["google.message_id"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: data["messageId"]?.trim()?.takeIf { it.isNotEmpty() }

        val dedupeKey = construirDedupeKeyFcm(
            messageId = cleanMessageId,
            trasladoId = trasladoId,
            estado = estado,
            timestampMillis = timestamp
        )

        return ParsedFcmNotification(
            trasladoId = trasladoId,
            estado = estado,
            titulo = titulo,
            cuerpo = cuerpo,
            messageId = cleanMessageId,
            recibidoEnEpochMillis = timestamp,
            dedupeKey = dedupeKey
        )
    }

    fun parseDesdeMapaExtras(
        extras: Map<String, String?>,
        ahoraMillis: Long = System.currentTimeMillis()
    ): ParsedFcmNotification? {
        val cleanMap = extras.mapNotNull { (k, v) ->
            val value = v?.trim()
            if (value.isNullOrEmpty()) null else k to value
        }.toMap()

        val trasladoId = parsearTrasladoId(
            cleanMap[EXTRA_TRASLADO_ID] ?: cleanMap["traslado_id"] ?: cleanMap["viajeId"]
        )
        val estado = normalizarEstado(cleanMap[EXTRA_ESTADO] ?: cleanMap["status"])
        val messageId = cleanMap[EXTRA_MESSAGE_ID]
            ?: cleanMap["google.message_id"]
            ?: cleanMap["message_id"]

        if (trasladoId == null && estado == null && messageId == null) {
            return null
        }

        val titulo = cleanMap[EXTRA_TITULO]
            ?: cleanMap["gcm.notification.title"]
            ?: cleanMap["title"]
            ?: cleanMap["titulo"]

        val cuerpo = cleanMap[EXTRA_CUERPO]
            ?: cleanMap["gcm.notification.body"]
            ?: cleanMap["body"]
            ?: cleanMap["mensaje"]

        return parse(
            notificationTitle = titulo,
            notificationBody = cuerpo,
            data = cleanMap,
            messageId = messageId,
            sentTimeMillis = ahoraMillis
        )
    }

    fun parseDesdeIntent(
        intent: Intent?,
        ahoraMillis: Long = System.currentTimeMillis()
    ): ParsedFcmNotification? {
        val bundle = intent?.extras ?: return null
        val extrasMap = mutableMapOf<String, String?>()
        for (key in bundle.keySet()) {
            @Suppress("DEPRECATION")
            val rawVal = bundle.get(key)
            extrasMap[key] = rawVal?.toString()
        }
        return parseDesdeMapaExtras(extrasMap, ahoraMillis)
    }

    fun construirDedupeKeyFcm(
        messageId: String?,
        trasladoId: Long?,
        estado: String?,
        timestampMillis: Long
    ): String {
        if (!messageId.isNullOrBlank()) {
            return "fcm:${messageId.trim()}"
        }
        if (trasladoId != null && !estado.isNullOrBlank()) {
            val bucketMinuto = timestampMillis / 60_000L
            return "fcm:t:$trasladoId:$estado:$bucketMinuto"
        }
        return "fcm:gen:$timestampMillis"
    }

    fun construirDedupeKeyReconciliacion(
        trasladoId: Long,
        estado: String,
        historialId: Long? = null
    ): String {
        val estadoNorm = normalizarEstado(estado) ?: "ACTUALIZADO"
        return if (historialId != null && historialId > 0L) {
            "reconciliacion:$trasladoId:$estadoNorm:h$historialId"
        } else {
            "reconciliacion:$trasladoId:$estadoNorm"
        }
    }

    const val ESTADO_PAGO_APROBADO = "PAGO_APROBADO"
    const val ESTADO_PAGO_RECHAZADO = "PAGO_RECHAZADO"

    fun tituloPorDefecto(trasladoId: Long?, estado: String?): String {
        val prefijo = if (trasladoId != null) "Traslado #$trasladoId" else "Belmonte Traslados"
        return when (normalizarEstado(estado)) {
            "ASIGNADO" -> "$prefijo asignado"
            "EN_CURSO" -> "$prefijo en curso"
            "FINALIZADO" -> "$prefijo finalizado"
            "CANCELADO" -> "$prefijo cancelado"
            ESTADO_PAGO_APROBADO -> "Pago confirmado · $prefijo"
            ESTADO_PAGO_RECHAZADO -> "Pago rechazado · $prefijo"
            else -> prefijo
        }
    }

    fun etiquetaEstadoAviso(estado: String?): String? = when (normalizarEstado(estado)) {
        "PENDIENTE" -> "Pendiente"
        "ASIGNADO" -> "Asignado"
        "EN_CURSO" -> "En curso"
        "FINALIZADO" -> "Finalizado"
        "CANCELADO" -> "Cancelado"
        ESTADO_PAGO_APROBADO -> "Pago aprobado"
        ESTADO_PAGO_RECHAZADO -> "Pago rechazado"
        null -> null
        else -> normalizarEstado(estado)
    }

    fun cuerpoPorDefecto(
        trasladoId: Long?,
        estado: String?,
        motivo: String? = null,
        fechaHora: String? = null
    ): String {
        val base = when (normalizarEstado(estado)) {
            "ASIGNADO" -> if (trasladoId != null) {
                "El traslado #$trasladoId fue asignado."
            } else {
                "Tienes un traslado asignado."
            }
            "EN_CURSO" -> if (trasladoId != null) {
                "El traslado #$trasladoId se encuentra en curso."
            } else {
                "Un traslado ha pasado a estado en curso."
            }
            "FINALIZADO" -> if (trasladoId != null) {
                "El traslado #$trasladoId fue finalizado."
            } else {
                "Un traslado ha sido finalizado."
            }
            "CANCELADO" -> if (trasladoId != null) {
                "El traslado #$trasladoId fue cancelado."
            } else {
                "Un traslado ha sido cancelado."
            }
            ESTADO_PAGO_APROBADO -> if (trasladoId != null) {
                "El pago del traslado #$trasladoId fue confirmado."
            } else {
                "Se confirmó el pago de un traslado."
            }
            ESTADO_PAGO_RECHAZADO -> if (trasladoId != null) {
                "El pago del traslado #$trasladoId fue rechazado."
            } else {
                "Se rechazó el pago de un traslado."
            }
            else -> if (trasladoId != null) {
                "Actualización en el traslado #$trasladoId."
            } else {
                "Tienes una nueva notificación de Belmonte Traslados."
            }
        }
        val detalles = buildList {
            motivo?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Motivo: $it") }
            fechaHora?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Fecha: $it") }
        }
        return if (detalles.isEmpty()) base else "$base ${detalles.joinToString(" · ")}"
    }
}
