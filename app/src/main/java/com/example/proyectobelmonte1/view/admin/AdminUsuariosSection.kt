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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.view.components.BadgeReputacionConductor
import com.example.proyectobelmonte1.view.components.FormHelpers
import com.example.proyectobelmonte1.view.components.SelectorDropdown
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel

@Composable
fun AdminUsuariosSection(
    viewModel: AdminUsuariosViewModel,
    modoOffline: Boolean
) {
    var consulta by rememberSaveable { mutableStateOf("") }
    var mostrarAltaDirecta by rememberSaveable { mutableStateOf(false) }
    var mostrarCorreoPrueba by rememberSaveable { mutableStateOf(false) }
    var usuarioParaCambiarRol by remember { mutableStateOf<UsuarioAuthDto?>(null) }
    var usuarioParaAsignarEmpresa by remember { mutableStateOf<UsuarioAuthDto?>(null) }
    var usuarioAutoDesactivar by remember { mutableStateOf<UsuarioAuthDto?>(null) }

    LaunchedEffect(Unit) {
        viewModel.cargarUsuariosYRoles()
        viewModel.cargarEmpresasActivasParaAsignacion()
    }

    val offlineEfectivo = modoOffline || viewModel.modoOffline
    val usuariosFiltrados = remember(
        viewModel.usuarios,
        viewModel.empresasActivasCatalogo,
        viewModel.empresas,
        consulta
    ) {
        val q = consulta.trim().lowercase()
        if (q.isEmpty()) {
            viewModel.usuarios
        } else {
            viewModel.usuarios.filter { u ->
                val empresaLabel = viewModel.etiquetaEmpresa(u.empresaId)?.lowercase().orEmpty()
                (u.nombreCompleto ?: "").lowercase().contains(q) ||
                    (u.email ?: "").lowercase().contains(q) ||
                    (u.rol ?: "").lowercase().contains(q) ||
                    u.idUsuario.toString().contains(q) ||
                    (u.empresaId?.toString()?.contains(q) == true) ||
                    empresaLabel.contains(q)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Usuarios (${usuariosFiltrados.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = {
                    viewModel.cargarUsuariosYRoles()
                    viewModel.cargarEmpresasActivasParaAsignacion()
                },
                enabled = !viewModel.cargando
            ) {
                Text("Recargar")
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (viewModel.personas.isEmpty()) {
                        viewModel.cargarPersonas(soloSinUsuario = true, pagina = 0)
                    }
                    mostrarAltaDirecta = true
                },
                enabled = !viewModel.cargando && !offlineEfectivo,
                modifier = Modifier.weight(1f)
            ) {
                Text("Alta directa")
            }
            OutlinedButton(
                onClick = { mostrarCorreoPrueba = true },
                enabled = !viewModel.cargando && !offlineEfectivo,
                modifier = Modifier.weight(1f)
            ) {
                Text("Correo SMTP")
            }
        }

        OutlinedTextField(
            value = consulta,
            onValueChange = { consulta = it },
            label = { Text("Filtrar por nombre, correo, rol o empresa") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (usuariosFiltrados.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (viewModel.cargando) "Cargando usuarios..." else "No hay usuarios para mostrar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            usuariosFiltrados.forEach { usuario ->
                val esActual = viewModel.esUsuarioActual(usuario.idUsuario)
                TarjetaUsuarioAdmin(
                    usuario = usuario,
                    empresaAsignadaTexto = viewModel.etiquetaEmpresa(usuario.empresaId),
                    esUsuarioActual = esActual,
                    cargando = viewModel.cargando,
                    modoOffline = offlineEfectivo,
                    onToggleEstado = {
                        if (esActual && usuario.esActivo) {
                            usuarioAutoDesactivar = usuario
                        } else {
                            viewModel.cambiarEstadoUsuario(
                                usuarioId = usuario.idUsuario,
                                activo = !usuario.esActivo
                            )
                        }
                    },
                    onCambiarRol = { usuarioParaCambiarRol = usuario },
                    onAsignarEmpresa = {
                        if (viewModel.empresasActivasCatalogo.isEmpty() && !viewModel.cargandoEmpresasCatalogo) {
                            viewModel.cargarEmpresasActivasParaAsignacion()
                        }
                        usuarioParaAsignarEmpresa = usuario
                    },
                    onVerSesiones = { viewModel.cargarSesionesUsuario(usuario.idUsuario) }
                )
            }
        }
    }

    usuarioAutoDesactivar?.let { u ->
        AlertDialog(
            onDismissRequest = { usuarioAutoDesactivar = null },
            title = { Text("Confirmar auto-desactivación") },
            text = {
                Text(
                    "Estás a punto de desactivar tu propia cuenta administradora (${u.email ?: "#${u.idUsuario}"}). " +
                        "Esto revocará tu sesión actual inmediatamente y perderás acceso hasta que otro administrador la reactive."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        usuarioAutoDesactivar = null
                        viewModel.cambiarEstadoUsuario(
                            usuarioId = u.idUsuario,
                            activo = false,
                            confirmarAutoAccion = true
                        )
                    },
                    enabled = !viewModel.cargando && !offlineEfectivo
                ) {
                    Text("Desactivar mi cuenta")
                }
            },
            dismissButton = {
                TextButton(onClick = { usuarioAutoDesactivar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    usuarioParaCambiarRol?.let { u ->
        DialogoCambiarRolUsuario(
            usuario = u,
            esUsuarioActual = viewModel.esUsuarioActual(u.idUsuario),
            roles = viewModel.roles,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { usuarioParaCambiarRol = null },
            onConfirmar = { rolId, confirmado ->
                usuarioParaCambiarRol = null
                viewModel.cambiarRolUsuario(
                    usuarioId = u.idUsuario,
                    rolId = rolId,
                    confirmarAutoAccion = confirmado
                )
            }
        )
    }

    usuarioParaAsignarEmpresa?.let { u ->
        DialogoAsignarEmpresaUsuario(
            usuario = u,
            empresaActualTexto = viewModel.etiquetaEmpresa(u.empresaId),
            esUsuarioActual = viewModel.esUsuarioActual(u.idUsuario),
            empresasActivas = viewModel.empresasActivasCatalogo,
            cargandoEmpresas = viewModel.cargandoEmpresasCatalogo,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onRecargarEmpresas = { viewModel.cargarEmpresasActivasParaAsignacion() },
            onDismiss = { usuarioParaAsignarEmpresa = null },
            onGuardarEmpresa = { empresaId, onError ->
                viewModel.asignarEmpresaUsuario(
                    usuarioId = u.idUsuario,
                    empresaId = empresaId,
                    onSuccess = { usuarioParaAsignarEmpresa = null },
                    onError = onError
                )
            }
        )
    }

    if (viewModel.usuarioSesionesId != null) {
        val targetId = viewModel.usuarioSesionesId!!
        DialogoSesionesUsuarioAdmin(
            usuarioId = targetId,
            viewModel = viewModel,
            modoOffline = offlineEfectivo,
            onDismiss = { viewModel.cerrarSesionesUsuario() }
        )
    }

    if (mostrarAltaDirecta) {
        DialogoAltaUsuarioDirecto(
            personas = viewModel.personas,
            roles = viewModel.roles,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { mostrarAltaDirecta = false },
            onCrear = { personaId, rolId, password, activo, onError ->
                viewModel.crearUsuarioDirecto(
                    personaId = personaId,
                    rolId = rolId,
                    password = password,
                    activo = activo,
                    onSuccess = { mostrarAltaDirecta = false },
                    onError = onError
                )
            }
        )
    }

    if (mostrarCorreoPrueba) {
        DialogoCorreoPruebaSmtp(
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { mostrarCorreoPrueba = false },
            onEnviar = { email, onError ->
                viewModel.enviarCorreoPrueba(
                    email = email,
                    onSuccess = { mostrarCorreoPrueba = false },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun TarjetaUsuarioAdmin(
    usuario: UsuarioAuthDto,
    empresaAsignadaTexto: String?,
    esUsuarioActual: Boolean,
    cargando: Boolean,
    modoOffline: Boolean,
    onToggleEstado: () -> Unit,
    onCambiarRol: () -> Unit,
    onAsignarEmpresa: () -> Unit,
    onVerSesiones: () -> Unit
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
                    text = usuario.nombreCompleto?.takeIf { it.isNotBlank() } ?: "Usuario #${usuario.idUsuario}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(if (usuario.esActivo) "ACTIVO" else "INACTIVO") }
                )
            }

            Text(
                text = "${usuario.email ?: "Sin correo"} · Rol: ${usuario.rol ?: "-"} · Persona #${usuario.idPersona}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = if (empresaAsignadaTexto != null) {
                    "Empresa: $empresaAsignadaTexto"
                } else {
                    "Empresa: Sin asignar"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (empresaAsignadaTexto != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (empresaAsignadaTexto != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            if (usuario.rol.equals("CONDUCTOR", ignoreCase = true) &&
                usuario.promedioCalificacionConductor != null &&
                (usuario.totalEvaluacionesConductor ?: 0) > 0
            ) {
                BadgeReputacionConductor(
                    promedio = usuario.promedioCalificacionConductor,
                    totalEvaluaciones = usuario.totalEvaluacionesConductor
                )
            }

            if (esUsuarioActual) {
                Text(
                    text = "Tu cuenta actual (los cambios de rol/estado pueden revocar tu sesión).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleEstado,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (usuario.esActivo) "Desactivar" else "Activar")
                }
                OutlinedButton(
                    onClick = onCambiarRol,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cambiar rol")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAsignarEmpresa,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (usuario.empresaId != null) "Cambiar empresa" else "Asignar empresa")
                }
                TextButton(
                    onClick = onVerSesiones,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sesiones")
                }
            }
        }
    }
}

@Composable
private fun DialogoAsignarEmpresaUsuario(
    usuario: UsuarioAuthDto,
    empresaActualTexto: String?,
    esUsuarioActual: Boolean,
    empresasActivas: List<EmpresaResumenDto>,
    cargandoEmpresas: Boolean,
    cargando: Boolean,
    modoOffline: Boolean,
    onRecargarEmpresas: () -> Unit,
    onDismiss: () -> Unit,
    onGuardarEmpresa: (empresaId: Long?, onError: (String) -> Unit) -> Unit
) {
    var empresaSeleccionada by remember(empresasActivas, usuario) {
        mutableStateOf(
            empresasActivas.firstOrNull { it.idEmpresa == usuario.empresaId }
                ?: empresasActivas.firstOrNull()
        )
    }
    var errorLocal by rememberSaveable(usuario.idUsuario) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text("Empresa del usuario · #${usuario.idUsuario}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${usuario.nombreCompleto ?: usuario.email ?: "Usuario"} (${usuario.rol ?: "-"})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (empresaActualTexto != null) {
                        "Vinculación actual: $empresaActualTexto"
                    } else {
                        "Vinculación actual: Sin empresa asignada"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (esUsuarioActual) {
                    Text(
                        text = "Al guardar se sincronizará tu sesión actual para reflejar la empresa autorizada en pagos de facturas.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                SelectorDropdown(
                    label = "Empresa activa",
                    items = empresasActivas,
                    selectedItem = empresaSeleccionada,
                    itemLabel = { e -> "${e.razonSocial} (${e.rutEmpresa}) · #${e.idEmpresa}" },
                    onSelect = {
                        empresaSeleccionada = it
                        errorLocal = ""
                    },
                    emptyText = if (cargandoEmpresas) {
                        "Cargando empresas activas..."
                    } else {
                        "No hay empresas activas disponibles"
                    },
                    enabled = !cargando && !modoOffline
                )

                if (empresasActivas.isEmpty() && !cargandoEmpresas) {
                    TextButton(
                        onClick = onRecargarEmpresas,
                        enabled = !cargando && !modoOffline
                    ) {
                        Text("Recargar empresas activas")
                    }
                }

                if (usuario.empresaId != null) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = {
                            errorLocal = ""
                            onGuardarEmpresa(null) { err -> errorLocal = err }
                        },
                        enabled = !cargando && !modoOffline,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Desvincular empresa")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val destino = empresaSeleccionada ?: return@Button
                    errorLocal = ""
                    onGuardarEmpresa(destino.idEmpresa) { err -> errorLocal = err }
                },
                enabled = !cargando && !modoOffline && empresaSeleccionada != null
            ) {
                Text(if (cargando) "Guardando..." else "Asignar empresa")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !cargando
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DialogoCambiarRolUsuario(
    usuario: UsuarioAuthDto,
    esUsuarioActual: Boolean,
    roles: List<RolDto>,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onConfirmar: (rolId: Long, confirmarAutoAccion: Boolean) -> Unit
) {
    var rolSeleccionado by remember(roles, usuario) {
        mutableStateOf(
            roles.firstOrNull { it.nombreRol.equals(usuario.rol, ignoreCase = true) }
                ?: roles.firstOrNull()
        )
    }
    var confirmaRiesgoPropio by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar rol · #${usuario.idUsuario}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${usuario.nombreCompleto ?: usuario.email ?: "Usuario"} (rol actual: ${usuario.rol ?: "-"})",
                    style = MaterialTheme.typography.bodySmall
                )
                SelectorDropdown(
                    label = "Nuevo rol",
                    items = roles,
                    selectedItem = rolSeleccionado,
                    itemLabel = { r ->
                        val desc = r.descripcion?.takeIf { it.isNotBlank() }
                        if (desc != null) "${r.nombreVisible} — $desc" else r.nombreVisible
                    },
                    onSelect = { rolSeleccionado = it },
                    emptyText = "Sin roles cargados",
                    enabled = !cargando && !modoOffline
                )
                if (esUsuarioActual) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Confirmo cambiar mi propio rol (revocará mi sesión actual).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = confirmaRiesgoPropio,
                            onCheckedChange = { confirmaRiesgoPropio = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rol = rolSeleccionado ?: return@Button
                    onConfirmar(rol.idRol, esUsuarioActual && confirmaRiesgoPropio)
                },
                enabled = !cargando &&
                    !modoOffline &&
                    rolSeleccionado != null &&
                    (!esUsuarioActual || confirmaRiesgoPropio)
            ) {
                Text("Guardar rol")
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
private fun DialogoSesionesUsuarioAdmin(
    usuarioId: Long,
    viewModel: AdminUsuariosViewModel,
    modoOffline: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sesiones activas · Usuario #$usuarioId") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (viewModel.sesionesUsuarioSeleccionado.isEmpty()) {
                    Text(
                        text = if (viewModel.cargando) "Consultando sesiones..." else "Sin sesiones activas vigentes.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    viewModel.sesionesUsuarioSeleccionado.forEach { s ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sesión: ${s.sesionId.take(16)}...",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Inicio: ${FormHelpers.formatearFechaHoraLocal(s.fechaInicio)} · " +
                                    "Expira: ${FormHelpers.formatearFechaHoraLocal(s.fechaExpiracion)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { viewModel.revocarSesionUsuario(usuarioId, s.sesionId) },
                                enabled = !viewModel.cargando && !modoOffline
                            ) {
                                Text("Revocar sesión")
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.revocarTodasSesionesUsuario(usuarioId) },
                enabled = !viewModel.cargando && !modoOffline && viewModel.sesionesUsuarioSeleccionado.isNotEmpty()
            ) {
                Text("Revocar todas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun DialogoAltaUsuarioDirecto(
    personas: List<PersonaResumenDto>,
    roles: List<RolDto>,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onCrear: (personaId: Long, rolId: Long, password: String, activo: Boolean, onError: (String) -> Unit) -> Unit
) {
    var personaSeleccionada by remember(personas) { mutableStateOf(personas.firstOrNull()) }
    var personaIdManual by rememberSaveable { mutableStateOf("") }
    var rolSeleccionado by remember(roles) { mutableStateOf(roles.firstOrNull()) }
    var password by rememberSaveable { mutableStateOf("") }
    var activo by rememberSaveable { mutableStateOf(true) }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alta directa de usuario") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Requiere ALTA_DIRECTA_USUARIOS_HABILITADA=true en backend (si está deshabilitada devolverá 403).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (personas.isNotEmpty()) {
                    SelectorDropdown(
                        label = "Persona existente",
                        items = personas,
                        selectedItem = personaSeleccionada,
                        itemLabel = { p ->
                            "#${p.idPersona} · ${p.nombreCompleto ?: p.email ?: "Sin nombre"}"
                        },
                        onSelect = {
                            personaSeleccionada = it
                            personaIdManual = it.idPersona.toString()
                        },
                        enabled = !cargando && !modoOffline
                    )
                }
                OutlinedTextField(
                    value = personaIdManual.ifBlank { personaSeleccionada?.idPersona?.toString().orEmpty() },
                    onValueChange = {
                        personaIdManual = it.filter { ch -> ch.isDigit() }
                        errorLocal = ""
                    },
                    label = { Text("ID de persona") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SelectorDropdown(
                    label = "Rol",
                    items = roles,
                    selectedItem = rolSeleccionado,
                    itemLabel = { it.nombreVisible },
                    onSelect = { rolSeleccionado = it },
                    emptyText = "Sin roles disponibles",
                    enabled = !cargando && !modoOffline
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorLocal = ""
                    },
                    label = { Text("Contraseña inicial (8–72 bytes)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cuenta activa", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = activo, onCheckedChange = { activo = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pId = personaIdManual.toLongOrNull() ?: personaSeleccionada?.idPersona
                    val rId = rolSeleccionado?.idRol
                    when {
                        pId == null || pId <= 0L -> errorLocal = "Selecciona o ingresa un ID de persona válido."
                        rId == null -> errorLocal = "Selecciona un rol."
                        password.length < 8 || password.toByteArray(Charsets.UTF_8).size > 72 ->
                            errorLocal = "La contraseña debe tener entre 8 caracteres y 72 bytes UTF-8."
                        else -> onCrear(pId, rId, password, activo) { err -> errorLocal = err }
                    }
                },
                enabled = !cargando && !modoOffline
            ) {
                Text("Crear usuario")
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
private fun DialogoCorreoPruebaSmtp(
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onEnviar: (email: String, onError: (String) -> Unit) -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar correo de prueba SMTP") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorLocal = ""
                    },
                    label = { Text("Correo destinatario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onEnviar(email) { err -> errorLocal = err } },
                enabled = !cargando && !modoOffline && email.isNotBlank()
            ) {
                Text("Enviar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
