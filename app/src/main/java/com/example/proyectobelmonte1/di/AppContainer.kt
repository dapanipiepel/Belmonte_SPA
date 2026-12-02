package com.example.proyectobelmonte1.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyectobelmonte1.data.AdminUsuariosRepository
import com.example.proyectobelmonte1.data.AuthRepository
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.NotificacionesRepository
import com.example.proyectobelmonte1.data.PagoWebpayRepository
import com.example.proyectobelmonte1.data.VehiculoRepository
import com.example.proyectobelmonte1.data.ViajeQrRepository
import com.example.proyectobelmonte1.data.ViajeRepository
import com.example.proyectobelmonte1.data.fcm.FcmDeviceSyncCoordinator
import com.example.proyectobelmonte1.data.fcm.FcmTokenManager
import com.example.proyectobelmonte1.data.local.AppDatabase
import com.example.proyectobelmonte1.data.qr.QrJwksCacheStore
import com.example.proyectobelmonte1.data.qr.SecureQrJwksCacheStore
import com.example.proyectobelmonte1.data.remote.RetrofitClient
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.ruta.DefaultRutaEstimacionService
import com.example.proyectobelmonte1.data.ruta.RutaEstimacionService
import com.example.proyectobelmonte1.data.session.SessionManager
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.QRViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

/**
 * Contenedor liviano de dependencias para desacoplar ViewModels de la instanciación directa
 * de Room, Retrofit y repositorios (incluidos los módulos administrativos de usuarios-service).
 */
interface AppContainer {
    val sessionManager: SessionManager
    val viajeRepository: ViajeRepository
    val vehiculoRepository: VehiculoRepository?
    val catalogoRepository: CatalogoRepository?
    val authRepository: AuthRepository?
    val adminUsuariosRepository: AdminUsuariosRepository?
    val viajeQrRepository: ViajeQrRepository?
        get() = null
    val notificacionesRepository: NotificacionesRepository?
        get() = null
    val fcmDeviceSyncCoordinator: FcmDeviceSyncCoordinator?
        get() = null
    val pagoWebpayRepository: PagoWebpayRepository?
        get() = null
    val rutaEstimacionService: RutaEstimacionService?
        get() = null

    fun viewModelFactory(application: Application): ViewModelProvider.Factory =
        BelmonteViewModelFactory(application = application, container = this)
}

class DefaultAppContainer(
    context: Context,
    private val apiServiceProvider: () -> ApiService? = {
        runCatching { RetrofitClient.apiService }.getOrNull()
    }
) : AppContainer {

    private val appContext = context.applicationContext

    override val sessionManager: SessionManager by lazy {
        SessionManager.getInstance(appContext)
    }

    private val database: AppDatabase by lazy {
        AppDatabase.getDatabase(appContext)
    }

    private val apiService: ApiService?
        get() = apiServiceProvider()

    private val qrJwksCacheStore: QrJwksCacheStore by lazy {
        SecureQrJwksCacheStore(appContext)
    }

    override val viajeRepository: ViajeRepository by lazy {
        ViajeRepository(
            viajeDao = database.viajeDao(),
            apiService = apiService,
            ownerUserIdProvider = { sessionManager.getCurrentSession()?.idUsuario ?: 0L }
        )
    }

    override val notificacionesRepository: NotificacionesRepository by lazy {
        NotificacionesRepository(
            avisoDao = database.avisoNotificacionDao(),
            viajeRepository = viajeRepository,
            baselineStore = sessionManager,
            enriquecedorTraslado = { traslado ->
                var resultado = traslado
                if (resultado.estadoPagoNormalizado == null) {
                    sessionManager.obtenerPagosConfirmados()[resultado.id]?.let { pago ->
                        resultado = com.example.proyectobelmonte1.view.components.TrasladoUiRules
                            .aplicarPagoEnTraslado(resultado, pago)
                    }
                }
                if (!resultado.estaEvaluado) {
                    sessionManager.obtenerEvaluacionesConfirmadas()[resultado.id]?.let { eval ->
                        resultado = com.example.proyectobelmonte1.view.components.TrasladoUiRules
                            .aplicarEvaluacionEnTraslado(resultado, eval)
                    }
                }
                resultado
            }
        )
    }

    override val viajeQrRepository: ViajeQrRepository by lazy {
        ViajeQrRepository(
            apiService = apiService,
            jwksCacheStore = qrJwksCacheStore
        )
    }

    override val pagoWebpayRepository: PagoWebpayRepository by lazy {
        PagoWebpayRepository(
            apiService = apiService,
            viajeDao = database.viajeDao(),
            ownerUserIdProvider = { sessionManager.getCurrentSession()?.idUsuario ?: 0L }
        )
    }

    override val rutaEstimacionService: RutaEstimacionService by lazy {
        DefaultRutaEstimacionService(appContext)
    }

    override val vehiculoRepository: VehiculoRepository? by lazy {
        apiService?.let { VehiculoRepository(it) }
    }

    override val catalogoRepository: CatalogoRepository? by lazy {
        apiService?.let { CatalogoRepository(it) }
    }

    override val authRepository: AuthRepository? by lazy {
        apiService?.let { AuthRepository(it, sessionManager) }
    }

    override val fcmDeviceSyncCoordinator: FcmDeviceSyncCoordinator by lazy {
        FcmTokenManager.crearCoordinador(
            sessionManager = sessionManager,
            authRepositoryProvider = { authRepository }
        )
    }

    override val adminUsuariosRepository: AdminUsuariosRepository? by lazy {
        apiService?.let { AdminUsuariosRepository(it) }
    }
}

class BelmonteViewModelFactory(
    private val application: Application,
    private val container: AppContainer
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(ViajeViewModel::class.java) -> {
                ViajeViewModel(application = application, container = container) as T
            }
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> {
                AuthViewModel(application = application, container = container) as T
            }
            modelClass.isAssignableFrom(AdminUsuariosViewModel::class.java) -> {
                AdminUsuariosViewModel(container = container) as T
            }
            modelClass.isAssignableFrom(QRViewModel::class.java) -> {
                QRViewModel(application = application, container = container) as T
            }
            else -> throw IllegalArgumentException(
                "ViewModel no registrado en BelmonteViewModelFactory: ${modelClass.name}"
            )
        }
    }
}

object AppContainerProvider {

    @Volatile
    private var instance: AppContainer? = null

    fun get(context: Context): AppContainer {
        return instance ?: synchronized(this) {
            instance ?: DefaultAppContainer(context.applicationContext).also { instance = it }
        }
    }

    internal fun setForTesting(container: AppContainer?) {
        synchronized(this) {
            instance = container
        }
    }
}
