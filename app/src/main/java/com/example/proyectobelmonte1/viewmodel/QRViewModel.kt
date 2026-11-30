package com.example.proyectobelmonte1.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.ViajeQrRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.aViaje
import com.example.proyectobelmonte1.data.qr.ResultadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.qr.SecureQrJwksCacheStore
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.QrJwksCacheSnapshot
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.example.proyectobelmonte1.di.AppContainer
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.model.Viaje
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QRViewModel(
    application: Application,
    container: AppContainer = AppContainerProvider.get(application)
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        container = AppContainerProvider.get(application)
    )

    private val sessionManager = container.sessionManager
    private val viajeRepository: ViajeRepository = container.viajeRepository
    private val viajeQrRepository: ViajeQrRepository = container.viajeQrRepository
        ?: ViajeQrRepository(
            apiService = runCatching { RetrofitClient.apiService }.getOrNull(),
            jwksCacheStore = SecureQrJwksCacheStore(application.applicationContext)
        )

    var viajeActual by mutableStateOf<Viaje?>(null)
        private set

    var qrEmitido by mutableStateOf<EmitirQrResponse?>(null)
        private set

    var qrBitmap by mutableStateOf<Bitmap?>(null)
        private set

    var cargando by mutableStateOf(false)
        private set

    var cargandoEmisionQr by mutableStateOf(false)
        private set

    var esOffline by mutableStateOf(false)
        private set

    var mensajeVerificacion by mutableStateOf("")
        private set

    var errorCarga by mutableStateOf("")
        private set

    var errorEmisionQr by mutableStateOf("")
        private set

    var codigoErrorEmisionQr by mutableStateOf<Int?>(null)
        private set

    // Estado de caché JWKS (claves públicas ES256)
    var clavesJwksDisponibles by mutableIntStateOf(0)
        private set

    var kidsDisponibles by mutableStateOf<List<String>>(emptyList())
        private set

    var actualizandoClaves by mutableStateOf(false)
        private set

    var mensajeClavesJwks by mutableStateOf("")
        private set

    // Estado del escáner y verificación (offline ES256 + online servidor)
    var tokenEscaneado by mutableStateOf("")
        private set

    var verificandoLocal by mutableStateOf(false)
        private set

    var resultadoLocal by mutableStateOf<ResultadoVerificacionQrLocal?>(null)
        private set

    var verificandoOnline by mutableStateOf(false)
        private set

    var resultadoOnline by mutableStateOf<VerificarQrResponse?>(null)
        private set

    var errorVerificacionOnline by mutableStateOf("")
        private set

    var errorEscaneo by mutableStateOf("")
        private set

    private var ownerUserIdActivo: Long = 0L

    fun cargarViajeParaQR(viajeId: Long) {
        viewModelScope.launch {
            cargando = true
            errorCarga = ""
            errorEmisionQr = ""
            codigoErrorEmisionQr = null
            qrEmitido = null
            qrBitmap = null

            val session = sessionManager.esperarInicializacion()
            val ownerId = session?.idUsuario ?: 0L
            if (ownerUserIdActivo != 0L && ownerId > 0L && ownerUserIdActivo != ownerId) {
                viajeActual = null
                qrEmitido = null
                qrBitmap = null
                limpiarVerificacion()
            }
            if (ownerId > 0L) {
                ownerUserIdActivo = ownerId
            }

            if (ownerId <= 0L) {
                viajeActual = null
                esOffline = false
                mensajeVerificacion = ""
                errorCarga = "Debes tener una sesión activa para visualizar el código QR."
                cargando = false
                return@launch
            }

            // Cargar snapshot JWKS actual y refrescar en línea si corresponde
            sincronizarEstadoCacheJwks(viajeQrRepository.obtenerClavesEnCache())

            var viaje = viajeRepository.obtenerViajeLocalPorId(viajeId, ownerId)
            viajeActual = viaje

            when (val res = viajeRepository.obtenerTrasladoPorId(viajeId, ownerId)) {
                is Resultado.Exito -> {
                    viaje = res.datos.aViaje(ownerId)
                    viajeActual = viaje
                    esOffline = false
                    mensajeVerificacion = "Traslado sincronizado con el servidor."
                    errorCarga = ""
                }
                is Resultado.ErrorRed -> {
                    esOffline = true
                    if (viaje != null) {
                        mensajeVerificacion = "Modo offline: traslado desde caché local. Puedes verificar códigos QR offline con las claves JWKS almacenadas."
                        errorCarga = ""
                    } else {
                        mensajeVerificacion = ""
                        errorCarga = res.mensaje
                    }
                }
                is Resultado.ErrorNegocio -> {
                    if (res.codigo == 404) {
                        viaje = null
                        viajeActual = null
                    }
                    esOffline = false
                    if (viaje != null) {
                        mensajeVerificacion = "Mostrando datos locales; no se pudo consultar el traslado en línea."
                        errorCarga = if (res.sesionExpirada) "" else res.mensaje
                    } else {
                        mensajeVerificacion = ""
                        errorCarga = if (res.sesionExpirada) {
                            ""
                        } else {
                            res.mensaje.ifBlank { "No se encontró el traslado para generar el código QR." }
                        }
                    }
                }
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    esOffline = viaje != null
                    mensajeVerificacion = if (viaje != null) {
                        "Verificación pendiente con el servidor."
                    } else {
                        ""
                    }
                    errorCarga = if (viaje == null) "No se pudo verificar el traslado." else ""
                }
            }

            // Intentar precargar / refrescar JWKS para asegurar verificación offline posterior
            when (val jwksRes = viajeQrRepository.refrescarClavesPublicas(forzar = false)) {
                is Resultado.Exito -> {
                    sincronizarEstadoCacheJwks(jwksRes.datos)
                }
                is Resultado.ErrorRed, is Resultado.ErrorNegocio,
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    sincronizarEstadoCacheJwks(viajeQrRepository.obtenerClavesEnCache())
                }
            }

            // Emitir QR firmado (POST /api/traslados/{id}/qr) si existe el traslado o no dio 404
            if (viaje != null) {
                emitirQrInterno(viajeId)
            }

            cargando = false
        }
    }

    fun renovarQr(viajeId: Long) {
        if (viajeId <= 0L) return
        viewModelScope.launch {
            cargandoEmisionQr = true
            errorEmisionQr = ""
            codigoErrorEmisionQr = null
            emitirQrInterno(viajeId)
            when (val jwksRes = viajeQrRepository.refrescarClavesPublicas(forzar = false)) {
                is Resultado.Exito -> sincronizarEstadoCacheJwks(jwksRes.datos)
                else -> sincronizarEstadoCacheJwks(viajeQrRepository.obtenerClavesEnCache())
            }
            cargandoEmisionQr = false
        }
    }

    fun actualizarClavesJwks(forzar: Boolean = true) {
        viewModelScope.launch {
            actualizandoClaves = true
            mensajeClavesJwks = ""
            when (val res = viajeQrRepository.refrescarClavesPublicas(forzar = forzar)) {
                is Resultado.Exito -> {
                    esOffline = false
                    sincronizarEstadoCacheJwks(res.datos)
                    mensajeClavesJwks = "Claves JWKS actualizadas (${res.datos.keys.size} clave(s) en caché segura)."
                }
                is Resultado.ErrorRed -> {
                    esOffline = true
                    val cache = viajeQrRepository.obtenerClavesEnCache()
                    sincronizarEstadoCacheJwks(cache)
                    mensajeClavesJwks = if (cache != null && cache.keys.isNotEmpty()) {
                        "Sin conexión: conservando ${cache.keys.size} clave(s) JWKS en caché local."
                    } else {
                        res.mensaje
                    }
                }
                is Resultado.ErrorNegocio -> {
                    mensajeClavesJwks = res.mensaje
                }
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    mensajeClavesJwks = "No se pudo actualizar la caché de claves JWKS."
                }
            }
            actualizandoClaves = false
        }
    }

    fun iniciarEscaneo(context: Context, trasladoIdEsperado: Long) {
        errorEscaneo = ""
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val rawValue = barcode.rawValue?.trim().orEmpty()
                if (rawValue.isNotEmpty()) {
                    tokenEscaneado = rawValue
                    verificarTokenEscaneado(
                        qrToken = rawValue,
                        trasladoIdEsperado = trasladoIdEsperado,
                        confirmarOnlineSiDisponible = true
                    )
                } else {
                    errorEscaneo = "No se pudo leer el contenido del código QR."
                }
            }
            .addOnCanceledListener {
                errorEscaneo = "Escaneo cancelado por el usuario."
            }
            .addOnFailureListener { e ->
                errorEscaneo = "Error al escanear: ${e.localizedMessage ?: "escáner no disponible"}"
            }
    }

    fun actualizarTokenManual(nuevoToken: String) {
        tokenEscaneado = nuevoToken
        errorEscaneo = ""
    }

    fun usarQrEmitidoParaVerificacion() {
        val emitido = qrEmitido?.qrToken ?: return
        tokenEscaneado = emitido
        errorEscaneo = ""
        resultadoLocal = null
        resultadoOnline = null
        errorVerificacionOnline = ""
    }

    fun verificarTokenOffline(
        qrToken: String = tokenEscaneado,
        trasladoIdEsperado: Long? = viajeActual?.id
    ) {
        verificarTokenEscaneado(
            qrToken = qrToken,
            trasladoIdEsperado = trasladoIdEsperado,
            confirmarOnlineSiDisponible = false
        )
    }

    fun confirmarTokenOnline(
        trasladoId: Long,
        qrToken: String = tokenEscaneado
    ) {
        viewModelScope.launch {
            verificandoOnline = true
            errorVerificacionOnline = ""
            when (val res = viajeQrRepository.verificarQrOnline(trasladoId, qrToken)) {
                is Resultado.Exito -> {
                    esOffline = false
                    resultadoOnline = res.datos
                    errorVerificacionOnline = ""
                }
                is Resultado.ErrorRed -> {
                    esOffline = true
                    resultadoOnline = null
                    errorVerificacionOnline = res.mensaje
                }
                is Resultado.ErrorNegocio -> {
                    resultadoOnline = null
                    errorVerificacionOnline = if (res.sesionExpirada) "" else res.mensaje
                }
                is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                    resultadoOnline = null
                    errorVerificacionOnline = "No se pudo confirmar el código QR con el servidor."
                }
            }
            verificandoOnline = false
        }
    }

    fun limpiarVerificacion() {
        tokenEscaneado = ""
        resultadoLocal = null
        resultadoOnline = null
        errorVerificacionOnline = ""
        errorEscaneo = ""
    }

    private fun verificarTokenEscaneado(
        qrToken: String,
        trasladoIdEsperado: Long?,
        confirmarOnlineSiDisponible: Boolean
    ) {
        viewModelScope.launch {
            verificandoLocal = true
            errorEscaneo = ""
            errorVerificacionOnline = ""
            if (confirmarOnlineSiDisponible) {
                resultadoOnline = null
            }

            val expectedTraslado = trasladoIdEsperado?.takeIf { it > 0L } ?: viajeActual?.id
            val expectedConductor = viajeActual?.conductorId

            val localRes = viajeQrRepository.verificarQrLocal(
                qrToken = qrToken,
                expectedTrasladoId = expectedTraslado,
                expectedConductorId = expectedConductor,
                permitirRefrescoRed = true
            )
            resultadoLocal = localRes
            sincronizarEstadoCacheJwks(viajeQrRepository.obtenerClavesEnCache())
            verificandoLocal = false

            if (confirmarOnlineSiDisponible && expectedTraslado != null && expectedTraslado > 0L) {
                verificandoOnline = true
                when (val onlineRes = viajeQrRepository.verificarQrOnline(expectedTraslado, qrToken)) {
                    is Resultado.Exito -> {
                        esOffline = false
                        resultadoOnline = onlineRes.datos
                        errorVerificacionOnline = ""
                    }
                    is Resultado.ErrorRed -> {
                        esOffline = true
                        resultadoOnline = null
                        errorVerificacionOnline = "Sin conexión: se mantiene el resultado de verificación local offline."
                    }
                    is Resultado.ErrorNegocio -> {
                        resultadoOnline = null
                        errorVerificacionOnline = if (onlineRes.sesionExpirada) "" else onlineRes.mensaje
                    }
                    is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                        resultadoOnline = null
                        errorVerificacionOnline = "No se pudo confirmar el QR en línea."
                    }
                }
                verificandoOnline = false
            }
        }
    }

    private suspend fun emitirQrInterno(viajeId: Long) {
        when (val res = viajeQrRepository.emitirQr(viajeId)) {
            is Resultado.Exito -> {
                esOffline = false
                qrEmitido = res.datos
                errorEmisionQr = ""
                codigoErrorEmisionQr = null
                mensajeVerificacion = "QR firmado (ES256) vigente emitido por el servidor."
                generarCodigoQR(res.datos.qrToken)
            }
            is Resultado.ErrorNegocio -> {
                qrEmitido = null
                qrBitmap = null
                codigoErrorEmisionQr = res.codigo
                errorEmisionQr = if (res.sesionExpirada) "" else res.mensaje
                if (!res.sesionExpirada && errorCarga.isBlank()) {
                    errorCarga = res.mensaje
                }
                mensajeVerificacion = when (res.codigo) {
                    409 -> "QR no disponible para el estado actual del traslado."
                    403 -> "Sin permisos para emitir el QR de este traslado."
                    404 -> "Traslado no encontrado en el servidor."
                    else -> "No se pudo emitir el QR firmado."
                }
            }
            is Resultado.ErrorRed -> {
                esOffline = true
                qrEmitido = null
                qrBitmap = null
                codigoErrorEmisionQr = null
                errorEmisionQr = res.mensaje
                mensajeVerificacion = "Sin conexión para emitir un QR nuevo. La verificación local offline sigue disponible."
            }
            is Resultado.OperacionPendiente, is Resultado.ResultadoIncierto -> {
                qrEmitido = null
                qrBitmap = null
                errorEmisionQr = "No se pudo emitir el código QR firmado."
            }
        }
    }

    private fun sincronizarEstadoCacheJwks(snapshot: QrJwksCacheSnapshot?) {
        val keys = snapshot?.keys.orEmpty()
        clavesJwksDisponibles = keys.size
        kidsDisponibles = keys.mapNotNull { it.kid?.takeIf { k -> k.isNotBlank() } }
    }

    private suspend fun generarCodigoQR(contenido: String) {
        val bmp = withContext(Dispatchers.Default) {
            try {
                val writer = QRCodeWriter()
                val bitMatrix = writer.encode(contenido, BarcodeFormat.QR_CODE, 512, 512)
                val width = bitMatrix.width
                val height = bitMatrix.height
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                for (x in 0 until width) {
                    for (y in 0 until height) {
                        bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                    }
                }
                bitmap
            } catch (_: Exception) {
                null
            }
        }
        qrBitmap = bmp
    }
}
