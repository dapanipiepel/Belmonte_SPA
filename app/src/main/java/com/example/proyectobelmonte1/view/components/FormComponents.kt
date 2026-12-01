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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.UbicacionRequestDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoRequest
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import java.text.Normalizer
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object FormHelpers {

    const val MAX_NUMERO_VUELO_LENGTH = 30
    const val MAX_COMUNA_LENGTH = 100
    const val MAX_TIPO_VEHICULO_LENGTH = 100
    const val MAX_MARCA_VEHICULO_LENGTH = 50
    const val MAX_MODELO_VEHICULO_LENGTH = 50

    private val whitespaceRegex = Regex("\\s+")
    private val diacriticsRegex = Regex("\\p{M}+")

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

    fun normalizarTextoCatalogo(valor: String?): String =
        valor?.trim()?.replace(whitespaceRegex, " ").orEmpty()

    private fun normalizarParaBusqueda(valor: String?): String {
        val limpio = normalizarTextoCatalogo(valor)
        if (limpio.isEmpty()) return ""
        val sinAcentos = Normalizer.normalize(limpio, Normalizer.Form.NFD)
            .replace(diacriticsRegex, "")
        return sinAcentos.lowercase(Locale.ROOT)
    }

    fun etiquetaTipoVehiculo(tipo: TipoVehiculoDto): String =
        normalizarTextoCatalogo(tipo.descripcion).ifBlank {
            normalizarTextoCatalogo(tipo.codigo).ifBlank { "Tipo #${tipo.id}" }
        }

    fun etiquetaSugerenciaTipoVehiculo(tipo: TipoVehiculoDto): String {
        val desc = normalizarTextoCatalogo(tipo.descripcion)
        val cod = normalizarTextoCatalogo(tipo.codigo)
        return when {
            desc.isNotBlank() && cod.isNotBlank() && !desc.equals(cod, ignoreCase = true) ->
                "$desc ($cod)"
            desc.isNotBlank() -> desc
            cod.isNotBlank() -> cod
            else -> "Tipo #${tipo.id}"
        }
    }

    fun <T> filtrarSugerenciasTexto(
        sugerencias: List<T>,
        consulta: String,
        textoPrincipal: (T) -> String,
        textoExtra: (T) -> String? = { null }
    ): List<T> {
        val q = normalizarParaBusqueda(consulta)
        if (q.isEmpty()) return sugerencias
        return sugerencias.filter { item ->
            normalizarParaBusqueda(textoPrincipal(item)).contains(q) ||
                normalizarParaBusqueda(textoExtra(item)).contains(q)
        }
    }

    /**
     * Filtra sugerencias de modelos respetando la marca escrita cuando existe coincidencia,
     * pero permitiendo escribir o elegir modelos incluso si la marca aún está vacía o es nueva.
     */
    fun sugerenciasModelosVehiculo(
        modelos: List<ModeloVehiculoDto>,
        marcas: List<MarcaVehiculoDto>,
        marcaTexto: String,
        modeloTexto: String
    ): List<ModeloVehiculoDto> {
        val marcaNorm = normalizarTextoCatalogo(marcaTexto)
        val candidatos = if (marcaNorm.isEmpty()) {
            modelos
        } else {
            val marcaExacta = marcas.firstOrNull {
                normalizarTextoCatalogo(it.nombre).equals(marcaNorm, ignoreCase = true)
            }
            if (marcaExacta != null) {
                modelos.filter { it.marcaId == marcaExacta.id }
            } else {
                val marcasCoincidentesIds = filtrarSugerenciasTexto(
                    sugerencias = marcas,
                    consulta = marcaNorm,
                    textoPrincipal = { it.nombre.orEmpty() }
                ).mapTo(mutableSetOf()) { it.id }

                if (marcasCoincidentesIds.isNotEmpty()) {
                    modelos.filter { it.marcaId in marcasCoincidentesIds }
                } else {
                    emptyList()
                }
            }
        }

        return filtrarSugerenciasTexto(
            sugerencias = candidatos,
            consulta = modeloTexto,
            textoPrincipal = { it.nombre.orEmpty() }
        )
    }

    /**
     * Construye el payload de [VehiculoRequest] alineado al contrato de vehiculos-service:
     * referencia por ID cuando el texto coincide con un catálogo existente y envía texto libre
     * (tipo / marca / modelo) para creación/resolución automática cuando es un valor nuevo.
     */
    fun construirVehiculoRequest(
        tipoTexto: String,
        marcaTexto: String,
        modeloTexto: String,
        tiposDisponibles: List<TipoVehiculoDto>,
        marcasDisponibles: List<MarcaVehiculoDto>,
        modelosDisponibles: List<ModeloVehiculoDto>,
        patente: String,
        anio: Int,
        color: String?,
        capacidadPasajeros: Int,
        activo: Boolean
    ): VehiculoRequest {
        val tipoNorm = normalizarTextoCatalogo(tipoTexto)
        val marcaNorm = normalizarTextoCatalogo(marcaTexto)
        val modeloNorm = normalizarTextoCatalogo(modeloTexto)

        val tipoExistente = tiposDisponibles.firstOrNull { t ->
            normalizarTextoCatalogo(t.descripcion).equals(tipoNorm, ignoreCase = true) ||
                (!t.codigo.isNullOrBlank() && normalizarTextoCatalogo(t.codigo).equals(tipoNorm, ignoreCase = true))
        }
        val marcaExistente = marcasDisponibles.firstOrNull { m ->
            normalizarTextoCatalogo(m.nombre).equals(marcaNorm, ignoreCase = true)
        }
        val modeloExistente = if (marcaExistente != null) {
            modelosDisponibles.firstOrNull { mo ->
                mo.marcaId == marcaExistente.id &&
                    normalizarTextoCatalogo(mo.nombre).equals(modeloNorm, ignoreCase = true)
            }
        } else {
            null
        }

        return VehiculoRequest(
            tipoId = tipoExistente?.id,
            tipo = if (tipoExistente == null) tipoNorm else null,
            marcaId = marcaExistente?.id,
            marca = if (marcaExistente == null) marcaNorm else null,
            modeloId = modeloExistente?.id,
            modelo = if (modeloExistente == null) modeloNorm else null,
            patente = patente.trim().uppercase(Locale.ROOT),
            anio = anio,
            color = normalizarTextoCatalogo(color).ifBlank { null },
            capacidadPasajeros = capacidadPasajeros,
            activo = activo
        )
    }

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

    fun sugerenciasComunas(
        comunas: List<ComunaDto>,
        consulta: String
    ): List<ComunaDto> = filtrarSugerenciasTexto(
        sugerencias = comunas,
        consulta = consulta,
        textoPrincipal = { it.nombreComuna },
        textoExtra = { it.nombreRegion }
    )

    /**
     * Construye [UbicacionRequestDto] alineado con el contrato de viajes-service:
     * referencia por [UbicacionRequestDto.comunaId] cuando coincide con una comuna existente
     * y envía [UbicacionRequestDto.comuna] normalizado para resolución/creación automática
     * cuando se ingresa una comuna nueva o la base está vacía.
     */
    fun construirUbicacionRequest(
        comunaTexto: String,
        comunasDisponibles: List<ComunaDto>,
        direccion: String,
        latitud: Double? = null,
        longitud: Double? = null,
        comunaIdPreferida: Long? = null
    ): UbicacionRequestDto {
        val comunaNorm = normalizarTextoCatalogo(comunaTexto)
        val dirNorm = direccion.trim()
        val coordsValidas = latitud != null && longitud != null

        val coincideConTexto: (ComunaDto) -> Boolean = { c ->
            normalizarTextoCatalogo(c.nombreComuna).equals(comunaNorm, ignoreCase = true) ||
                normalizarTextoCatalogo(etiquetaComuna(c)).equals(comunaNorm, ignoreCase = true)
        }

        val comunaExistente = comunaIdPreferida
            ?.let { idPref ->
                comunasDisponibles.firstOrNull { it.idComuna == idPref && coincideConTexto(it) }
            }
            ?: comunasDisponibles.firstOrNull(coincideConTexto)

        return UbicacionRequestDto(
            comunaId = comunaExistente?.idComuna,
            comuna = if (comunaExistente == null) comunaNorm else null,
            direccion = dirNorm,
            latitud = if (coordsValidas) latitud else null,
            longitud = if (coordsValidas) longitud else null
        )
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
fun <T> CampoTextoConSugerencias(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<T>,
    suggestionLabel: (T) -> String,
    onSelectSuggestion: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    maxLength: Int = 100,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    val showMenu = expanded && enabled && suggestions.isNotEmpty()

    ExposedDropdownMenuBox(
        expanded = showMenu,
        onExpandedChange = { shouldExpand ->
            expanded = enabled && suggestions.isNotEmpty() && shouldExpand
        },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { nuevo ->
                onValueChange(nuevo.take(maxLength))
                expanded = true
            },
            enabled = enabled,
            readOnly = false,
            label = { Text(label) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder) }
            } else {
                null
            },
            supportingText = if (!supportingText.isNullOrBlank()) {
                { Text(supportingText) }
            } else {
                null
            },
            trailingIcon = if (suggestions.isNotEmpty()) {
                { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showMenu) }
            } else {
                null
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .menuAnchor(
                    type = ExposedDropdownMenuAnchorType.PrimaryEditable,
                    enabled = enabled
                )
                .fillMaxWidth(),
            singleLine = true
        )

        ExposedDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { expanded = false }
        ) {
            suggestions.forEach { item ->
                DropdownMenuItem(
                    text = { Text(suggestionLabel(item)) },
                    onClick = {
                        onSelectSuggestion(item)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}

@Composable
fun EstadoSugerenciasComunas(
    comunasVacias: Boolean,
    cargandoComunas: Boolean,
    errorComunas: String?,
    habilitarReintento: Boolean,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        cargandoComunas -> {
            Text(
                text = "Cargando sugerencias de comunas en segundo plano. Puedes escribir la comuna libremente.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier
            )
        }
        !errorComunas.isNullOrBlank() -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "No se pudieron cargar las sugerencias de comunas; puedes escribir la comuna manualmente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onReintentar,
                    enabled = habilitarReintento
                ) {
                    Text("Reintentar")
                }
            }
        }
        comunasVacias -> {
            Text(
                text = "Sin comunas previas: escribe la comuna y se registrará automáticamente.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier
            )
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
