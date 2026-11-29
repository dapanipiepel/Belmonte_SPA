package com.example.proyectobelmonte1.view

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.BloqueRutaResumen
import com.example.proyectobelmonte1.view.components.EncabezadoTarjetaTraslado
import com.example.proyectobelmonte1.view.components.EstadoListaVaciaConAccion
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.QRViewModel

@Composable
fun ConductorQRScreen(
    viajeId: Long = -1L,
    navController: NavController? = null,
    onVolver: () -> Unit = { navController?.popBackStack() },
    authViewModel: AuthViewModel = viewModel()
) {
    val qrViewModel: QRViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viajeId) {
        if (viajeId > 0) {
            qrViewModel.cargarViajeParaQR(viajeId)
        }
    }

    LaunchedEffect(qrViewModel.errorCarga) {
        if (qrViewModel.errorCarga.isNotBlank()) {
            snackbarHostState.showSnackbar(qrViewModel.errorCarga)
        }
    }

    val viaje = qrViewModel.viajeActual
    val bitmap = qrViewModel.qrBitmap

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
                        onClick = { qrViewModel.cargarViajeParaQR(viajeId) },
                        enabled = !qrViewModel.cargando
                    ) {
                        Text(if (qrViewModel.cargando) "Actualizando..." else "Actualizar")
                    }
                }
            }

            BannerCacheOffline(
                visible = qrViewModel.esOffline,
                texto = "Modo offline: mostrando código QR con los últimos datos guardados en caché local.",
                cargando = qrViewModel.cargando,
                onReintentar = if (viajeId > 0) {
                    { qrViewModel.cargarViajeParaQR(viajeId) }
                } else {
                    null
                }
            )

            if (viaje == null && !qrViewModel.cargando) {
                EstadoListaVaciaConAccion(
                    titulo = "No se pudo cargar el código QR",
                    descripcion = qrViewModel.errorCarga.ifBlank {
                        "El traslado #$viajeId no está disponible en este momento."
                    },
                    etiquetaAccion = if (viajeId > 0) "Reintentar" else null,
                    cargando = qrViewModel.cargando,
                    onAccion = if (viajeId > 0) {
                        { qrViewModel.cargarViajeParaQR(viajeId) }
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

                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Código QR del viaje",
                                modifier = Modifier.size(240.dp)
                            )
                        } else if (qrViewModel.cargando) {
                            CircularProgressIndicator()
                            Text(
                                text = "Generando código QR...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (qrViewModel.mensajeVerificacion.isNotBlank()) {
                            Text(
                                text = qrViewModel.mensajeVerificacion,
                                color = if (qrViewModel.esOffline) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (qrViewModel.seccionEvaluaciones.isNotBlank()) {
                            Text(
                                text = qrViewModel.seccionEvaluaciones,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
