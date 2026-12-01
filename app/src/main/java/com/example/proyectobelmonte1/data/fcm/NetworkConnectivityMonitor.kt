package com.example.proyectobelmonte1.data.fcm

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Monitor ligero de conectividad basado en [ConnectivityManager.registerDefaultNetworkCallback].
 * Emite un evento cuando el dispositivo recupera conexión tras haberla perdido (o desde arranque offline),
 * permitiendo reintentar sincronización de token FCM pendiente y reconciliar traslados.
 */
class NetworkConnectivityMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _conectividadRecuperada = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val conectividadRecuperada: SharedFlow<Unit> = _conectividadRecuperada.asSharedFlow()

    private val estabaSinConexion = AtomicBoolean(false)
    private val registrado = AtomicBoolean(false)

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (estabaSinConexion.compareAndSet(true, false)) {
                _conectividadRecuperada.tryEmit(Unit)
            }
        }

        override fun onLost(network: Network) {
            if (!tieneRedActiva()) {
                estabaSinConexion.set(true)
            }
        }

        override fun onUnavailable() {
            estabaSinConexion.set(true)
        }
    }

    fun iniciar() {
        val cm = connectivityManager ?: return
        if (!registrado.compareAndSet(false, true)) return
        estabaSinConexion.set(!tieneRedActiva())
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Throwable) {
            registrado.set(false)
        }
    }

    fun detener() {
        val cm = connectivityManager ?: return
        if (!registrado.compareAndSet(true, false)) return
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (_: Throwable) {
            // Tolerancia ante teardown duplicado o entorno de pruebas
        }
    }

    private fun tieneRedActiva(): Boolean {
        val cm = connectivityManager ?: return false
        return try {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            false
        }
    }
}
