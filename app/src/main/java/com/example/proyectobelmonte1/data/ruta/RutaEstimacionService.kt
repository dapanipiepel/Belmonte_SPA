package com.example.proyectobelmonte1.data.ruta

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.core.net.toUri
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Servicio encargado de rescatar automáticamente coordenadas, distancia vial (km),
 * duración estimada (minutos) y tarifa calculada (CLP) para un trayecto entre origen y destino.
 */
interface RutaEstimacionService {
    suspend fun resolverRuta(
        origenDireccion: String,
        origenComuna: String? = null,
        latOrigen: Double? = null,
        lngOrigen: Double? = null,
        destinoDireccion: String,
        destinoComuna: String? = null,
        latDestino: Double? = null,
        lngDestino: Double? = null,
        fechaHoraViaje: String? = null,
        fechaHoraTerminoEstimado: String? = null,
        tipoVehiculo: String? = null
    ): EstimacionRuta
}

/**
 * Implementación Android que combina:
 * 1) Coordenadas ya presentes en el traslado, o geocodificación con Android [Geocoder]
 *    y respaldo HTTPS Nominatim (OpenStreetMap).
 * 2) Cálculo de distancia y tiempo de conducción por ruta vial real vía OSRM público HTTPS
 *    (sin enviar JWT de Belmonte y sin requerir API key de pago).
 * 3) Respaldo determinista por Haversine + factor vial si no hay respuesta del servicio de rutas,
 *    y respaldo por horario/tramo si tampoco hay coordenadas disponibles (p. ej. offline).
 */
