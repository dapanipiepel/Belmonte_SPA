package com.example.proyectobelmonte1.view.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.example.proyectobelmonte1.BuildConfig
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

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

    /**
     * Adjunta el parámetro transitorio `token_ws` requerido por Transbank Webpay Plus
     * (`initTransaction`) para cargar el formulario de pago en navegador/Custom Tabs,
     * evitando duplicarlo si la URL ya lo incluye.
     */
    fun construirUrlCheckoutWebpay(
        rawUrl: String?,
        token: String? = null,
        isDebug: Boolean = BuildConfig.DEBUG
    ): String? {
        val urlSegura = validarUrlWebpay(rawUrl, isDebug) ?: return null
        val tokenLimpio = token?.trim().orEmpty()
        if (tokenLimpio.isBlank()) return urlSegura

        val query = urlSegura.substringAfter('?', "").substringBefore('#')
        val yaTieneToken = query.split('&').any { param ->
            param.substringBefore('=').equals("token_ws", ignoreCase = true)
        }
        if (yaTieneToken) return urlSegura

        val base = urlSegura.substringBefore('#')
        val fragment = urlSegura.substringAfter('#', "")
        val separador = if (base.contains('?')) "&" else "?"
        val encodedToken = URLEncoder.encode(tokenLimpio, StandardCharsets.UTF_8.name())
        val conToken = "${base}${separador}token_ws=$encodedToken"
        return if (fragment.isNotEmpty()) "$conToken#$fragment" else conToken
    }

    fun abrirUrlWebpay(context: Context, rawUrl: String, token: String? = null): Result<Unit> {
        val urlSegura = construirUrlCheckoutWebpay(rawUrl, token)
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
