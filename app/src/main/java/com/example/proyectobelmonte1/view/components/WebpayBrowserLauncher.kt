package com.example.proyectobelmonte1.view.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.example.proyectobelmonte1.BuildConfig

/**
 * Abre la URL de integración de Webpay mediante Chrome Custom Tabs con respaldo
 * controlado al navegador estándar. No registra ni expone el token en logs.
 */
object WebpayBrowserLauncher {

    fun validarUrlWebpay(rawUrl: String?, isDebug: Boolean = BuildConfig.DEBUG): String? {
        val limpia = rawUrl?.trim().orEmpty()
        if (limpia.isBlank()) return null
        val lower = limpia.lowercase()
        val esquemaValido = if (isDebug) {
            lower.startsWith("https://") || lower.startsWith("http://")
        } else {
            lower.startsWith("https://")
        }
        return if (esquemaValido) limpia else null
    }

    fun abrirUrlWebpay(context: Context, rawUrl: String): Result<Unit> {
        val urlSegura = validarUrlWebpay(rawUrl)
            ?: return Result.failure(
                IllegalArgumentException("La URL de Webpay recibida no tiene un esquema válido.")
            )
        val uri = urlSegura.toUri()
        return try {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabsIntent.launchUrl(context, uri)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                Result.success(Unit)
            } catch (e: ActivityNotFoundException) {
                Result.failure(
                    IllegalStateException(
                        "No se encontró un navegador compatible para abrir Webpay. Puedes confirmar o cancelar desde el flujo controlado.",
                        e
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
