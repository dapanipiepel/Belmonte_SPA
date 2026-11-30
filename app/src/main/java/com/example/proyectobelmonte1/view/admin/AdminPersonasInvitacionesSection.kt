package com.example.proyectobelmonte1.view.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.SelectorDropdown
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel

@Composable
fun AdminPersonasInvitacionesSection(
    viewModel: AdminUsuariosViewModel,
    modoOffline: Boolean
) {
    var queryPersonas by rememberSaveable { mutableStateOf(viewModel.personasFiltroQ) }
    var mostrarNuevaPersona by rememberSaveable { mutableStateOf(false) }
    var personaParaInvitar by remember { mutableStateOf<PersonaResumenDto?>(null) }

    LaunchedEffect(Unit) {
        viewModel.cargarCatalogosPersona()
        if (viewModel.roles.isEmpty()) {
            viewModel.cargarUsuariosYRoles()
        }
        viewModel.cargarPersonas(pagina = 0)
        viewModel.cargarInvitaciones()
    }

    val offlineEfectivo = modoOffline || viewModel.modoOffline

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- PERSONAS ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Personas (${viewModel.personasTotal})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = {
                    viewModel.cargarCatalogosPersona()
                    mostrarNuevaPersona = true
                },
                enabled = !viewModel.cargando && !offlineEfectivo
            ) {
                Text("+ Persona")
            }
        }

        if (offlineEfectivo) {
            Text(
                text = AdminUsuariosViewModel.MENSAJE_BLOQUEO_OFFLINE,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = queryPersonas,
                onValueChange = { queryPersonas = it },
                label = { Text("Buscar persona (nombre, correo o doc.)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    viewModel.cargarPersonas(
                        q = queryPersonas,
                        soloSinUsuario = viewModel.personasSoloSinUsuario,
                        pagina = 0
                    )
                },
                enabled = !viewModel.cargando
            ) {
                Text("Buscar")
            }
        }

        FilterChip(
            selected = viewModel.personasSoloSinUsuario,
            onClick = {
                viewModel.cargarPersonas(
                    q = queryPersonas,
                    soloSinUsuario = !viewModel.personasSoloSinUsuario,
                    pagina = 0
                )
            },
            label = { Text("Solo personas sin cuenta") }
        )

        if (viewModel.personas.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (viewModel.cargando) "Cargando personas..." else "No se encontraron personas.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            viewModel.personas.forEach { persona ->
                TarjetaPersonaResumen(
                    persona = persona,
                    cargando = viewModel.cargando,
                    modoOffline = offlineEfectivo,
                    onVerDetalle = { viewModel.cargarPersonaDetalle(persona.idPersona) },
                    onInvitar = { personaParaInvitar = persona },
                    onRevocarInvitaciones = { viewModel.revocarInvitacionesPersona(persona.idPersona) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.cargarPersonas(
                            q = queryPersonas,
                            soloSinUsuario = viewModel.personasSoloSinUsuario,
                            pagina = (viewModel.personasPagina - 1).coerceAtLeast(0)
                        )
                    },
                    enabled = !viewModel.cargando && viewModel.personasPagina > 0
                ) {
                    Text("Anterior")
                }
                Text(
                    text = "Pág. ${viewModel.personasPagina + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        viewModel.cargarPersonas(
                            q = queryPersonas,
                            soloSinUsuario = viewModel.personasSoloSinUsuario,
                            pagina = viewModel.personasPagina + 1
                        )
                    },
                    enabled = !viewModel.cargando && viewModel.personasHayMas
                ) {
                    Text("Siguiente")
                }
            }
        }

        HorizontalDivider()

        // --- INVITACIONES ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Invitaciones (${viewModel.invitaciones.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = { viewModel.cargarInvitaciones(personaId = null) },
                enabled = !viewModel.cargando
            ) {
                Text(if (viewModel.invitacionesFiltroPersonaId != null) "Ver todas" else "Recargar")
            }
        }

        if (viewModel.invitaciones.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (viewModel.cargando) "Cargando invitaciones..." else "No hay invitaciones registradas.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            viewModel.invitaciones.forEach { inv ->
                TarjetaInvitacionAdmin(
                    invitacion = inv,
                    cargando = viewModel.cargando,
                    modoOffline = offlineEfectivo,
                    onRevocar = { viewModel.revocarInvitacion(inv.idInvitacion) }
                )
            }
        }
    }

    viewModel.personaDetalleSeleccionada?.let { detalle ->
        DialogoDetallePersona(
            detalle = detalle,
            onDismiss = { viewModel.cerrarDetallePersona() }
        )
    }

    personaParaInvitar?.let { persona ->
        DialogoEmitirInvitacion(
            persona = persona,
            roles = viewModel.roles,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { personaParaInvitar = null },
            onEmitir = { rolId, onError ->
                viewModel.crearInvitacion(
                    personaId = persona.idPersona,
                    rolId = rolId,
                    onSuccess = { personaParaInvitar = null },
                    onError = onError
                )
            }
        )
    }

    if (mostrarNuevaPersona) {
        DialogoNuevaPersona(
            paises = viewModel.paises,
            tiposDocumento = viewModel.tiposDocumento,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { mostrarNuevaPersona = false },
            onCrear = { pais, tipoDoc, rutDni, nombre, telefono, email, onError ->
                viewModel.crearPersona(
                    pais = pais,
                    tipoDocumento = tipoDoc,
                    rutDni = rutDni,
                    nombreCompleto = nombre,
                    telefono = telefono,
                    email = email,
                    onSuccess = { mostrarNuevaPersona = false },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun TarjetaPersonaResumen(
    persona: PersonaResumenDto,
    cargando: Boolean,
    modoOffline: Boolean,
    onVerDetalle: () -> Unit,
    onInvitar: () -> Unit,
    onRevocarInvitaciones: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = persona.nombreCompleto?.takeIf { it.isNotBlank() } ?: "Persona #${persona.idPersona}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${persona.email ?: "Sin correo"} · Doc.: ${persona.documentoEnmascarado ?: "Oculto"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val metaDoc = listOfNotNull(persona.tipoDocumento, persona.paisDocumento).joinToString(" · ")
            if (metaDoc.isNotBlank()) {
                Text(
                    text = metaDoc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onVerDetalle,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Detalle")
                }
                Button(
                    onClick = onInvitar,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Invitar")
                }
                TextButton(
                    onClick = onRevocarInvitaciones,
                    enabled = !cargando && !modoOffline
                ) {
                    Text("Revocar inv.")
                }
            }
        }
    }
}

@Composable
private fun TarjetaInvitacionAdmin(
    invitacion: InvitacionDto,
    cargando: Boolean,
    modoOffline: Boolean,
    onRevocar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Invitación #${invitacion.idInvitacion} · ${invitacion.rol ?: "-"}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(invitacion.estadoNormalizado) }
                )
            }
            Text(
                text = "${invitacion.emailDestinatario ?: "Sin correo"} · Persona #${invitacion.personaId ?: "-"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Creada: ${FormHelpers.formatearFechaHoraLocal(invitacion.fechaCreacion)} · " +
                    "Expira: ${FormHelpers.formatearFechaHoraLocal(invitacion.fechaExpiracion)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (invitacion.esPendiente) {
                OutlinedButton(
                    onClick = onRevocar,
                    enabled = !cargando && !modoOffline
                ) {
                    Text("Revocar invitación")
                }
            }
        }
    }
}

