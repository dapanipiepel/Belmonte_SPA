package com.example.proyectobelmonte1.data.ruta

import com.example.proyectobelmonte1.view.components.FormHelpers
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class FuenteEstimacionRuta(
    val codigo: String,
    val etiqueta: String
) {
    SERVIDOR("SERVIDOR", "Tarifa oficial del sistema"),
    RUTA_VIAL("RUTA_VIAL", "Ruta vial automática"),
    COORDENADAS_ESTIMADAS("COORDENADAS_ESTIMADAS", "Estimación automática por coordenadas"),
    HORARIO_ESTIMADO("HORARIO_ESTIMADO", "Estimación automática por tramo y horario");

    companion object {
        fun desdeCodigo(codigo: String?): FuenteEstimacionRuta? {
            val norm = codigo?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.codigo == norm }
        }
    }
}

data class Coordenadas(
    val latitud: Double,
    val longitud: Double
) {
    val sonValidas: Boolean
        get() = latitud in -90.0..90.0 &&
            longitud in -180.0..180.0 &&
            !(latitud == 0.0 && longitud == 0.0)
}

data class EstimacionRuta(
    val distanciaKm: Double,
    val duracionMinutos: Int,
    val montoCalculado: BigDecimal,
    val fuente: FuenteEstimacionRuta,
    val origenCoords: Coordenadas? = null,
    val destinoCoords: Coordenadas? = null,
    val tipoVehiculoCodigo: String? = null
)

/**
 * Motor determinista de cálculo de distancia, tiempo estimado y tarifa del traslado (CLP).
 *
 * Prioridad de origen de datos:
 * 1) Valores autoritativos devueltos por `viajes-service` (si existen).
 * 2) Ruta vial real (OSRM driving route) entre coordenadas de origen y destino.
 * 3) Estimación geodésica (Haversine × factor vial) cuando no hay acceso al servicio de rutas.
 * 4) Estimación por ventana horaria/tramo cuando aún no existen coordenadas resueltas.
 *
 * Nunca permite que el usuario escriba un monto arbitrario a mano.
 */
object RutaTarifaCalculator {

    private const val RADIO_TIERRA_KM = 6371.0
    private const val FACTOR_VIAL_URBANO = 1.28
    private const val VELOCIDAD_URBANA_KMH = 32.0
    private const val VELOCIDAD_INTERURBANA_KMH = 65.0
    private const val UMBRAL_INTERURBANO_KM = 25.0
    private const val BUFFER_RECOGIDA_MINUTOS = 5
    private const val DISTANCIA_MINIMA_KM = 1.0
    private const val DURACION_MINIMA_MINUTOS = 5

    // Estructura tarifaria ejecutiva Belmonte SPA (CLP)
    val TARIFA_BASE_CLP: BigDecimal = BigDecimal("5000")
    val TARIFA_POR_KM_CLP: BigDecimal = BigDecimal("950")
    val TARIFA_POR_MINUTO_CLP: BigDecimal = BigDecimal("180")
    val TARIFA_MINIMA_CLP: BigDecimal = BigDecimal("8000")
    private val REDONDEO_CLP: BigDecimal = BigDecimal("100")

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun factorTipoVehiculo(tipoVehiculo: String?): BigDecimal {
        val raw = tipoVehiculo?.trim().orEmpty()
        val norm = if (raw.isEmpty()) {
            ""
        } else {
            DIACRITICS_REGEX.replace(Normalizer.normalize(raw, Normalizer.Form.NFD), "")
                .uppercase(Locale.ROOT)
        }
        return when {
            norm.contains("MINIBUS") || norm.contains("MINI BUS") || norm.contains("BUS") ->
                BigDecimal("1.45")
            norm.contains("VAN") || norm.contains("SPRINTER") || norm.contains("HIACE") ->
                BigDecimal("1.25")
            norm.contains("SUV") || norm.contains("4X4") ->
                BigDecimal("1.15")
            else -> BigDecimal.ONE
        }
    }

    fun calcularDistanciaHaversineKm(
        latOrigen: Double,
        lngOrigen: Double,
        latDestino: Double,
        lngDestino: Double
    ): Double {
        val dLat = Math.toRadians(latDestino - latOrigen)
        val dLng = Math.toRadians(lngDestino - lngOrigen)
        val lat1Rad = Math.toRadians(latOrigen)
        val lat2Rad = Math.toRadians(latDestino)

        val a = sin(dLat / 2.0).pow(2) +
            cos(lat1Rad) * cos(lat2Rad) * sin(dLng / 2.0).pow(2)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return RADIO_TIERRA_KM * c
    }

