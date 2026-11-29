package com.example.proyectobelmonte1.data.session

import android.content.Context
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.proyectobelmonte1.data.remote.dto.AuthResponse
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.charset.StandardCharsets
import java.util.Base64

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session_secure")

data class UserSession(
    @SerializedName("accessToken") val accessToken: String,
    @SerializedName("tokenType") val tokenType: String = "Bearer",
    @SerializedName("expiresAtEpochMillis") val expiresAtEpochMillis: Long,
    @SerializedName("sesionId") val sesionId: String? = null,
    @SerializedName("idUsuario") val idUsuario: Long,
    @SerializedName("idPersona") val idPersona: Long,
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("email") val email: String,
    @SerializedName("rol") val rol: String,
    @SerializedName("activo") val activo: Int = 1
) {
    fun estaExpirada(ahoraMillis: Long = System.currentTimeMillis()): Boolean {
        return expiresAtEpochMillis <= ahoraMillis
    }

    fun necesitaRenovacion(
        ahoraMillis: Long = System.currentTimeMillis(),
        margenMillis: Long = DEFAULT_MARGEN_RENOVACION_MILLIS
    ): Boolean {
        return estaExpirada(ahoraMillis) || (expiresAtEpochMillis - ahoraMillis) <= margenMillis
    }

    val esActiva: Boolean
        get() = activo == 1 && accessToken.isNotBlank() && !estaExpirada()

    companion object {
        const val DEFAULT_MARGEN_RENOVACION_MILLIS: Long = 2L * 60L * 60L * 1_000L // 2 horas
    }
}

interface SessionPersistence {
    suspend fun guardarSesionAuth(
        response: AuthResponse,
        ahoraMillis: Long = System.currentTimeMillis()
    ): UserSession

    suspend fun cerrarSesion()
}

/**
 * Administrador centralizado de sesión cifrada mediante Android Keystore (AES-256-GCM)
 * sobre DataStore Preferences, con hidratación determinista sin condición de carrera al inicio.
 */
