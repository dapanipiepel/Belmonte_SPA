package com.example.proyectobelmonte1.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.proyectobelmonte1.data.remote.interceptor.TokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session")

/**
 * Administrador centralizado de la sesión de usuario y almacenamiento seguro del token JWT mediante DataStore.
 * Implementa [TokenProvider] operando de forma totalmente asíncrona mediante Kotlin Coroutines sin llamadas bloqueantes (`runBlocking`).
 */
class SessionManager private constructor(private val appContext: Context) : TokenProvider {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        private val KEY_TOKEN = stringPreferencesKey("jwt_token")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_ROLE = stringPreferencesKey("user_role")

        @Volatile
        private var instance: SessionManager? = null

        fun getInstance(context: Context): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context.applicationContext).also { instance = it }
            }
        }
    }

    @Volatile
    private var cachedToken: String? = null

    init {
        // Escucha cambios en DataStore de forma asíncrona en segundo plano para mantener la memoria sincronizada sin runBlocking
        scope.launch {
            appContext.dataStore.data.collect { preferences ->
                cachedToken = preferences[KEY_TOKEN]
            }
        }
    }

    override fun getToken(): String? {
        val currentToken = cachedToken
        return if (!currentToken.isNullOrBlank()) currentToken else null
    }

    val tokenFlow: Flow<String?> = appContext.dataStore.data.map { preferences ->
        preferences[KEY_TOKEN]
    }

    val userEmailFlow: Flow<String?> = appContext.dataStore.data.map { preferences ->
        preferences[KEY_USER_EMAIL]
    }

    val userRoleFlow: Flow<String?> = appContext.dataStore.data.map { preferences ->
        preferences[KEY_USER_ROLE]
    }

    suspend fun guardarAuthToken(token: String) {
        cachedToken = token
        appContext.dataStore.edit { preferences ->
            preferences[KEY_TOKEN] = token
        }
    }

    suspend fun guardarSesionCompleta(email: String, role: String, token: String? = null) {
        cachedToken = token
        appContext.dataStore.edit { preferences ->
            preferences[KEY_USER_EMAIL] = email
            preferences[KEY_USER_ROLE] = role
            if (!token.isNullOrBlank()) {
                preferences[KEY_TOKEN] = token
            } else {
                preferences.remove(KEY_TOKEN)
            }
        }
    }

    suspend fun cerrarSesion() {
        cachedToken = null
        appContext.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
