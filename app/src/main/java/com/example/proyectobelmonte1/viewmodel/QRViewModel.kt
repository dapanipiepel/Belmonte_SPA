package com.example.proyectobelmonte1.viewmodel

import android.app.Application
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
}