class SessionManager internal constructor(
    private val appContext: Context,
    private val cipher: SessionCipher = KeystoreSessionCipher(),
    private val gson: Gson = Gson()
) : TokenProvider, SessionPersistence {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val hydrated = CompletableDeferred<Unit>()

    private val _sessionState = MutableStateFlow<UserSession?>(null)
    val sessionState: StateFlow<UserSession?> = _sessionState.asStateFlow()

    private val _sessionInvalidatedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionInvalidatedEvents: SharedFlow<Unit> = _sessionInvalidatedEvents.asSharedFlow()

    @Volatile
    private var cachedSession: UserSession? = null

    companion object {
        private val KEY_ENCRYPTED_SESSION = stringPreferencesKey("encrypted_session_v1")

        @Volatile
        private var instance: SessionManager? = null

        fun getInstance(context: Context): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun extraerSessionIdDesdeJwt(token: String): String? {
            return try {
                val parts = token.split(".")
                if (parts.size < 2) return null
                val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
                val json = String(payloadBytes, StandardCharsets.UTF_8)
                val obj = JsonParser.parseString(json).asJsonObject
                val el = obj.get("sessionId")
                if (el != null && el.isJsonPrimitive) el.asString.takeIf { it.isNotBlank() } else null
            } catch (_: Exception) {
                null
            }
        }
    }

    init {
        scope.launch {
            try {
                val initialPrefs = appContext.dataStore.data.first()
                aplicarPreferencias(initialPrefs)
            } catch (_: Exception) {
                cachedSession = null
                _sessionState.value = null
            } finally {
                if (!hydrated.isCompleted) {
                    hydrated.complete(Unit)
                }
            }

            appContext.dataStore.data.collect { preferences ->
                aplicarPreferencias(preferences)
            }
        }
    }

    private suspend fun aplicarPreferencias(preferences: Preferences) {
        val raw = preferences[KEY_ENCRYPTED_SESSION]
        if (raw.isNullOrBlank()) {
            cachedSession = null
            _sessionState.value = null
            return
        }
        val plain = cipher.decrypt(raw)
        if (plain.isNullOrBlank()) {
            cachedSession = null
            _sessionState.value = null
            appContext.dataStore.edit { it.clear() }
            return
        }
        val parsed = try {
            gson.fromJson(plain, UserSession::class.java)
        } catch (_: Exception) {
            null
        }
        if (parsed == null || parsed.accessToken.isBlank()) {
            cachedSession = null
            _sessionState.value = null
            appContext.dataStore.edit { it.clear() }
        } else {
            cachedSession = parsed
            _sessionState.value = parsed
        }
    }

    /**
     * Espera a que la lectura inicial de DataStore + descifrado Keystore haya finalizado.
     * Garantiza ausencia de condición de carrera en SplashScreen y llamadas iniciales.
     */
    suspend fun esperarInicializacion(): UserSession? {
        hydrated.await()
        return cachedSession
    }

    override fun getToken(): String? {
        if (!hydrated.isCompleted && Looper.myLooper() != Looper.getMainLooper()) {
            runBlocking {
                withTimeoutOrNull(3_000L) { hydrated.await() }
            }
        }
        val session = cachedSession ?: return null
        if (session.accessToken.isBlank() || session.estaExpirada()) {
            return null
        }
        return session.accessToken
    }

    fun getCurrentSession(): UserSession? = cachedSession

    val tokenFlow: Flow<String?> = sessionState.map { it?.accessToken }
    val userEmailFlow: Flow<String?> = sessionState.map { it?.email }
    val userRoleFlow: Flow<String?> = sessionState.map { it?.rol }

    override suspend fun guardarSesionAuth(
        response: AuthResponse,
        ahoraMillis: Long
    ): UserSession {
        val usuario = response.usuario
        val expiresAtMillis = ahoraMillis + (response.expiresIn.coerceAtLeast(0L) * 1_000L)
        val session = UserSession(
            accessToken = response.accessToken,
            tokenType = response.tokenType?.ifBlank { "Bearer" } ?: "Bearer",
            expiresAtEpochMillis = expiresAtMillis,
            sesionId = extraerSessionIdDesdeJwt(response.accessToken),
            idUsuario = usuario.idUsuario,
            idPersona = usuario.idPersona,
            nombreCompleto = usuario.nombreCompleto.orEmpty(),
            email = usuario.email.orEmpty(),
            rol = usuario.rol.orEmpty().uppercase(),
            activo = usuario.activo
        )
        guardarSesion(session)
        return session
    }

    suspend fun guardarSesion(session: UserSession) {
        val json = gson.toJson(session)
        val encrypted = cipher.encrypt(json)
        cachedSession = session
        _sessionState.value = session
        appContext.dataStore.edit { preferences ->
            preferences.clear()
            preferences[KEY_ENCRYPTED_SESSION] = encrypted
        }
        if (!hydrated.isCompleted) {
            hydrated.complete(Unit)
        }
    }

    override suspend fun cerrarSesion() {
        cachedSession = null
        _sessionState.value = null
        appContext.dataStore.edit { preferences ->
            preferences.clear()
        }
    }

    /**
     * Invocado ante HTTP 401 en rutas protegidas: invalida la sesión local y emite evento
     * para limpiar caché/ViewModels y redirigir a Login.
     */
    fun notificarSesionInvalida() {
        val hadSession = cachedSession != null
        cachedSession = null
        _sessionState.value = null
        scope.launch {
            try {
                appContext.dataStore.edit { preferences ->
                    preferences.clear()
                }
            } catch (_: Exception) {
                // Evitar propagar errores de disco desde el hilo de interceptor
            }
        }
        if (hadSession || _sessionInvalidatedEvents.subscriptionCount.value > 0) {
            _sessionInvalidatedEvents.tryEmit(Unit)
        }
    }
}
