package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.aViaje
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.model.Viaje
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ConductorUiState(
    val nombre: String = "",
    val rut: String = "",
    val patente: String = "",
    val vehiculo: String = "",
    val telefono: String = "",
    val valoracion: String = "4.9 ★"
)

object ConductorRepository {
    private val perfiles = mapOf(
        "ana" to ConductorUiState(
            nombre = "Ana Torres",
            rut = "17.456.789-1",
            patente = "EFGH-34",
            vehiculo = "Hyundai Staria 2023",
            telefono = "+56 9 8765 4321"
        ),
        "carlos.soto" to ConductorUiState(
            nombre = "Carlos Soto",
            rut = "15.890.123-4",
            patente = "ABCD-12",
            vehiculo = "Toyota Corolla",
            telefono = "+56 9 1234 5678"
        )
    )

    fun obtenerPerfil(identificador: String): ConductorUiState {
        val key = identificador.lowercase()
        return when {
            key.contains("ana") -> perfiles["ana"]!!
            else -> perfiles["carlos.soto"]!!
        }
    }
}

typealias QrViewModel = QRViewModel

class QRViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager.getInstance(application)
    private val viajeRepository: ViajeRepository

    var viajeActual by mutableStateOf<Viaje?>(null)
        private set

    var qrBitmap by mutableStateOf<Bitmap?>(null)
        private set

    var cargando by mutableStateOf(false)
        private set

    var esOffline by mutableStateOf(false)
        private set

    var mensajeVerificacion by mutableStateOf("")
        private set

    var errorCarga by mutableStateOf("")
        private set

    var seccionEvaluaciones by mutableStateOf("")
        private set

    private var ownerUserIdActivo: Long = 0L

    private val _scannedConductor = MutableStateFlow<ConductorUiState?>(null)
    val scannedConductor: StateFlow<ConductorUiState?> = _scannedConductor.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        val viajeDao = AppDatabase.getDatabase(application).viajeDao()
        val apiService = try { RetrofitClient.apiService } catch (e: Exception) { null }
        viajeRepository = ViajeRepository(
            viajeDao = viajeDao,
            apiService = apiService,
            ownerUserIdProvider = { sessionManager.getCurrentSession()?.idUsuario ?: 0L }
        )
    }

    fun cargarViajeParaQR(viajeId: Long) {
        viewModelScope.launch {
            cargando = true
            errorCarga = ""
            qrBitmap = null

            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            if (ownerUserIdActivo != 0L && ownerId > 0L && ownerUserIdActivo != ownerId) {
                viajeActual = null
                qrBitmap = null
            }
            if (ownerId > 0L) {
                ownerUserIdActivo = ownerId
            }

            if (ownerId <= 0L) {
                viajeActual = null
                esOffline = false
                mensajeVerificacion = ""
                errorCarga = "Debes tener una sesión activa para visualizar el código QR."
                seccionEvaluaciones = ""
                cargando = false
                return@launch
            }

            var viaje = viajeRepository.obtenerViajeLocalPorId(viajeId, ownerId)
            viajeActual = viaje

            when (val res = viajeRepository.obtenerTrasladoPorId(viajeId, ownerId)) {
                is Resultado.Exito -> {
                    viaje = res.datos.aViaje(ownerId)
                    viajeActual = viaje
                    esOffline = false
                    mensajeVerificacion = "Traslado verificado con el servidor"
                    errorCarga = ""
                    seccionEvaluaciones = "Sin evaluaciones registradas"
                }
                is Resultado.ErrorRed -> {
                    esOffline = true
                    if (viaje != null) {
                        mensajeVerificacion = "Modo offline: datos obtenidos desde caché local sin verificación en línea."
                        errorCarga = ""
                    } else {
                        mensajeVerificacion = ""
                        errorCarga = res.mensaje
                    }
                    seccionEvaluaciones = "Sin evaluaciones disponibles offline"
                }
                is Resultado.ErrorNegocio -> {
                    if (res.codigo == 404) {
                        viaje = null
                        viajeActual = null
                    }
                    esOffline = false
                    if (viaje != null) {
                        mensajeVerificacion = "Mostrando datos locales; no se pudo verificar en línea."
                        errorCarga = if (res.sesionExpirada) "" else res.mensaje
                    } else {
                        mensajeVerificacion = ""
                        errorCarga = if (res.sesionExpirada) {
                            ""
                        } else {
                            res.mensaje.ifBlank { "No se encontró el traslado para generar el código QR." }
                        }
                    }
                    seccionEvaluaciones = "Sin evaluaciones disponibles"
                }
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    esOffline = viaje != null
                    mensajeVerificacion = if (viaje != null) {
                        "Verificación pendiente con el servidor."
                    } else {
                        ""
                    }
                    errorCarga = if (viaje == null) "No se pudo verificar el traslado." else ""
                    seccionEvaluaciones = "Sin evaluaciones disponibles"
                }
            }

            viaje?.let { v ->
                generarCodigoQR("BELMONTE-TRSLD-${v.id}-${v.pasajero}")
            }
            cargando = false
        }
    }

    private fun generarCodigoQR(contenido: String) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val writer = QRCodeWriter()
                val bitMatrix = writer.encode(contenido, BarcodeFormat.QR_CODE, 512, 512)
                val width = bitMatrix.width
                val height = bitMatrix.height
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                for (x in 0 until width) {
                    for (y in 0 until height) {
                        bmp.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                    }
                }
                withContext(Dispatchers.Main) {
                    qrBitmap = bmp
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    qrBitmap = null
                }
            }
        }
    }

    fun iniciarEscaneo(context: Context) {
        _errorMessage.value = null
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        val scanner = GmsBarcodeScanning.getClient(context, options)

        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val rawValue = barcode.rawValue
                if (!rawValue.isNullOrEmpty()) {
                    procesarCodigoQR(rawValue)
                } else {
                    _errorMessage.value = "No se pudo leer el contenido del código QR."
                }
            }
            .addOnCanceledListener {
                _errorMessage.value = "Escaneo cancelado por el usuario."
            }
            .addOnFailureListener { e ->
                _errorMessage.value = "Error al escanear: ${e.localizedMessage}"
            }
    }

    private fun procesarCodigoQR(data: String) {
        try {
            if (data.trim().startsWith("{")) {
                val json = JSONObject(data)
                _scannedConductor.value = ConductorUiState(
                    nombre = json.optString("nombre", "Conductor Belmonte"),
                    rut = json.optString("rut", "12.345.678-K"),
                    patente = json.optString("patente", "ABCD-12"),
                    vehiculo = json.optString("vehiculo", "Toyota Corolla"),
                    telefono = json.optString("telefono", "+56 9 1234 5678")
                )
            } else {
                _scannedConductor.value = ConductorRepository.obtenerPerfil(data.trim())
            }
        } catch (e: Exception) {
            _errorMessage.value = "El código QR escaneado no tiene un formato válido."
        }
    }

    fun limpiarEscaneo() {
        _scannedConductor.value = null
        _errorMessage.value = null
    }
}
