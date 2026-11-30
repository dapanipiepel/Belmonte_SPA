package com.example.proyectobelmonte1.data.qr

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.proyectobelmonte1.data.remote.dto.QrJwksCacheSnapshot
import com.example.proyectobelmonte1.data.session.KeystoreSessionCipher
import com.example.proyectobelmonte1.data.session.SessionCipher
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

private val Context.qrJwksDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "qr_jwks_cache_secure"
)

/**
 * Abstracción de almacenamiento local seguro para las claves públicas JWKS (ES256)
 * utilizadas en la verificación offline de códigos QR firmados.
 */
interface QrJwksCacheStore {
    suspend fun obtenerSnapshot(): QrJwksCacheSnapshot?
    suspend fun guardarSnapshot(snapshot: QrJwksCacheSnapshot)
    suspend fun limpiar()
}

/**
 * Implementación en memoria (pruebas unitarias y entornos sin Context Android).
 */
class InMemoryQrJwksCacheStore(
    initialSnapshot: QrJwksCacheSnapshot? = null
) : QrJwksCacheStore {

    @Volatile
    private var snapshot: QrJwksCacheSnapshot? = initialSnapshot

    override suspend fun obtenerSnapshot(): QrJwksCacheSnapshot? = snapshot

    override suspend fun guardarSnapshot(snapshot: QrJwksCacheSnapshot) {
        this.snapshot = snapshot
    }

    override suspend fun limpiar() {
        snapshot = null
    }
}

/**
 * Persistencia local cifrada (AES-256-GCM con Android Keystore + DataStore Preferences)
 * de las claves públicas JWKS para garantizar integridad y disponibilidad offline.
 */
class SecureQrJwksCacheStore(
    private val appContext: Context,
    private val cipher: SessionCipher = KeystoreSessionCipher(keyAlias = KEY_ALIAS),
    private val gson: Gson = Gson()
) : QrJwksCacheStore {

    companion object {
        private const val KEY_ALIAS = "belmonte_qr_jwks_aes_gcm_key"
        private val KEY_ENCRYPTED_JWKS = stringPreferencesKey("encrypted_qr_jwks_v1")
    }

    @Volatile
    private var cachedSnapshot: QrJwksCacheSnapshot? = null

    override suspend fun obtenerSnapshot(): QrJwksCacheSnapshot? {
        cachedSnapshot?.let { return it }
        return try {
            val prefs = appContext.qrJwksDataStore.data.first()
            val encrypted = prefs[KEY_ENCRYPTED_JWKS] ?: return null
            val plain = cipher.decrypt(encrypted)
            if (plain.isNullOrBlank()) {
                limpiar()
                return null
            }
            val parsed = gson.fromJson(plain, QrJwksCacheSnapshot::class.java)
            if (parsed == null) {
                limpiar()
                null
            } else {
                cachedSnapshot = parsed
                parsed
            }
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun guardarSnapshot(snapshot: QrJwksCacheSnapshot) {
        val json = gson.toJson(snapshot)
        val encrypted = cipher.encrypt(json)
        cachedSnapshot = snapshot
        appContext.qrJwksDataStore.edit { prefs ->
            prefs[KEY_ENCRYPTED_JWKS] = encrypted
        }
    }

    override suspend fun limpiar() {
        cachedSnapshot = null
        appContext.qrJwksDataStore.edit { prefs ->
            prefs.remove(KEY_ENCRYPTED_JWKS)
        }
    }
}
