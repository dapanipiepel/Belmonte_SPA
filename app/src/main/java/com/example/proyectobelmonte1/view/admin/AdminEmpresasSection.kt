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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel

@Composable
fun AdminEmpresasSection(
    viewModel: AdminUsuariosViewModel,
    modoOffline: Boolean
) {
    var queryEmpresas by rememberSaveable { mutableStateOf(viewModel.empresasFiltroQ) }
    var mostrarNuevaEmpresa by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.cargarEmpresas(soloActivas = viewModel.empresasSoloActivas, pagina = 0)
    }

    val offlineEfectivo = modoOffline || viewModel.modoOffline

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
                text = "Empresas (${viewModel.empresasTotal})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = { mostrarNuevaEmpresa = true },
                enabled = !viewModel.cargando && !offlineEfectivo
            ) {
                Text("+ Empresa")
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
                value = queryEmpresas,
                onValueChange = { queryEmpresas = it },
                label = { Text("Buscar por RUT o razón social") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    viewModel.cargarEmpresas(
                        q = queryEmpresas,
                        soloActivas = viewModel.empresasSoloActivas,
                        pagina = 0
                    )
                },
                enabled = !viewModel.cargando
            ) {
                Text("Buscar")
            }
        }

        FilterChip(
            selected = viewModel.empresasSoloActivas,
            onClick = {
                viewModel.cargarEmpresas(
                    q = queryEmpresas,
                    soloActivas = !viewModel.empresasSoloActivas,
                    pagina = 0
                )
            },
            label = { Text("Mostrar solo activas") }
        )

        if (viewModel.empresas.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (viewModel.cargando) "Cargando empresas..." else "No se encontraron empresas.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            viewModel.empresas.forEach { empresa ->
                TarjetaEmpresaAdmin(
                    empresa = empresa,
                    cargando = viewModel.cargando,
                    modoOffline = offlineEfectivo,
                    onVerEditar = { viewModel.cargarEmpresaDetalle(empresa.idEmpresa) },
                    onToggleEstado = {
                        viewModel.cambiarEstadoEmpresa(
                            empresaId = empresa.idEmpresa,
                            activa = !empresa.activa
                        )
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.cargarEmpresas(
                            q = queryEmpresas,
                            soloActivas = viewModel.empresasSoloActivas,
                            pagina = (viewModel.empresasPagina - 1).coerceAtLeast(0)
                        )
                    },
                    enabled = !viewModel.cargando && viewModel.empresasPagina > 0
                ) {
                    Text("Anterior")
                }
                Text(
                    text = "Pág. ${viewModel.empresasPagina + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        viewModel.cargarEmpresas(
                            q = queryEmpresas,
                            soloActivas = viewModel.empresasSoloActivas,
                            pagina = viewModel.empresasPagina + 1
                        )
                    },
                    enabled = !viewModel.cargando && viewModel.empresasHayMas
                ) {
                    Text("Siguiente")
                }
            }
        }
    }

    if (mostrarNuevaEmpresa) {
        DialogoFormularioEmpresa(
            titulo = "Nueva empresa",
            textoBoton = "Crear empresa",
            rutInicial = "",
            razonSocialInicial = "",
            telefonoInicial = "",
            emailInicial = "",
            edicionHabilitada = true,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { mostrarNuevaEmpresa = false },
            onGuardar = { rut, razon, tel, email, onError ->
                viewModel.crearEmpresa(
                    rutEmpresa = rut,
                    razonSocial = razon,
                    telefono = tel,
                    email = email,
                    onSuccess = { mostrarNuevaEmpresa = false },
                    onError = onError
                )
            }
        )
    }

    viewModel.empresaDetalleSeleccionada?.let { detalle ->
        DialogoDetalleEditarEmpresa(
            detalle = detalle,
            cargando = viewModel.cargando,
            modoOffline = offlineEfectivo,
            onDismiss = { viewModel.cerrarDetalleEmpresa() },
            onActualizar = { rut, razon, tel, email, onError ->
                viewModel.actualizarEmpresa(
                    empresaId = detalle.idEmpresa,
                    rutEmpresa = rut,
                    razonSocial = razon,
                    telefono = tel,
                    email = email,
                    onSuccess = { viewModel.cerrarDetalleEmpresa() },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun TarjetaEmpresaAdmin(
    empresa: EmpresaResumenDto,
    cargando: Boolean,
    modoOffline: Boolean,
    onVerEditar: () -> Unit,
    onToggleEstado: () -> Unit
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
                    text = empresa.razonSocial,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(if (empresa.activa) "ACTIVA" else "INACTIVA") }
                )
            }
            Text(
                text = "RUT: ${empresa.rutEmpresa} · ID #${empresa.idEmpresa}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onVerEditar,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (empresa.activa) "Detalle / Editar" else "Ver detalle")
                }
                OutlinedButton(
                    onClick = onToggleEstado,
                    enabled = !cargando && !modoOffline,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (empresa.activa) "Desactivar" else "Reactivar")
                }
            }
        }
    }
}

