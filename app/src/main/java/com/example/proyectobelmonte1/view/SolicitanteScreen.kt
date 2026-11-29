package com.example.proyectobelmonte1.view

import android.content.Context
import android.location.Address
import android.location.Geocoder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume

@Composable
fun SolicitanteScreen(
    navController: NavController,
    viajeViewModel: ViajeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pasajeroIdsInput by rememberSaveable { mutableStateOf("") }
    var busquedaPasajero by rememberSaveable { mutableStateOf("") }
    var fecha by rememberSaveable { mutableStateOf("") }
    var hora by rememberSaveable { mutableStateOf("") }
    var duracionMinutos by rememberSaveable { mutableStateOf("60") }
    var comunaOrigenIdInput by rememberSaveable { mutableStateOf("") }
    var origen by rememberSaveable { mutableStateOf("") }
    var comunaDestinoIdInput by rememberSaveable { mutableStateOf("") }
    var destino by rememberSaveable { mutableStateOf("") }
    var numeroVuelo by rememberSaveable { mutableStateOf("") }
    var mensajeLocal by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viajeViewModel.cargarDatos()
        viajeViewModel.cargarComunas()
    }

    LaunchedEffect(viajeViewModel.comunas) {
        if (comunaOrigenIdInput.isBlank() && viajeViewModel.comunas.isNotEmpty()) {
            comunaOrigenIdInput = viajeViewModel.comunas.first().idComuna.toString()
        }
        if (comunaDestinoIdInput.isBlank() && viajeViewModel.comunas.size >= 2) {
            comunaDestinoIdInput = viajeViewModel.comunas[1].idComuna.toString()
        } else if (comunaDestinoIdInput.isBlank() && viajeViewModel.comunas.isNotEmpty()) {
            comunaDestinoIdInput = viajeViewModel.comunas.first().idComuna.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "BELMONTE",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Solicitar un traslado",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Button(
            onClick = {
                viajeViewModel.limpiarEstado()
                authViewModel.cerrarSesion {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cerrar sesión")
        }

        Text(
            text = "Completa los datos para registrar tu solicitud de viaje.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    text = "Pasajeros (IDs registrados)",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = busquedaPasajero,
                        onValueChange = { busquedaPasajero = it },
                        label = { Text("Buscar pasajero por nombre") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = { viajeViewModel.buscarPasajeros("NOMBRE", busquedaPasajero) }
                    ) {
                        Text("Buscar")
                    }
                }

                if (viajeViewModel.pasajerosEncontrados.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        viajeViewModel.pasajerosEncontrados.take(5).forEach { p ->
                            OutlinedButton(
                                onClick = {
                                    val actuales = parsearIds(pasajeroIdsInput).toMutableSet()
                                    actuales.add(p.idPasajero)
                                    pasajeroIdsInput = actuales.joinToString(",")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ #${p.idPasajero} ${p.nombreCompleto.orEmpty()} (${p.empresa.orEmpty()})")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pasajeroIdsInput,
                    onValueChange = { pasajeroIdsInput = it },
                    label = { Text("IDs de pasajeros (ej.: 1, 2)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = fecha,
                    onValueChange = { fecha = it },
                    label = { Text("Fecha (AAAA-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hora,
                        onValueChange = { hora = it },
                        label = { Text("Hora (HH:MM)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = duracionMinutos,
                        onValueChange = { duracionMinutos = it },
                        label = { Text("Duración (min)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Origen y Destino",
                    style = MaterialTheme.typography.titleMedium
                )

                if (viajeViewModel.comunas.isNotEmpty()) {
                    Text(
                        text = "Comunas cargadas: ${viajeViewModel.comunas.size} (ej.: ${viajeViewModel.comunas.take(3).joinToString { "${it.idComuna}=${it.nombreComuna}" }})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = comunaOrigenIdInput,
                    onValueChange = { comunaOrigenIdInput = it },
                    label = { Text("ID Comuna de origen") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = origen,
                    onValueChange = { origen = it },
                    label = { Text("Dirección de origen") },
                    placeholder = { Text("Ej.: Av. Providencia 1234, Santiago") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = comunaDestinoIdInput,
                    onValueChange = { comunaDestinoIdInput = it },
                    label = { Text("ID Comuna de destino") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = destino,
                    onValueChange = { destino = it },
                    label = { Text("Dirección de destino") },
                    placeholder = { Text("Ej.: Aeropuerto Pudahuel, Santiago") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = numeroVuelo,
                    onValueChange = { numeroVuelo = it },
                    label = { Text("Número de vuelo (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Button(
                    onClick = {
                        val ids = parsearIds(pasajeroIdsInput)
                        val cOrigen = comunaOrigenIdInput.trim().toLongOrNull()
                        val cDestino = comunaDestinoIdInput.trim().toLongOrNull()
                        val minutos = duracionMinutos.trim().toLongOrNull()?.takeIf { it > 0 } ?: 60L
                        val fechasIso = construirFechasIsoConOffset(fecha.trim(), hora.trim(), minutos)

                        when {
                            ids.isEmpty() -> mensajeLocal = "Indica al menos un ID de pasajero válido."
                            cOrigen == null || cOrigen <= 0 || cDestino == null || cDestino <= 0 ->
                                mensajeLocal = "Indica IDs de comuna válidos para origen y destino."
                            origen.isBlank() || destino.isBlank() ->
                                mensajeLocal = "Completa las direcciones de origen y destino."
                            fechasIso == null ->
                                mensajeLocal = "Formato inválido. Usa Fecha AAAA-MM-DD y Hora HH:MM."
                            else -> {
                                scope.launch {
                                    mensajeLocal = "Buscando coordenadas opcionales..."
                                    val coordsOrigen = buscarCoordenadas(context, origen.trim())
                                    val coordsDestino = buscarCoordenadas(context, destino.trim())

                                    viajeViewModel.crearTraslado(
                                        comunaOrigenId = cOrigen,
                                        origenDireccion = origen.trim(),
                                        latOrigen = coordsOrigen?.first,
                                        lngOrigen = coordsOrigen?.second,
                                        comunaDestinoId = cDestino,
                                        destinoDireccion = destino.trim(),
                                        latDestino = coordsDestino?.first,
                                        lngDestino = coordsDestino?.second,
                                        fechaHoraViaje = fechasIso.first,
                                        fechaHoraTerminoEstimado = fechasIso.second,
                                        pasajeroIds = ids,
                                        numeroVuelo = numeroVuelo.trim().ifBlank { null },
                                        onSuccess = {
                                            pasajeroIdsInput = ""
                                            fecha = ""
                                            hora = ""
                                            origen = ""
                                            destino = ""
                                            numeroVuelo = ""
                                            mensajeLocal = ""
                                        }
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !viajeViewModel.cargando
                ) {
                    if (viajeViewModel.cargando) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Guardar y Enviar Solicitud")
                    }
                }

                val mensajeMostrar = mensajeLocal.ifBlank { viajeViewModel.mensaje }

                if (mensajeMostrar.isNotBlank()) {
                    Text(
                        text = mensajeMostrar,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Text(
            text = "Mis solicitudes",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        val lista = viajeViewModel.traslados

        if (lista.isEmpty() && viajeViewModel.viajesLocales.isEmpty()) {
            Text(
                text = "Todavía no tienes solicitudes guardadas.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (lista.isNotEmpty()) {
            lista.forEach { t ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${t.origen?.direccionSegura ?: "Origen"} → ${t.destino?.direccionSegura ?: "Destino"}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Pasajeros: ${t.resumenPasajeros}")
                        Text(text = "Fecha/Hora: ${t.fechaHoraViaje.orEmpty()}")
                        Text(
                            text = "Estado: ${t.estadoSeguro}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedButton(
                            onClick = { navController.navigate("${Routes.DETALLE_VIAJE}/${t.id}") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Historial y Detalle")
                        }
                    }
                }
            }
        } else {
            viajeViewModel.viajesLocales.forEach { v ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${v.origen} → ${v.destino}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Pasajeros: ${v.pasajero}")
                        Text(text = "Fecha: ${v.fecha} ${v.hora}")
                        Text(
                            text = "Estado: ${v.estado}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedButton(
                            onClick = { navController.navigate("${Routes.DETALLE_VIAJE}/${v.id}") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver Historial y Detalle")
                        }
                    }
                }
            }
        }
    }
}

private fun parsearIds(raw: String): List<Long> {
    return raw.split(",", ";", " ")
        .mapNotNull { it.trim().toLongOrNull() }
        .filter { it > 0 }
        .distinct()
}

private fun construirFechasIsoConOffset(
    fecha: String,
    hora: String,
    duracionMinutos: Long
): Pair<String, String>? {
    return try {
        val localDate = LocalDate.parse(fecha)
        val localTime = LocalTime.parse(hora)
        val inicio = LocalDateTime.of(localDate, localTime)
            .atZone(ZoneId.systemDefault())
            .toOffsetDateTime()
        val termino = inicio.plusMinutes(duracionMinutos)
        Pair(
            inicio.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            termino.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        )
    } catch (_: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private suspend fun buscarCoordenadas(
    context: Context,
    direccion: String
): Pair<Double, Double>? {
    if (!Geocoder.isPresent()) return null
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale("es", "CL"))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(
                        direccion,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                val first = addresses.firstOrNull()
                                if (continuation.isActive) {
                                    continuation.resume(first?.let { Pair(it.latitude, it.longitude) })
                                }
                            }
                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) continuation.resume(null)
                            }
                        }
                    )
                }
            } else {
                val list = geocoder.getFromLocationName(direccion, 1)
                list?.firstOrNull()?.let { Pair(it.latitude, it.longitude) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
