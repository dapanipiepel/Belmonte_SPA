package com.example.proyectobelmonte1.data.session

import android.content.Context
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.proyectobelmonte1.data.ReconciliacionBaselineStore
import com.example.proyectobelmonte1.data.fcm.FcmTokenPersistence
import com.example.proyectobelmonte1.data.fcm.FcmTokenState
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
    @SerializedName("activo") val activo: Int = 1,
    @SerializedName("empresaId") val empresaId: Long? = null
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
) : TokenProvider, SessionPersistence, FcmTokenPersistence, ReconciliacionBaselineStore {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val hydrated = CompletableDeferred<Unit>()

    private val _sessionState = MutableStateFlow<UserSession?>(null)
    val sessionState: StateFlow<UserSession?> = _sessionState.asStateFlow()

    private val _sessionInvalidatedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionInvalidatedEvents: SharedFlow<Unit> = _sessionInvalidatedEvents.asSharedFlow()

    private val _avisoSesionExpirada = MutableStateFlow<String?>(null)
    val avisoSesionExpirada: StateFlow<String?> = _avisoSesionExpirada.asStateFlow()

    private val _fcmTokenState = MutableStateFlow(FcmTokenState())
    val fcmTokenState: StateFlow<FcmTokenState> = _fcmTokenState.asStateFlow()

    private val _fcmToken = MutableStateFlow<String?>(null)
    val fcmToken: StateFlow<String?> = _fcmToken.asStateFlow()

    @Volatile
    private var cachedSession: UserSession? = null

    @Volatile
    private var cachedBaselineUsers: Set<String> = emptySet()

    companion object {
        private val KEY_ENCRYPTED_SESSION = stringPreferencesKey("encrypted_session_v1")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token_v1")
        private val KEY_FCM_TOKEN_STATE = stringPreferencesKey("fcm_token_state_v2")
        private val KEY_BASELINE_TRASLADOS_USERS = stringSetPreferencesKey("traslados_baseline_users_v1")
        private val BEARER_PREFIX_REGEX = Regex("^bearer\\s+", RegexOption.IGNORE_CASE)
        const val MOTIVO_SESION_EXPIRADA_DEFAULT =
            "Tu sesión expiró o fue revocada. Inicia sesión nuevamente."

        @Volatile
        private var instance: SessionManager? = null

        fun getInstance(context: Context): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context.applicationContext).also { instance = it }
            }
        }

        internal fun normalizarToken(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val sinPrefijo = BEARER_PREFIX_REGEX.replaceFirst(trimmed, "").trim()
            return sinPrefijo.ifEmpty { null }
        }

        internal fun tokensEquivalentes(a: String?, b: String?): Boolean {
            val normA = normalizarToken(a)
            val normB = normalizarToken(b)
            return normA != null && normA == normB
        }

        internal fun extraerSessionIdDesdeJwt(token: String): String? {
            return try {
                val limpio = normalizarToken(token) ?: return null
                val parts = limpio.split(".")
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
        cachedBaselineUsers = preferences[KEY_BASELINE_TRASLADOS_USERS] ?: emptySet()

        val rawFcmState = preferences[KEY_FCM_TOKEN_STATE]
        val parsedFcmState = if (!rawFcmState.isNullOrBlank()) {
            val plainState = cipher.decrypt(rawFcmState)
            try {
                if (!plainState.isNullOrBlank()) {
                    gson.fromJson(plainState, FcmTokenState::class.java)
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        } else {
            val legacyRawFcm = preferences[KEY_FCM_TOKEN]
            val legacyPlain = if (!legacyRawFcm.isNullOrBlank()) {
                cipher.decrypt(legacyRawFcm)?.trim()?.ifEmpty { null }
            } else {
                null
            }
            if (legacyPlain != null) {
                FcmTokenState(token = legacyPlain, pendienteSincronizacion = true)
            } else {
                null
            }
        } ?: FcmTokenState()

        _fcmTokenState.value = parsedFcmState
        _fcmToken.value = parsedFcmState.token?.trim()?.ifEmpty { null }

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
            appContext.dataStore.edit { it.remove(KEY_ENCRYPTED_SESSION) }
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
            appContext.dataStore.edit { it.remove(KEY_ENCRYPTED_SESSION) }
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
        val token = normalizarToken(session.accessToken) ?: return null
        if (session.estaExpirada()) {
            return null
        }
        return token
    }

    fun getCurrentSession(): UserSession? = cachedSession

    fun getFcmToken(): String? = _fcmToken.value

    override suspend fun obtenerEstadoFcm(): FcmTokenState {
        hydrated.await()
        return _fcmTokenState.value
    }

    override suspend fun guardarEstadoFcm(state: FcmTokenState) {
        val normalizado = state.copy(
            token = state.token?.trim()?.ifEmpty { null },
            ultimoTokenSincronizado = state.ultimoTokenSincronizado?.trim()?.ifEmpty { null }
        )
        _fcmTokenState.value = normalizado
        _fcmToken.value = normalizado.token
        try {
            appContext.dataStore.edit { preferences ->
                preferences.remove(KEY_FCM_TOKEN)
                if (normalizado.token == null && normalizado.ultimoTokenSincronizado == null) {
                    preferences.remove(KEY_FCM_TOKEN_STATE)
                } else {
                    val encrypted = cipher.encrypt(gson.toJson(normalizado))
                    preferences[KEY_FCM_TOKEN_STATE] = encrypted
                }
            }
        } catch (_: Exception) {
            // Evitar propagar errores de cifrado/disco en segundo plano
        }
    }

    override suspend fun limpiarEstadoFcm() {
        _fcmTokenState.value = FcmTokenState()
        _fcmToken.value = null
        try {
            appContext.dataStore.edit { preferences ->
                preferences.remove(KEY_FCM_TOKEN)
                preferences.remove(KEY_FCM_TOKEN_STATE)
            }
        } catch (_: Exception) {
            // Evitar propagar errores de disco
        }
    }

    suspend fun guardarFcmToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            limpiarEstadoFcm()
            return
        }
        val actual = obtenerEstadoFcm()
        guardarEstadoFcm(
            actual.copy(
                token = trimmed,
                pendienteSincronizacion = true
            )
        )
    }

    override suspend fun tieneLineaBaseTraslados(ownerUserId: Long): Boolean {
        if (ownerUserId <= 0L) return false
        hydrated.await()
        return cachedBaselineUsers.contains(ownerUserId.toString())
    }

    override suspend fun marcarLineaBaseTraslados(ownerUserId: Long) {
        if (ownerUserId <= 0L) return
        val key = ownerUserId.toString()
        if (cachedBaselineUsers.contains(key)) return
        val updated = cachedBaselineUsers + key
        cachedBaselineUsers = updated
        try {
            appContext.dataStore.edit { preferences ->
                preferences[KEY_BASELINE_TRASLADOS_USERS] = updated
            }
        } catch (_: Exception) {
            // Tolerancia ante errores de disco
        }
    }

    fun consumirAvisoSesionExpirada() {
        _avisoSesionExpirada.value = null
    }

    val tokenFlow: Flow<String?> = sessionState.map { it?.accessToken }
    val userEmailFlow: Flow<String?> = sessionState.map { it?.email }
    val userRoleFlow: Flow<String?> = sessionState.map { it?.rol }
    val userEmpresaIdFlow: Flow<Long?> = sessionState.map { it?.empresaId }

    override suspend fun guardarSesionAuth(
        response: AuthResponse,
        ahoraMillis: Long
    ): UserSession {
        val usuario = response.usuario
        val tokenLimpio = normalizarToken(response.accessToken).orEmpty()
        val expiresAtMillis = ahoraMillis + (response.expiresIn.coerceAtLeast(0L) * 1_000L)
        val session = UserSession(
            accessToken = tokenLimpio,
            tokenType = response.tokenType?.ifBlank { "Bearer" } ?: "Bearer",
            expiresAtEpochMillis = expiresAtMillis,
            sesionId = extraerSessionIdDesdeJwt(tokenLimpio),
            idUsuario = usuario.idUsuario,
            idPersona = usuario.idPersona,
            nombreCompleto = usuario.nombreCompleto.orEmpty(),
            email = usuario.email.orEmpty(),
            rol = usuario.rol.orEmpty().uppercase(),
            activo = usuario.activo,
            empresaId = usuario.empresaId
        )
        _avisoSesionExpirada.value = null
        guardarSesion(session)
        return session
    }

    suspend fun actualizarEmpresaSesionActual(
        usuarioId: Long,
        empresaId: Long?
    ): UserSession? {
        val actual = cachedSession ?: return null
        if (actual.idUsuario != usuarioId) return null
        val actualizada = actual.copy(empresaId = empresaId)
        guardarSesion(actualizada)
        return actualizada
    }

    suspend fun guardarSesion(session: UserSession) {
        val normalizada = session.copy(accessToken = normalizarToken(session.accessToken).orEmpty())
        val json = gson.toJson(normalizada)
        val encrypted = cipher.encrypt(json)
        cachedSession = normalizada
        _sessionState.value = normalizada
        appContext.dataStore.edit { preferences ->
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
            preferences.remove(KEY_ENCRYPTED_SESSION)
        }
    }

    /**
     * Invocado ante HTTP 401 en rutas protegidas: invalida la sesión local y emite evento
     * para limpiar caché/ViewModels y redirigir a Login. Conserva el token FCM local marcado
     * como pendiente para re-sincronizarlo automáticamente al volver a autenticarse.
     */
    fun notificarSesionInvalida(
        motivo: String = MOTIVO_SESION_EXPIRADA_DEFAULT,
        tokenFallido: String? = null
    ) {
        val currentToken = normalizarToken(cachedSession?.accessToken)
        if (tokenFallido != null && currentToken != null && !tokensEquivalentes(tokenFallido, currentToken)) {
            return
        }
        val hadSession = cachedSession != null
        cachedSession = null
        _sessionState.value = null
        _avisoSesionExpirada.value = motivo.ifBlank { MOTIVO_SESION_EXPIRADA_DEFAULT }

        val tokenActual = _fcmTokenState.value.token?.trim()?.ifEmpty { null }
        val estadoPendiente = if (tokenActual != null) {
            FcmTokenState(
                token = tokenActual,
                pendienteSincronizacion = true,
                ultimoTokenSincronizado = null,
                usuarioSincronizadoId = null
            )
        } else {
            FcmTokenState()
        }
        _fcmTokenState.value = estadoPendiente
        _fcmToken.value = estadoPendiente.token

        scope.launch {
            try {
                appContext.dataStore.edit { preferences ->
                    preferences.remove(KEY_ENCRYPTED_SESSION)
                    preferences.remove(KEY_FCM_TOKEN)
                    if (estadoPendiente.token != null) {
                        preferences[KEY_FCM_TOKEN_STATE] = cipher.encrypt(gson.toJson(estadoPendiente))
                    } else {
                        preferences.remove(KEY_FCM_TOKEN_STATE)
                    }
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
