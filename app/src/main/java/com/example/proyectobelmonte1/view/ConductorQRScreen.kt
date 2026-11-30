package com.example.proyectobelmonte1.view

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.data.qr.EstadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.qr.QrFormatHelpers
import com.example.proyectobelmonte1.data.qr.ResultadoVerificacionQrLocal
import com.example.proyectobelmonte1.data.remote.dto.EmitirQrResponse
import com.example.proyectobelmonte1.data.remote.dto.VerificarQrResponse
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.view.components.TrasladoUiRules
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.QRViewModel

@Composable
fun ConductorQRScreen(
    viajeId: Long = -1L,
    navController: NavController? = null,
    onVolver: () -> Unit = { navController?.popBackStack() },
    authViewModel: AuthViewModel = viewModel(),
    qrViewModel: QRViewModel? = null
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModelFactory = remember(application) {
        AppContainerProvider.get(application).viewModelFactory(application)
    }
    val resolvedQrViewModel: QRViewModel = qrViewModel ?: viewModel(factory = viewModelFactory)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viajeId) {
        if (viajeId > 0) {
            resolvedQrViewModel.cargarViajeParaQR(viajeId)
        }
    }

    LaunchedEffect(resolvedQrViewModel.errorCarga) {
        if (resolvedQrViewModel.errorCarga.isNotBlank()) {
            snackbarHostState.showSnackbar(resolvedQrViewModel.errorCarga)
        }
    }

    val viaje = resolvedQrViewModel.viajeActual
    val bitmap = resolvedQrViewModel.qrBitmap
    val qrEmitido = resolvedQrViewModel.qrEmitido

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.imePadding()
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "BELMONTE",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Código QR de Validación",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (viajeId > 0) {
                    TextButton(
                        onClick = { resolvedQrViewModel.cargarViajeParaQR(viajeId) },
                        enabled = !resolvedQrViewModel.cargando
                    ) {
                        Text(if (resolvedQrViewModel.cargando) "Actualizando..." else "Actualizar")
                    }
                }
            }

            BannerCacheOffline(
                visible = resolvedQrViewModel.esOffline,
                texto = "Modo offline: emitir un QR nuevo o confirmar en servidor requiere internet, pero puedes verificar códigos QR localmente con las claves JWKS en caché.",
                cargando = resolvedQrViewModel.cargando,
                onReintentar = if (viajeId > 0) {
                    { resolvedQrViewModel.cargarViajeParaQR(viajeId) }
                } else {
                    null
                }
            )

            if (viaje == null && !resolvedQrViewModel.cargando) {
                EstadoListaVaciaConAccion(
                    titulo = "No se pudo cargar el código QR",
                    descripcion = resolvedQrViewModel.errorCarga.ifBlank {
                        "El traslado #$viajeId no está disponible en este momento."
                    },
                    etiquetaAccion = if (viajeId > 0) "Reintentar" else null,
                    cargando = resolvedQrViewModel.cargando,
                    onAccion = if (viajeId > 0) {
                        { resolvedQrViewModel.cargarViajeParaQR(viajeId) }
                    } else {
                        null
                    }
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (viaje != null) {
                            EncabezadoTarjetaTraslado(
                                trasladoId = viaje.id,
                                estado = viaje.estado.name,
                                numeroVuelo = viaje.numeroVuelo
                            )
                            BloqueRutaResumen(
                                origen = viaje.origen,
                                destino = viaje.destino,
                                fechaInicio = "${viaje.fecha} ${viaje.hora}".trim(),
                                pasajeros = viaje.pasajero
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        if (resolvedQrViewModel.cargando || resolvedQrViewModel.cargandoEmisionQr) {
                            CircularProgressIndicator()
                            Text(
                                text = "Emitiendo código QR firmado (ES256)...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else if (bitmap != null && qrEmitido != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Código QR firmado del traslado",
                                modifier = Modifier.size(240.dp)
                            )

                            TarjetaMetadatosQrEmitido(
                                emitido = qrEmitido,
                                onRenovar = if (viajeId > 0) {
                                    { resolvedQrViewModel.renovarQr(viajeId) }
                                } else {
                                    null
                                },
                                cargando = resolvedQrViewModel.cargandoEmisionQr
                            )
                        } else if (resolvedQrViewModel.errorEmisionQr.isNotBlank()) {
                            TarjetaErrorEmisionQr(
                                codigoHttp = resolvedQrViewModel.codigoErrorEmisionQr,
                                mensaje = resolvedQrViewModel.errorEmisionQr,
                                onReintentar = if (viajeId > 0) {
                                    { resolvedQrViewModel.renovarQr(viajeId) }
                                } else {
                                    null
                                },
                                cargando = resolvedQrViewModel.cargandoEmisionQr
                            )
                        }

                        if (resolvedQrViewModel.mensajeVerificacion.isNotBlank()) {
                            Text(
                                text = resolvedQrViewModel.mensajeVerificacion,
                                color = if (resolvedQrViewModel.esOffline) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            // Sección de verificación y escáner QR (offline ES256 + confirmación online)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Verificación de Código QR",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            val textoCache = if (resolvedQrViewModel.clavesJwksDisponibles > 0) {
                                "Claves JWKS locales: ${resolvedQrViewModel.clavesJwksDisponibles} (${resolvedQrViewModel.kidsDisponibles.joinToString(", ")})"
                            } else {
                                "Sin claves JWKS en caché local"
                            }
                            Text(
                                text = textoCache,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = { resolvedQrViewModel.actualizarClavesJwks(forzar = true) },
                            enabled = !resolvedQrViewModel.actualizandoClaves
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (resolvedQrViewModel.actualizandoClaves) "Cargando..." else "Claves")
                        }
                    }

                    if (resolvedQrViewModel.mensajeClavesJwks.isNotBlank()) {
                        Text(
                            text = resolvedQrViewModel.mensajeClavesJwks,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            val trasladoTarget = viaje?.id ?: viajeId
                            resolvedQrViewModel.iniciarEscaneo(context, trasladoTarget)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Escanear Código QR", fontWeight = FontWeight.Bold)
                    }

                    if (resolvedQrViewModel.errorEscaneo.isNotBlank()) {
                        Text(
                            text = resolvedQrViewModel.errorEscaneo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = resolvedQrViewModel.tokenEscaneado,
                        onValueChange = { resolvedQrViewModel.actualizarTokenManual(it) },
                        label = { Text("Token QR (JWS ES256)") },
                        placeholder = { Text("Escanea o pega el token firmado") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (qrEmitido != null) {
                            TextButton(
                                onClick = { resolvedQrViewModel.usarQrEmitidoParaVerificacion() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Usar QR emitido")
                            }
                        }
                        if (resolvedQrViewModel.tokenEscaneado.isNotBlank() ||
                            resolvedQrViewModel.resultadoLocal != null ||
                            resolvedQrViewModel.resultadoOnline != null
                        ) {
                            TextButton(
                                onClick = { resolvedQrViewModel.limpiarVerificacion() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Limpiar")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val trasladoTarget = viaje?.id ?: viajeId.takeIf { it > 0 }
                                resolvedQrViewModel.verificarTokenOffline(
                                    qrToken = resolvedQrViewModel.tokenEscaneado,
                                    trasladoIdEsperado = trasladoTarget
                                )
                            },
                            enabled = resolvedQrViewModel.tokenEscaneado.isNotBlank() &&
                                !resolvedQrViewModel.verificandoLocal,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (resolvedQrViewModel.verificandoLocal) "Verificando..." else "Verificar offline")
                        }

                        Button(
                            onClick = {
                                val trasladoTarget = viaje?.id ?: viajeId
                                if (trasladoTarget > 0L) {
                                    resolvedQrViewModel.confirmarTokenOnline(
                                        trasladoId = trasladoTarget,
                                        qrToken = resolvedQrViewModel.tokenEscaneado
                                    )
                                }
                            },
                            enabled = resolvedQrViewModel.tokenEscaneado.isNotBlank() &&
                                (viaje?.id ?: viajeId) > 0L &&
                                !resolvedQrViewModel.verificandoOnline,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (resolvedQrViewModel.verificandoOnline) "Confirmando..." else "Confirmar online")
                        }
                    }

                    resolvedQrViewModel.resultadoLocal?.let { local ->
                        TarjetaResultadoVerificacionLocal(resultado = local)
                    }

                    if (resolvedQrViewModel.resultadoOnline != null ||
                        resolvedQrViewModel.errorVerificacionOnline.isNotBlank()
                    ) {
                        TarjetaResultadoVerificacionOnline(
                            respuesta = resolvedQrViewModel.resultadoOnline,
                            errorMensaje = resolvedQrViewModel.errorVerificacionOnline
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onVolver,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver")
            }
        }
    }
}

@Composable
fun TarjetaMetadatosQrEmitido(
    emitido: EmitirQrResponse,
    onRenovar: (() -> Unit)? = null,
    cargando: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vigencia del QR firmado",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (onRenovar != null) {
                    TextButton(onClick = onRenovar, enabled = !cargando) {
                        Text(if (cargando) "Renovando..." else "Renovar QR")
                    }
                }
            }

            Text(
                text = "Vence: ${QrFormatHelpers.formatearIsoTimestamp(emitido.expiresAt)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "TTL: ${QrFormatHelpers.formatearTtl(emitido.ttlSeconds)} · Esquema v${emitido.schemaVersion ?: 1}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!emitido.kid.isNullOrBlank() || !emitido.jti.isNullOrBlank()) {
                Text(
                    text = "Clave (kid): ${emitido.kid ?: "-"} · JTI: ${emitido.jti?.take(12) ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Token: ${emitido.qrToken}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TarjetaErrorEmisionQr(
    codigoHttp: Int?,
    mensaje: String,
    onReintentar: (() -> Unit)? = null,
    cargando: Boolean = false
) {
    val titulo = when (codigoHttp) {
        403 -> "Sin permisos (HTTP 403)"
        404 -> "Traslado no encontrado (HTTP 404)"
        409 -> "Estado no habilitado para QR (HTTP 409)"
        else -> "No se pudo emitir el QR firmado"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = mensaje,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (onReintentar != null) {
                TextButton(onClick = onReintentar, enabled = !cargando) {
                    Text(if (cargando) "Reintentando..." else "Reintentar emisión")
                }
            }
        }
    }
}

@Composable
fun TarjetaResultadoVerificacionLocal(
    resultado: ResultadoVerificacionQrLocal,
    modifier: Modifier = Modifier
) {
    val (bgColor, accentColor, icon) = when (resultado.estado) {
        EstadoVerificacionQrLocal.VALIDO_OFFLINE -> Triple(
            Color(0xFF153624),
            Color(0xFF4ADE80),
            Icons.Default.CheckCircle
        )
        EstadoVerificacionQrLocal.EXPIRADO,
        EstadoVerificacionQrLocal.CLAVE_DESCONOCIDA -> Triple(
            Color(0xFF3B2E13),
            Color(0xFFFBBF24),
            Icons.Default.WarningAmber
        )
        EstadoVerificacionQrLocal.FIRMA_INVALIDA,
        EstadoVerificacionQrLocal.TRASLADO_DISTINTO,
        EstadoVerificacionQrLocal.CONDUCTOR_DISTINTO,
        EstadoVerificacionQrLocal.TOKEN_INVALIDO -> Triple(
            Color(0xFF3F161A),
            Color(0xFFF87171),
            Icons.Default.ErrorOutline
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = resultado.estado.etiquetaUi,
                    tint = accentColor
                )
                Text(
                    text = resultado.estado.etiquetaUi,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            Text(
                text = resultado.detalle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
            resultado.claims?.let { claims ->
                HorizontalDivider(color = accentColor.copy(alpha = 0.25f))
                Text(
                    text = "Traslado #${claims.trasladoId} · Conductor ${claims.conductorId?.let { "#$it" } ?: "N/D"} · kid: ${claims.kid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    text = "Vence: ${QrFormatHelpers.formatearEpochSeconds(claims.exp)} · Esquema v${claims.ver}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun TarjetaResultadoVerificacionOnline(
    respuesta: VerificarQrResponse?,
    modifier: Modifier = Modifier,
    errorMensaje: String = ""
) {
    if (respuesta == null && errorMensaje.isBlank()) return

    val esValido = respuesta?.valid == true
    val bgColor = when {
        respuesta == null -> Color(0xFF3B2E13)
        esValido -> Color(0xFF12303D)
        else -> Color(0xFF3F161A)
    }
    val accentColor = when {
        respuesta == null -> Color(0xFFFBBF24)
        esValido -> Color(0xFF38BDF8)
        else -> Color(0xFFF87171)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (esValido) Icons.Default.VerifiedUser else Icons.Default.WarningAmber,
                    contentDescription = "Confirmación online",
                    tint = accentColor
                )
                Text(
                    text = when {
                        respuesta == null -> "Confirmación online no disponible"
                        esValido -> "Confirmación online: VÁLIDO"
                        else -> "Confirmación online: RECHAZADO"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            if (respuesta != null) {
                val motivo = respuesta.motivoNormalizado.ifBlank { "SIN_MOTIVO" }
                Text(
                    text = "Motivo: $motivo",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = QrFormatHelpers.descripcionMotivoOnline(motivo),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                if (!respuesta.estadoActual.isNullOrBlank()) {
                    Text(
                        text = "Estado actual del traslado: ${TrasladoUiRules.etiquetaEstado(respuesta.estadoActual)} (${respuesta.estadoActual})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
                val extras = buildList {
                    respuesta.trasladoId?.let { add("Traslado #$it") }
                    respuesta.conductorId?.let { add("Conductor #$it") }
                    respuesta.vehiculoId?.let { add("Vehículo #$it") }
                    respuesta.kid?.takeIf { it.isNotBlank() }?.let { add("kid: $it") }
                }
                if (extras.isNotEmpty()) {
                    Text(
                        text = extras.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                if (!respuesta.verificadoEn.isNullOrBlank()) {
                    Text(
                        text = "Verificado en servidor: ${QrFormatHelpers.formatearIsoTimestamp(respuesta.verificadoEn)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            } else {
                Text(
                    text = errorMensaje,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }
    }
}
