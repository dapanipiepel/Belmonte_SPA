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
import com.example.proyectobelmonte1.data.remote.dto.ConfirmarWebpayResponse
import com.example.proyectobelmonte1.data.remote.dto.EvaluacionTrasladoResponse
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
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

    @Volatile
    private var cachedSnapshotsPorUsuario: Map<Long, Map<Long, String>> = emptyMap()

    @Volatile
    private var cachedPagosConfirmados: Map<Long, ConfirmarWebpayResponse> = emptyMap()

    @Volatile
    private var cachedEvaluacionesConfirmadas: Map<Long, EvaluacionTrasladoResponse> = emptyMap()

    companion object {
        private val KEY_ENCRYPTED_SESSION = stringPreferencesKey("encrypted_session_v1")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token_v1")
        private val KEY_FCM_TOKEN_STATE = stringPreferencesKey("fcm_token_state_v2")
        private val KEY_BASELINE_TRASLADOS_USERS = stringSetPreferencesKey("traslados_baseline_users_v1")
        private val KEY_SNAPSHOT_ESTADOS_TRASLADOS = stringPreferencesKey("traslados_estados_snapshot_v1")
        private val KEY_PAGOS_CONFIRMADOS = stringPreferencesKey("pagos_confirmados_resumen_v1")
        private val KEY_EVALUACIONES_CONFIRMADAS = stringPreferencesKey("evaluaciones_confirmadas_resumen_v1")
        private const val MAX_RESUMENES_LOCALES = 200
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
        cachedSnapshotsPorUsuario = decodificarSnapshotsEstados(preferences[KEY_SNAPSHOT_ESTADOS_TRASLADOS])
        cachedPagosConfirmados = decodificarPagosConfirmados(preferences[KEY_PAGOS_CONFIRMADOS])
        cachedEvaluacionesConfirmadas = decodificarEvaluacionesConfirmadas(preferences[KEY_EVALUACIONES_CONFIRMADAS])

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

    override suspend fun obtenerSnapshotEstados(ownerUserId: Long): Map<Long, String> {
        if (ownerUserId <= 0L) return emptyMap()
        hydrated.await()
        return cachedSnapshotsPorUsuario[ownerUserId].orEmpty()
    }

    override suspend fun guardarSnapshotEstados(ownerUserId: Long, snapshot: Map<Long, String>) {
        if (ownerUserId <= 0L) return
        hydrated.await()
        val normalizado = snapshot
            .filterKeys { it > 0L }
            .entries
            .take(MAX_RESUMENES_LOCALES)
            .associate { it.key to it.value }
        val actualizado = cachedSnapshotsPorUsuario.toMutableMap()
        actualizado[ownerUserId] = normalizado
        cachedSnapshotsPorUsuario = actualizado
        try {
            val serializable = actualizado.mapKeys { it.key.toString() }
                .mapValues { (_, mapa) -> mapa.mapKeys { it.key.toString() } }
            val encrypted = cipher.encrypt(gson.toJson(serializable))
            appContext.dataStore.edit { preferences ->
                preferences[KEY_SNAPSHOT_ESTADOS_TRASLADOS] = encrypted
            }
        } catch (_: Exception) {
            // Tolerancia ante errores de cifrado/disco en segundo plano
        }
    }

    fun obtenerPagosConfirmadosSnapshot(): Map<Long, ConfirmarWebpayResponse> =
        cachedPagosConfirmados

    suspend fun obtenerPagosConfirmados(): Map<Long, ConfirmarWebpayResponse> {
        hydrated.await()
        return cachedPagosConfirmados
    }

    suspend fun guardarPagoConfirmado(pago: ConfirmarWebpayResponse) {
        if (pago.trasladoId <= 0L) return
        hydrated.await()
        val existente = cachedPagosConfirmados[pago.trasladoId]
        // Nunca degradar un pago ya APROBADO con un estado distinto
        if (existente?.estaAprobado == true && !pago.estaAprobado) return
        val saneado = ConfirmarWebpayResponse(
            pagoId = pago.pagoId ?: existente?.pagoId,
            trasladoId = pago.trasladoId,
            monto = pago.monto ?: existente?.monto,
            metodoPago = pago.metodoPagoSeguro,
            estadoPago = pago.estadoPagoNormalizado,
            numeroBoleta = if (pago.estaAprobado) {
                pago.numeroBoleta?.trim()?.ifBlank { null } ?: existente?.numeroBoleta
            } else {
                null
            },
            fechaPago = pago.fechaPago?.trim()?.ifBlank { null } ?: existente?.fechaPago
        )
        val mapa = LinkedHashMap(cachedPagosConfirmados)
        mapa.remove(pago.trasladoId)
        mapa[pago.trasladoId] = saneado
        while (mapa.size > MAX_RESUMENES_LOCALES) {
            val firstKey = mapa.keys.firstOrNull() ?: break
            mapa.remove(firstKey)
        }
        cachedPagosConfirmados = mapa.toMap()
        try {
            val encrypted = cipher.encrypt(gson.toJson(cachedPagosConfirmados.values.toList()))
            appContext.dataStore.edit { preferences ->
                preferences[KEY_PAGOS_CONFIRMADOS] = encrypted
            }
        } catch (_: Exception) {
            // Tolerancia ante errores de cifrado/disco
        }
    }

    fun obtenerEvaluacionesConfirmadasSnapshot(): Map<Long, EvaluacionTrasladoResponse> =
        cachedEvaluacionesConfirmadas

    suspend fun obtenerEvaluacionesConfirmadas(): Map<Long, EvaluacionTrasladoResponse> {
        hydrated.await()
        return cachedEvaluacionesConfirmadas
    }

    suspend fun guardarEvaluacionConfirmada(evaluacion: EvaluacionTrasladoResponse) {
        if (evaluacion.trasladoId <= 0L) return
        hydrated.await()
        val mapa = LinkedHashMap(cachedEvaluacionesConfirmadas)
        mapa.remove(evaluacion.trasladoId)
        mapa[evaluacion.trasladoId] = evaluacion
        while (mapa.size > MAX_RESUMENES_LOCALES) {
            val firstKey = mapa.keys.firstOrNull() ?: break
            mapa.remove(firstKey)
        }
        cachedEvaluacionesConfirmadas = mapa.toMap()
        try {
            val encrypted = cipher.encrypt(gson.toJson(cachedEvaluacionesConfirmadas.values.toList()))
            appContext.dataStore.edit { preferences ->
                preferences[KEY_EVALUACIONES_CONFIRMADAS] = encrypted
            }
        } catch (_: Exception) {
            // Tolerancia ante errores de cifrado/disco
        }
    }

    private fun decodificarSnapshotsEstados(raw: String?): Map<Long, Map<Long, String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        val plain = cipher.decrypt(raw) ?: return emptyMap()
        return try {
            val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
            val parsed: Map<String, Map<String, String>>? = gson.fromJson(plain, type)
            parsed?.entries?.mapNotNull { (ownerStr, entries) ->
                val ownerId = ownerStr.toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                val inner = entries.entries.mapNotNull { (tStr, estado) ->
                    val tId = tStr.toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                    tId to estado
                }.toMap()
                ownerId to inner
            }?.toMap().orEmpty()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun decodificarPagosConfirmados(raw: String?): Map<Long, ConfirmarWebpayResponse> {
        if (raw.isNullOrBlank()) return emptyMap()
        val plain = cipher.decrypt(raw) ?: return emptyMap()
        return try {
            val type = object : TypeToken<List<ConfirmarWebpayResponse>>() {}.type
            val parsed: List<ConfirmarWebpayResponse>? = gson.fromJson(plain, type)
            parsed.orEmpty()
                .filter { it.trasladoId > 0L }
                .associateBy { it.trasladoId }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun decodificarEvaluacionesConfirmadas(raw: String?): Map<Long, EvaluacionTrasladoResponse> {
        if (raw.isNullOrBlank()) return emptyMap()
        val plain = cipher.decrypt(raw) ?: return emptyMap()
        return try {
            val type = object : TypeToken<List<EvaluacionTrasladoResponse>>() {}.type
            val parsed: List<EvaluacionTrasladoResponse>? = gson.fromJson(plain, type)
            parsed.orEmpty()
                .filter { it.trasladoId > 0L }
                .associateBy { it.trasladoId }
        } catch (_: Exception) {
            emptyMap()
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