@Composable
private fun DialogoDetalleEditarEmpresa(
    detalle: EmpresaDetalleDto,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onActualizar: (rut: String, razonSocial: String, telefono: String?, email: String?, onError: (String) -> Unit) -> Unit
) {
    DialogoFormularioEmpresa(
        titulo = "Empresa #${detalle.idEmpresa}",
        textoBoton = "Guardar cambios",
        rutInicial = detalle.rutEmpresa,
        razonSocialInicial = detalle.razonSocial,
        telefonoInicial = detalle.telefono.orEmpty(),
        emailInicial = detalle.email.orEmpty(),
        edicionHabilitada = detalle.activa,
        avisoSoloLectura = if (!detalle.activa) {
            "Esta empresa está inactiva. Reactívala antes de editar sus datos (el backend rechaza edición con 409)."
        } else {
            null
        },
        cargando = cargando,
        modoOffline = modoOffline,
        onDismiss = onDismiss,
        onGuardar = onActualizar
    )
}

@Composable
private fun DialogoFormularioEmpresa(
    titulo: String,
    textoBoton: String,
    rutInicial: String,
    razonSocialInicial: String,
    telefonoInicial: String,
    emailInicial: String,
    edicionHabilitada: Boolean,
    avisoSoloLectura: String? = null,
    cargando: Boolean,
    modoOffline: Boolean,
    onDismiss: () -> Unit,
    onGuardar: (rut: String, razonSocial: String, telefono: String?, email: String?, onError: (String) -> Unit) -> Unit
) {
    var rutEmpresa by rememberSaveable(titulo, rutInicial) { mutableStateOf(rutInicial) }
    var razonSocial by rememberSaveable(titulo, razonSocialInicial) { mutableStateOf(razonSocialInicial) }
    var telefono by rememberSaveable(titulo, telefonoInicial) { mutableStateOf(telefonoInicial) }
    var email by rememberSaveable(titulo, emailInicial) { mutableStateOf(emailInicial) }
    var errorLocal by rememberSaveable(titulo) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titulo) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!avisoSoloLectura.isNullOrBlank()) {
                    Text(
                        text = avisoSoloLectura,
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = rutEmpresa,
                    onValueChange = { rutEmpresa = it; errorLocal = "" },
                    label = { Text("RUT empresa (ej. 76123456-7)") },
                    enabled = edicionHabilitada && !cargando && !modoOffline,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = razonSocial,
                    onValueChange = { razonSocial = it; errorLocal = "" },
                    label = { Text("Razón social") },
                    enabled = edicionHabilitada && !cargando && !modoOffline,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it; errorLocal = "" },
                    label = { Text("Teléfono (opcional)") },
                    enabled = edicionHabilitada && !cargando && !modoOffline,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorLocal = "" },
                    label = { Text("Correo electrónico (opcional)") },
                    enabled = edicionHabilitada && !cargando && !modoOffline,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (edicionHabilitada) {
                Button(
                    onClick = {
                        when {
                            rutEmpresa.isBlank() -> errorLocal = "El RUT de la empresa es obligatorio."
                            razonSocial.isBlank() -> errorLocal = "La razón social es obligatoria."
                            else -> onGuardar(rutEmpresa, razonSocial, telefono, email) { err ->
                                errorLocal = err
                            }
                        }
                    },
                    enabled = !cargando && !modoOffline
                ) {
                    Text(textoBoton)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