class DefaultRutaEstimacionService(
    context: Context,
    private val httpClient: OkHttpClient = crearClienteHttpExterno()
) : RutaEstimacionService {

    private val appContext = context.applicationContext
    private val geocodeCache = ConcurrentHashMap<String, Coordenadas>()
    private val routeCache = ConcurrentHashMap<String, EstimacionRuta>()

    override suspend fun resolverRuta(
        origenDireccion: String,
        origenComuna: String?,
        latOrigen: Double?,
        lngOrigen: Double?,
        destinoDireccion: String,
        destinoComuna: String?,
        latDestino: Double?,
        lngDestino: Double?,
        fechaHoraViaje: String?,
        fechaHoraTerminoEstimado: String?,
        tipoVehiculo: String?
    ): EstimacionRuta {
        val coordsOrigenInicial = construirCoordsSiValidas(latOrigen, lngOrigen)
        val coordsDestinoInicial = construirCoordsSiValidas(latDestino, lngDestino)

        val origenCoords = coordsOrigenInicial
            ?: geocodificarDireccion(origenDireccion, origenComuna)
        val destinoCoords = coordsDestinoInicial
            ?: geocodificarDireccion(destinoDireccion, destinoComuna)

        if (origenCoords != null && destinoCoords != null) {
            val claveRuta = construirClaveRuta(origenCoords, destinoCoords)
            routeCache[claveRuta]?.let { enCache ->
                return RutaTarifaCalculator.recalcularParaVehiculo(enCache, tipoVehiculo)
            }

            val rutaVial = consultarOsrmRutaVial(origenCoords, destinoCoords, tipoVehiculo)
            val estimacion = rutaVial ?: RutaTarifaCalculator.estimarRutaDesdeCoordenadas(
                origen = origenCoords,
                destino = destinoCoords,
                tipoVehiculo = tipoVehiculo
            )
            routeCache[claveRuta] = estimacion
            return estimacion
        }

        val mismaComuna = !origenComuna.isNullOrBlank() &&
            !destinoComuna.isNullOrBlank() &&
            origenComuna.trim().equals(destinoComuna.trim(), ignoreCase = true)

        return RutaTarifaCalculator.estimarRutaDesdeHorario(
            fechaHoraViaje = fechaHoraViaje,
            fechaHoraTerminoEstimado = fechaHoraTerminoEstimado,
            mismaComuna = mismaComuna,
            tipoVehiculo = tipoVehiculo
        ).copy(
            origenCoords = origenCoords,
            destinoCoords = destinoCoords
        )
    }

    private suspend fun geocodificarDireccion(
        direccion: String,
        comuna: String?
    ): Coordenadas? {
        val dirLimpia = direccion.trim()
        val comunaLimpia = comuna?.trim().orEmpty()
        if (dirLimpia.isBlank() && comunaLimpia.isBlank()) return null

        val consultas = buildList {
            if (dirLimpia.isNotBlank() && comunaLimpia.isNotBlank()) {
                add("$dirLimpia, $comunaLimpia, Chile")
            }
            if (dirLimpia.isNotBlank()) {
                add("$dirLimpia, Chile")
            }
            if (comunaLimpia.isNotBlank()) {
                add("$comunaLimpia, Chile")
            }
        }.distinct()

        for (consulta in consultas) {
            val clave = consulta.lowercase(Locale.ROOT)
            geocodeCache[clave]?.let { return it }

            val desdeAndroid = geocodificarConAndroidGeocoder(consulta)
            if (desdeAndroid != null) {
                geocodeCache[clave] = desdeAndroid
                return desdeAndroid
            }

            val desdeNominatim = geocodificarConNominatim(consulta)
            if (desdeNominatim != null) {
                geocodeCache[clave] = desdeNominatim
                return desdeNominatim
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private suspend fun geocodificarConAndroidGeocoder(consulta: String): Coordenadas? {
        if (!Geocoder.isPresent()) return null
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(appContext, Locale.forLanguageTag("es-CL"))
                val coords = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<Coordenadas?> { continuation ->
                        geocoder.getFromLocationName(
                            consulta,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    val first = addresses.firstOrNull()
                                    if (continuation.isActive) {
                                        continuation.resume(
                                            first?.let { construirCoordsSiValidas(it.latitude, it.longitude) }
                                        )
                                    }
                                }

                                override fun onError(errorMessage: String?) {
                                    if (continuation.isActive) continuation.resume(null)
                                }
                            }
                        )
                    }
                } else {
                    geocoder.getFromLocationName(consulta, 1)
                        ?.firstOrNull()
                        ?.let { construirCoordsSiValidas(it.latitude, it.longitude) }
                }
                coords
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun geocodificarConNominatim(consulta: String): Coordenadas? {
        return withContext(Dispatchers.IO) {
            try {
                val url = "https://nominatim.openstreetmap.org/search".toUri()
                    .buildUpon()
                    .appendQueryParameter("format", "json")
                    .appendQueryParameter("limit", "1")
                    .appendQueryParameter("countrycodes", "cl")
                    .appendQueryParameter("q", consulta)
                    .build()
                    .toString()

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT_EXTERNO)
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body.string().trim()
                    if (body.isBlank()) return@withContext null
                    val array = JsonParser.parseString(body).asJsonArray
                    if (array.isEmpty) return@withContext null
                    val first = array[0].asJsonObject
                    val lat = first.get("lat")?.asString?.toDoubleOrNull()
                    val lon = first.get("lon")?.asString?.toDoubleOrNull()
                    construirCoordsSiValidas(lat, lon)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun consultarOsrmRutaVial(
        origen: Coordenadas,
        destino: Coordenadas,
        tipoVehiculo: String?
    ): EstimacionRuta? {
        return withContext(Dispatchers.IO) {
            try {
                val coordsPath = String.format(
                    Locale.US,
                    "%.6f,%.6f;%.6f,%.6f",
                    origen.longitud,
                    origen.latitud,
                    destino.longitud,
                    destino.latitud
                )
                val url = "https://router.project-osrm.org/route/v1/driving/$coordsPath?overview=false"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT_EXTERNO)
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body.string().trim()
                    if (body.isBlank()) return@withContext null
                    val root = JsonParser.parseString(body).asJsonObject
                    if (root.get("code")?.asString != "Ok") return@withContext null
                    val routes = root.getAsJsonArray("routes") ?: return@withContext null
                    if (routes.isEmpty) return@withContext null
                    val route0 = routes[0].asJsonObject
                    val distanceMeters = route0.get("distance")?.asDouble ?: return@withContext null
                    val durationSeconds = route0.get("duration")?.asDouble ?: return@withContext null
                    if (distanceMeters < 0.0 || durationSeconds < 0.0) return@withContext null

                    RutaTarifaCalculator.construirDesdeRutaVial(
                        distanciaMetros = distanceMeters,
                        duracionSegundos = durationSeconds,
                        origenCoords = origen,
                        destinoCoords = destino,
                        tipoVehiculo = tipoVehiculo
                    )
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun construirCoordsSiValidas(lat: Double?, lng: Double?): Coordenadas? {
        if (lat == null || lng == null) return null
        return Coordenadas(lat, lng).takeIf { it.sonValidas }
    }

    private fun construirClaveRuta(origen: Coordenadas, destino: Coordenadas): String =
        String.format(
            Locale.US,
            "%.4f,%.4f->%.4f,%.4f",
            origen.latitud,
            origen.longitud,
            destino.latitud,
            destino.longitud
        )

    companion object {
        private const val USER_AGENT_EXTERNO = "BelmonteSPA-Android/1.0"

        /**
         * Cliente HTTP aislado para servicios geográficos externos (OSRM/Nominatim).
         * Nunca incluye AuthInterceptor ni envía el JWT de Belmonte a terceros.
         */
        fun crearClienteHttpExterno(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .writeTimeout(4, TimeUnit.SECONDS)
                .build()
    }
}