    fun redondearDistanciaKm(km: Double): Double {
        val acotada = km.coerceAtLeast(DISTANCIA_MINIMA_KM)
        return BigDecimal.valueOf(acotada)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun calcularMontoClp(
        distanciaKm: Double,
        duracionMinutos: Int,
        tipoVehiculo: String? = null
    ): BigDecimal {
        val km = BigDecimal.valueOf(distanciaKm.coerceAtLeast(0.0))
        val mins = BigDecimal.valueOf(duracionMinutos.coerceAtLeast(1).toLong())
        val factor = factorTipoVehiculo(tipoVehiculo)

        val subtotal = TARIFA_BASE_CLP
            .add(km.multiply(TARIFA_POR_KM_CLP))
            .add(mins.multiply(TARIFA_POR_MINUTO_CLP))
            .multiply(factor)

        val redondeado = subtotal
            .divide(REDONDEO_CLP, 0, RoundingMode.HALF_UP)
            .multiply(REDONDEO_CLP)

        return if (redondeado < TARIFA_MINIMA_CLP) {
            TARIFA_MINIMA_CLP
        } else {
            redondeado.setScale(0, RoundingMode.HALF_UP)
        }
    }

    fun construirDesdeRutaVial(
        distanciaMetros: Double,
        duracionSegundos: Double,
        origenCoords: Coordenadas,
        destinoCoords: Coordenadas,
        tipoVehiculo: String? = null
    ): EstimacionRuta {
        val km = redondearDistanciaKm(distanciaMetros / 1000.0)
        val minutos = max(DURACION_MINIMA_MINUTOS, (duracionSegundos / 60.0).roundToInt())
        val monto = calcularMontoClp(km, minutos, tipoVehiculo)
        return EstimacionRuta(
            distanciaKm = km,
            duracionMinutos = minutos,
            montoCalculado = monto,
            fuente = FuenteEstimacionRuta.RUTA_VIAL,
            origenCoords = origenCoords,
            destinoCoords = destinoCoords,
            tipoVehiculoCodigo = tipoVehiculo
        )
    }

    fun estimarRutaDesdeCoordenadas(
        origen: Coordenadas,
        destino: Coordenadas,
        tipoVehiculo: String? = null
    ): EstimacionRuta {
        val lineaRectaKm = calcularDistanciaHaversineKm(
            latOrigen = origen.latitud,
            lngOrigen = origen.longitud,
            latDestino = destino.latitud,
            lngDestino = destino.longitud
        )
        val kmEstimados = redondearDistanciaKm(lineaRectaKm * FACTOR_VIAL_URBANO)
        val velocidadKmh = if (kmEstimados > UMBRAL_INTERURBANO_KM) {
            VELOCIDAD_INTERURBANA_KMH
        } else {
            VELOCIDAD_URBANA_KMH
        }
        val minutosEstimados = max(
            DURACION_MINIMA_MINUTOS,
            ((kmEstimados / velocidadKmh) * 60.0).roundToInt() + BUFFER_RECOGIDA_MINUTOS
        )
        val monto = calcularMontoClp(kmEstimados, minutosEstimados, tipoVehiculo)
        return EstimacionRuta(
            distanciaKm = kmEstimados,
            duracionMinutos = minutosEstimados,
            montoCalculado = monto,
            fuente = FuenteEstimacionRuta.COORDENADAS_ESTIMADAS,
            origenCoords = origen,
            destinoCoords = destino,
            tipoVehiculoCodigo = tipoVehiculo
        )
    }

    fun estimarRutaDesdeHorario(
        fechaHoraViaje: String?,
        fechaHoraTerminoEstimado: String?,
        mismaComuna: Boolean = false,
        tipoVehiculo: String? = null
    ): EstimacionRuta {
        val fallbackMin = if (mismaComuna) 15L else 30L
        val duracionMin = FormHelpers.calcularDuracionMinutos(
            inicioIso = fechaHoraViaje,
            terminoIso = fechaHoraTerminoEstimado,
            fallback = fallbackMin
        ).toInt().coerceIn(DURACION_MINIMA_MINUTOS, 480)
        // Velocidad urbana media conservadora: ~21 km/h misma comuna (0.35 km/min), ~33 km/h entre comunas (0.55 km/min)
        val kmPorMinuto = if (mismaComuna) 0.35 else 0.55
        val kmEstimados = redondearDistanciaKm((duracionMin * kmPorMinuto).coerceAtLeast(2.0))
        val monto = calcularMontoClp(kmEstimados, duracionMin, tipoVehiculo)
        return EstimacionRuta(
            distanciaKm = kmEstimados,
            duracionMinutos = duracionMin,
            montoCalculado = monto,
            fuente = FuenteEstimacionRuta.HORARIO_ESTIMADO,
            tipoVehiculoCodigo = tipoVehiculo
        )
    }

    fun recalcularParaVehiculo(
        estimacion: EstimacionRuta,
        tipoVehiculo: String?
    ): EstimacionRuta {
        if (estimacion.fuente == FuenteEstimacionRuta.SERVIDOR) {
            return estimacion
        }
        return estimacion.copy(
            montoCalculado = calcularMontoClp(
                distanciaKm = estimacion.distanciaKm,
                duracionMinutos = estimacion.duracionMinutos,
                tipoVehiculo = tipoVehiculo
            ),
            tipoVehiculoCodigo = tipoVehiculo
        )
    }

    fun formatearDistanciaKm(km: Double?): String {
        if (km == null || km <= 0.0) return "-"
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("es-CL")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val formatter = DecimalFormat("#,##0.0", symbols)
        return "${formatter.format(km)} km"
    }

    fun formatearDuracionMinutos(minutos: Int?): String {
        if (minutos == null || minutos <= 0) return "-"
        val horas = minutos / 60
        val resto = minutos % 60
        return when {
            horas <= 0 -> "$minutos min"
            resto == 0 -> "${horas} h"
            else -> "${horas} h $resto min"
        }
    }

    fun etiquetaFuente(codigo: String?): String {
        return FuenteEstimacionRuta.desdeCodigo(codigo)?.etiqueta
            ?: "Tarifa calculada por el sistema"
    }
}