@Composable
private fun DialogoDetallePersona(
    detalle: PersonaDetalleDto,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Persona #${detalle.idPersona}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nombre: ${detalle.nombreCompleto ?: "-"}")
                Text("Correo: ${detalle.email ?: "-"}")
                Text("Documento: ${detalle.rutDni ?: "-"}")
                Text("Teléfono: ${detalle.telefono ?: "-"}")
                detalle.tipoDocumentoNombre?.let { Text("Tipo doc.: $it") }
                detalle.paisDocumentoNombre?.let { Text("País doc.: $it") }
                detalle.fechaCreacion?.let {
                    Text("Registro: ${FormHelpers.formatearFechaHoraLocal(it)}")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun DialogoEmitirInvitacion(
    persona: PersonaResumenDto,
    roles: List<RolDto>,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onEmitir: (rolId: Long, onError: (String) -> Unit) -> Unit
) {
    var rolSeleccionado by remember(roles) { mutableStateOf(roles.firstOrNull()) }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emitir invitación") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Persona #${persona.idPersona}: ${persona.nombreCompleto ?: persona.email ?: "-"}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                SelectorDropdown(
                    label = "Rol asignado",
                    items = roles,
                    selectedItem = rolSeleccionado,
                    itemLabel = { it.nombreVisible },
                    onSelect = { rolSeleccionado = it },
                    emptyText = "Sin roles cargados",
                    enabled = !cargando && !modoOffline
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rol = rolSeleccionado
                    if (rol == null) {
                        errorLocal = "Selecciona un rol."
                    } else {
                        onEmitir(rol.idRol) { err -> errorLocal = err }
                    }
                },
                enabled = !cargando && !modoOffline && rolSeleccionado != null
            ) {
                Text("Enviar invitación")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DialogoNuevaPersona(
    paises: List<PaisDto>,
    tiposDocumento: List<TipoDocumentoDto>,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onCrear: (
        pais: PaisDto,
        tipoDocumento: TipoDocumentoDto,
        rutDni: String,
        nombreCompleto: String,
        telefono: String,
        email: String,
        onError: (String) -> Unit
    ) -> Unit
) {
    var paisSeleccionado by remember(paises) { mutableStateOf(paises.firstOrNull()) }
    var tipoDocSeleccionado by remember(tiposDocumento) { mutableStateOf(tiposDocumento.firstOrNull()) }
    var nombreCompleto by rememberSaveable { mutableStateOf("") }
    var rutDni by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar nueva persona") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                SelectorDropdown(
                    label = "País del documento",
                    items = paises,
                    selectedItem = paisSeleccionado,
                    itemLabel = { it.nombrePais },
                    onSelect = { paisSeleccionado = it },
                    emptyText = "Sin países cargados",
                    enabled = !cargando && !modoOffline
                )
                SelectorDropdown(
                    label = "Tipo de documento",
                    items = tiposDocumento,
                    selectedItem = tipoDocSeleccionado,
                    itemLabel = { td ->
                        val desc = td.descripcion?.takeIf { it.isNotBlank() }
                        if (desc != null) "${td.codigoTipo} — $desc" else td.codigoTipo
                    },
                    onSelect = { tipoDocSeleccionado = it },
                    emptyText = "Sin tipos de documento",
                    enabled = !cargando && !modoOffline
                )
                OutlinedTextField(
                    value = rutDni,
                    onValueChange = { rutDni = it; errorLocal = "" },
                    label = { Text("RUT / DNI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nombreCompleto,
                    onValueChange = { nombreCompleto = it; errorLocal = "" },
                    label = { Text("Nombre completo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it; errorLocal = "" },
                    label = { Text("Teléfono") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorLocal = "" },
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pais = paisSeleccionado
                    val tipo = tipoDocSeleccionado
                    when {
                        pais == null -> errorLocal = "Selecciona un país."
                        tipo == null -> errorLocal = "Selecciona un tipo de documento."
                        rutDni.isBlank() || nombreCompleto.isBlank() || email.isBlank() ->
                            errorLocal = "RUT/DNI, nombre completo y correo son obligatorios."
                        else -> onCrear(pais, tipo, rutDni, nombreCompleto, telefono, email) { err ->
                            errorLocal = err
                        }
                    }
                },
                enabled = !cargando && !modoOffline
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
