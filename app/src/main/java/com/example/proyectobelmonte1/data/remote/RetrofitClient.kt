package com.example.proyectobelmonte1.data.remote

import com.example.proyectobelmonte1.BuildConfig
import com.example.proyectobelmonte1.data.remote.api.ApiService
import com.example.proyectobelmonte1.data.remote.interceptor.AuthInterceptor
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente singleton encargado de administrar y suministrar las instancias de Retrofit y ApiService.
 */
object RetrofitClient {

    private const val TIMEOUT_SECONDS = 30L

    @Volatile
    private var tokenProvider: TokenProvider? = null

    @Volatile
    private var onUnauthorizedHandler: () -> Unit = {}

    @Volatile
    private var instance: ApiService? = null

    /**
     * Inicializa RetrofitClient con el [TokenProvider] y el manejador de sesión expirada (401).
     */
    @Synchronized
    fun initialize(
        provider: TokenProvider,
        onUnauthorized: () -> Unit = {}
    ) {
        this.tokenProvider = provider
        this.onUnauthorizedHandler = onUnauthorized
        this.instance = null
    }

    /**
     * Inicializa RetrofitClient solo si aún no cuenta con [TokenProvider].
     * Útil para servicios en segundo plano (p. ej. FirebaseMessagingService en arranque en frío).
     */
    @Synchronized
    fun ensureInitialized(
        provider: TokenProvider,
        onUnauthorized: () -> Unit = {}
    ) {
        if (this.tokenProvider == null) {
            this.tokenProvider = provider
            this.onUnauthorizedHandler = onUnauthorized
            this.instance = null
        }
    }

    fun getInstance(): ApiService {
        return instance ?: synchronized(this) {
            instance ?: run {
                val provider = tokenProvider
                    ?: throw IllegalStateException(
                        "RetrofitClient no ha sido inicializado. Debe llamar a RetrofitClient.initialize(tokenProvider) antes de acceder a ApiService."
                    )
                createApiService(
                    provider = provider,
                    onUnauthorized = onUnauthorizedHandler
                ).also { instance = it }
            }
        }
    }

    val apiService: ApiService
        get() = getInstance()

    fun createOkHttpClient(
        provider: TokenProvider,
        onUnauthorized: () -> Unit = {},
        isDebug: Boolean = BuildConfig.DEBUG
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (isDebug) {
                HttpLoggingInterceptor.Level.HEADERS
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
        }

        return OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(provider, onUnauthorized))
            .addInterceptor(loggingInterceptor)
            .build()
    }

    fun createApiService(
        baseUrl: String = ApiConfig.BASE_URL,
        provider: TokenProvider,
        onUnauthorized: () -> Unit = {}
    ): ApiService {
        val okHttpClient = createOkHttpClient(provider, onUnauthorized)

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
