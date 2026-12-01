package com.example.proyectobelmonte1.view.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object FormHelpers {

    const val MAX_NUMERO_VUELO_LENGTH = 30

    private val fechaDisplayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val horaDisplayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val fechaHoraDisplayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    fun formatearFechaDisplay(fecha: LocalDate?): String =
        fecha?.format(fechaDisplayFormatter) ?: "Seleccionar fecha"

    fun formatearHoraDisplay(hora: LocalTime?): String =
        hora?.format(horaDisplayFormatter) ?: "Seleccionar hora"

    /**
     * Formatea una fecha ISO-8601 (UTC Z, offset ±HH:MM o local) a zona horaria local legible (dd/MM/yyyy HH:mm).
     */
    fun formatearFechaHoraLocal(
        iso: String?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val raw = iso?.trim().orEmpty()
        if (raw.isBlank()) return ""
        return try {
            OffsetDateTime.parse(raw)
                .atZoneSameInstant(zoneId)
                .format(fechaHoraDisplayFormatter)
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(raw).format(fechaHoraDisplayFormatter)
            } catch (_: Exception) {
                raw
            }
        }
    }

    /**
     * Convierte LocalDate a millis UTC (formato que espera Material3 DatePicker
     * para evitar desplazamientos de día en zonas horarias negativas como UTC-3).
     */
    fun localDateToPickerMillis(fecha: LocalDate): Long =
        fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /**
     * Convierte el valor en millis UTC entregado por Material3 DatePicker a LocalDate.
     */
    fun pickerMillisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    /**
     * Construye el par (fechaHoraViaje, fechaHoraTerminoEstimado) en formato ISO-8601 con offset.
     * Devuelve null si la duración no es positiva.
     */
    fun construirRangoIsoConOffset(
        fecha: LocalDate,
        hora: LocalTime,
        duracionMinutos: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<String, String>? {
        if (duracionMinutos <= 0L) return null
        val inicio = LocalDateTime.of(fecha, hora)
            .atZone(zoneId)
            .toOffsetDateTime()
        val termino = inicio.plusMinutes(duracionMinutos)
        return Pair(
            inicio.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            termino.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        )
    }

    /**
     * Parsea una fecha ISO-8601 (con offset, Z o local) a LocalDate y LocalTime en [zoneId].
     */
    fun parsearFechaHoraLocal(
        iso: String?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<LocalDate, LocalTime>? {
        val raw = iso?.trim().orEmpty()
        if (raw.isBlank()) return null
        return try {
            val zoned = OffsetDateTime.parse(raw).atZoneSameInstant(zoneId)
            Pair(zoned.toLocalDate(), zoned.toLocalTime().withSecond(0).withNano(0))
        } catch (_: Exception) {
            try {
                val local = LocalDateTime.parse(raw)
                Pair(local.toLocalDate(), local.toLocalTime().withSecond(0).withNano(0))
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Calcula la duración en minutos entre dos timestamps ISO-8601; usa [fallback] si no es válida.
     */
    fun calcularDuracionMinutos(
        inicioIso: String?,
        terminoIso: String?,
        fallback: Long = 60L
    ): Long {
        if (inicioIso.isNullOrBlank() || terminoIso.isNullOrBlank()) return fallback
        return try {
            val ini = OffsetDateTime.parse(inicioIso.trim())
            val fin = OffsetDateTime.parse(terminoIso.trim())
            val mins = Duration.between(ini, fin).toMinutes()
            if (mins > 0L) mins else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Sanitiza numeroVuelo para cumplir con el DTO (trim, null si vacío, longitud máxima 30).
     */
    fun sanitizarNumeroVuelo(raw: String?, maxLength: Int = MAX_NUMERO_VUELO_LENGTH): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return cleaned.take(maxLength)
    }

    /**
     * Mantiene [actual] si sigue presente en [idsDisponibles]; si no, usa [preferido]
     * si está disponible, o el primero de la lista. Resuelve la carga asíncrona de catálogos.
     */
    fun resolverIdSeleccionado(
        actual: Long?,
        idsDisponibles: List<Long>,
        preferido: Long? = null
    ): Long? {
        if (idsDisponibles.isEmpty()) return actual
        if (actual != null && actual in idsDisponibles) return actual
        if (preferido != null && preferido in idsDisponibles) return preferido
        return idsDisponibles.first()
    }

    fun filtrarConductoresActivos(usuarios: List<UsuarioAuthDto>): List<UsuarioAuthDto> =
        usuarios.filter { it.rol.equals("CONDUCTOR", ignoreCase = true) && it.activo == 1 }

    fun filtrarVehiculosActivos(vehiculos: List<VehiculoResponse>): List<VehiculoResponse> =
        vehiculos.filter { it.activo }

    fun filtrarModelosPorMarca(
        modelos: List<ModeloVehiculoDto>,
        marcaId: Long?
    ): List<ModeloVehiculoDto> =
        if (marcaId == null) modelos else modelos.filter { it.marcaId == marcaId }

    fun etiquetaConductor(conductor: ConductorDto): String {
        val nombre = conductor.nombreCompleto?.trim()?.ifBlank { null }
            ?: "Conductor"
        val base = "$nombre (#${conductor.usuarioId})"
        val reputacion = TrasladoUiRules.formatearReputacionConductor(
            promedio = conductor.promedioCalificacionConductor,
            totalEvaluaciones = conductor.totalEvaluacionesConductor
        )
        return if (reputacion != null) "$base · $reputacion" else base
    }

    fun etiquetaVehiculo(v: VehiculoResponse): String {
        val patente = v.patente?.trim().orEmpty().ifBlank { "#${v.id}" }
        val marcaModelo = listOfNotNull(
            v.marca?.trim()?.ifBlank { null },
            v.modelo?.trim()?.ifBlank { null }
        ).joinToString(" ")
        val cap = v.capacidadPasajeros?.let { "Cap: $it" } ?: "Cap: -"
        return if (marcaModelo.isNotBlank()) {
            "$patente · $marcaModelo ($cap)"
        } else {
            "$patente ($cap)"
        }
    }

    fun etiquetaComuna(c: ComunaDto): String {
        val region = c.nombreRegion?.trim()
        return if (!region.isNullOrBlank()) "${c.nombreComuna} ($region)" else c.nombreComuna
    }

    /**
     * Valida si la combinación de fecha y hora seleccionada es futura respecto al momento actual.
     * Devuelve mensaje de error claro si es inválida, o null si es válida.
     */
    fun validarFechaHoraFutura(
        fecha: LocalDate?,
        hora: LocalTime?,
        ahora: LocalDateTime = LocalDateTime.now(ZoneId.systemDefault())
    ): String? {
        if (fecha == null || hora == null) return null
        val hoy = ahora.toLocalDate()
        val seleccion = LocalDateTime.of(fecha, hora)

        if (fecha.isBefore(hoy)) {
            return "La fecha del viaje no puede ser un día pasado."
        }
        if (fecha == hoy && !seleccion.isAfter(ahora)) {
            return "Si el viaje es hoy, debes elegir una hora posterior a la actual (${ahora.format(horaDisplayFormatter)})."
        }
        return null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
object BloquearDiasPasadosSelectableDates : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = FormHelpers.pickerMillisToLocalDate(utcTimeMillis)
        val today = LocalDate.now(ZoneId.systemDefault())
        return !date.isBefore(today)
    }

    override fun isSelectableYear(year: Int): Boolean {
        return year >= LocalDate.now(ZoneId.systemDefault()).year
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectorDropdown(
    label: String,
    items: List<T>,
    selectedItem: T?,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Seleccionar...",
    emptyText: String = "Sin opciones disponibles",
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    val displayText = selectedItem?.let(itemLabel)
        ?: if (items.isEmpty()) emptyText else placeholder

    ExposedDropdownMenuBox(
        expanded = expanded && enabled && items.isNotEmpty(),
        onExpandedChange = {
            if (enabled && items.isNotEmpty()) {
                expanded = !expanded
            }
        },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled && items.isNotEmpty())
                .fillMaxWidth(),
            singleLine = true
        )

        ExposedDropdownMenu(
            expanded = expanded && enabled && items.isNotEmpty(),
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item)) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorFechaHoraRow(
    fechaSeleccionada: LocalDate?,
    horaSeleccionada: LocalTime?,
    onFechaChange: (LocalDate) -> Unit,
    onHoraChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorTexto: String? = null,
    mostrarErrorAutomatico: Boolean = true
) {
    var mostrarDatePicker by remember { mutableStateOf(false) }
    var mostrarTimePicker by remember { mutableStateOf(false) }

    val errorFechaHoraCalculado = remember(fechaSeleccionada, horaSeleccionada, mostrarErrorAutomatico) {
        if (mostrarErrorAutomatico) {
            FormHelpers.validarFechaHoraFutura(fechaSeleccionada, horaSeleccionada)
        } else {
            null
        }
    }
    val errorAMostrar = errorTexto?.ifBlank { null } ?: errorFechaHoraCalculado

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { mostrarDatePicker = true },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = "Fecha: ${FormHelpers.formatearFechaDisplay(fechaSeleccionada)}")
            }

            OutlinedButton(
                onClick = { mostrarTimePicker = true },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = "Hora: ${FormHelpers.formatearHoraDisplay(horaSeleccionada)}")
            }
        }

        if (!errorAMostrar.isNullOrBlank()) {
            Text(
                text = errorAMostrar,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }

    if (mostrarDatePicker) {
        val initialMillis = FormHelpers.localDateToPickerMillis(fechaSeleccionada ?: LocalDate.now())
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = BloquearDiasPasadosSelectableDates
        )
        DatePickerDialog(
            onDismissRequest = { mostrarDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onFechaChange(FormHelpers.pickerMillisToLocalDate(millis))
                        }
                        mostrarDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (mostrarTimePicker) {
        val horaInicial = horaSeleccionada ?: LocalTime.now().withSecond(0).withNano(0)
        val timePickerState = rememberTimePickerState(
            initialHour = horaInicial.hour,
            initialMinute = horaInicial.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { mostrarTimePicker = false },
            title = { Text("Seleccionar hora") },
            text = {
                Column(verticalArrangement = Arrangement.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onHoraChange(LocalTime.of(timePickerState.hour, timePickerState.minute))
                        mostrarTimePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarTimePicker = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
