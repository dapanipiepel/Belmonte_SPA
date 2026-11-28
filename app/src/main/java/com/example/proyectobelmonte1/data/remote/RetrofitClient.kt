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
    private var instance: ApiService? = null

    /**
     * Inicializa RetrofitClient con el [TokenProvider] de la aplicación.
     */
    @Synchronized
    fun initialize(provider: TokenProvider) {
        this.tokenProvider = provider
        this.instance = null
    }

    /**
     * Obtiene la instancia de [ApiService].
     * Lanza [IllegalStateException] si no se ha llamado previamente a [initialize].
     */
    fun getInstance(): ApiService {
        return instance ?: synchronized(this) {
            instance ?: run {
                val provider = tokenProvider
                    ?: throw IllegalStateException(
                        "RetrofitClient no ha sido inicializado. Debe llamar a RetrofitClient.initialize(tokenProvider) antes de acceder a ApiService."
                    )
                createApiService(provider = provider).also { instance = it }
            }
        }
    }

    /**
     * Propiedad de acceso a [ApiService].
     */
    val apiService: ApiService
        get() = getInstance()

    /**
     * Configura OkHttpClient con AuthInterceptor, tiempos de espera y logging protegido contra fuga de credenciales.
     */
    fun createOkHttpClient(provider: TokenProvider): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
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
            .addInterceptor(AuthInterceptor(provider))
            .addInterceptor(loggingInterceptor)
            .build()
    }

    /**
     * Construye una instancia de [ApiService] utilizando la URL base de [ApiConfig].
     */
    fun createApiService(
        baseUrl: String = ApiConfig.BASE_URL,
        provider: TokenProvider
    ): ApiService {
        val okHttpClient = createOkHttpClient(provider)

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
