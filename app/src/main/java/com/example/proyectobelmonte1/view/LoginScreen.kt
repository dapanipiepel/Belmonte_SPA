package com.example.proyectobelmonte1.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.proyectobelmonte1.model.RolUsuario
import com.example.proyectobelmonte1.navigation.Routes
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.LoginViewModel

@Composable
fun LoginScreen(
    navController: NavController,
    loginViewModel: LoginViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val correo = loginViewModel.correo
    val contrasena = loginViewModel.contrasena
    val cargando = loginViewModel.cargando
    val errorMensaje = loginViewModel.errorMensaje
    val infoMensaje = loginViewModel.infoMensaje
    val avisoSesionExpirada by authViewModel.avisoSesionExpirada.collectAsState()

    var mostrarActivarDialog by rememberSaveable { mutableStateOf(false) }
    var mostrarRecuperarDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(infoMensaje) {
        if (!infoMensaje.isNullOrBlank()) {
            snackbarHostState.showSnackbar(infoMensaje)
            loginViewModel.limpiarInfoMensaje()
        }
    }

    LaunchedEffect(avisoSesionExpirada) {
        val aviso = avisoSesionExpirada
        if (!aviso.isNullOrBlank()) {
            snackbarHostState.showSnackbar(aviso)
            authViewModel.consumirAvisoSesionExpirada()
        }
    }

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
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "B",
                    color = Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "BELMONTE",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Transporte corporativo",
                color = MaterialTheme.colorScheme.secondary,
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.height(34.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                    .padding(22.dp)
            ) {
                Text(
                    text = "Bienvenido",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Ingresa a tu cuenta para continuar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Correo electrónico",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = correo,
                    onValueChange = { loginViewModel.actualizarCorreo(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("nombre@empresa.cl") },
                    singleLine = true,
                    enabled = !cargando,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                        unfocusedBorderColor = Color(0xFF444658),
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.secondary
                    )
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Contraseña",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = contrasena,
                    onValueChange = { loginViewModel.actualizarContrasena(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Ingresa tu contraseña") },
                    singleLine = true,
                    enabled = !cargando,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                        unfocusedBorderColor = Color(0xFF444658),
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.secondary
                    )
                )

                if (!errorMensaje.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = errorMensaje,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                Button(
                    onClick = {
                        loginViewModel.iniciarSesion { session ->
                            authViewModel.iniciarSesion(
                                email = session.email,
                                role = session.rol,
                                nombre = session.nombreCompleto
                            )
                            val destino = when (
                                try {
                                    RolUsuario.valueOf(session.rol.uppercase())
                                } catch (_: Exception) {
                                    null
                                }
                            ) {
                                RolUsuario.ADMINISTRADOR -> Routes.ADMINISTRADOR
                                RolUsuario.SOLICITANTE -> Routes.SOLICITANTE
                                RolUsuario.CONDUCTOR -> Routes.CONDUCTOR
                                null -> null
                            }
                            if (destino != null) {
                                navController.navigate(destino) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    },
                    enabled = !cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    if (cargando) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Iniciar sesión",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { mostrarActivarDialog = true },
                        enabled = !cargando
                    ) {
                        Text("Activar cuenta")
                    }
                    TextButton(
                        onClick = { mostrarRecuperarDialog = true },
                        enabled = !cargando
                    ) {
                        Text("Recuperar clave")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "El acceso requiere cuenta invitada y activada por un administrador.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "BELMONTE · TRANSPORTE SEGURO",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }

    if (mostrarActivarDialog) {
        DialogoActivarCuenta(
            cargando = loginViewModel.cargandoCuenta,
            onDismiss = { mostrarActivarDialog = false },
            onActivar = { token, password, onError ->
                loginViewModel.activarCuenta(
                    token = token,
                    password = password,
                    onExito = { mostrarActivarDialog = false },
                    onError = onError
                )
            }
        )
    }

    if (mostrarRecuperarDialog) {
        DialogoRecuperarPassword(
            correoInicial = correo,
            cargando = loginViewModel.cargandoCuenta,
            onDismiss = { mostrarRecuperarDialog = false },
            onSolicitarCodigo = { email, onExito, onError ->
                loginViewModel.solicitarRecuperacion(email, onExito, onError)
            },
            onCambiarPassword = { token, password, onError ->
                loginViewModel.cambiarPasswordRecuperacion(
                    token = token,
                    password = password,
                    onExito = { mostrarRecuperarDialog = false },
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun DialogoActivarCuenta(
    cargando: Boolean,
    onDismiss: () -> Unit,
    onActivar: (token: String, password: String, onError: (String) -> Unit) -> Unit
) {
    var token by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmar by rememberSaveable { mutableStateOf("") }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text("Activar cuenta invitada") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ingresa el token de invitación recibido por correo y define tu contraseña.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Token de invitación") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Nueva contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmar,
                    onValueChange = { confirmar = it },
                    label = { Text("Confirmar contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        token.isBlank() -> errorLocal = "Ingresa el token de invitación."
                        password.length < 8 -> errorLocal = "La contraseña debe tener al menos 8 caracteres."
                        password != confirmar -> errorLocal = "Las contraseñas no coinciden."
                        else -> {
                            errorLocal = ""
                            onActivar(token.trim(), password) { err -> errorLocal = err }
                        }
                    }
                },
                enabled = !cargando
            ) {
                Text("Activar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !cargando) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DialogoRecuperarPassword(
    correoInicial: String,
    cargando: Boolean,
    onDismiss: () -> Unit,
    onSolicitarCodigo: (email: String, onExito: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onCambiarPassword: (token: String, password: String, onError: (String) -> Unit) -> Unit
) {
    var pasoCambio by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf(correoInicial) }
    var token by rememberSaveable { mutableStateOf("") }
    var nuevaPassword by rememberSaveable { mutableStateOf("") }
    var confirmarPassword by rememberSaveable { mutableStateOf("") }
    var mensajePaso by rememberSaveable { mutableStateOf("") }
    var errorLocal by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        title = { Text(if (!pasoCambio) "Recuperar contraseña" else "Definir nueva contraseña") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mensajePaso.isNotBlank()) {
                    Text(
                        text = mensajePaso,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (!pasoCambio) {
                    Text(
                        text = "Ingresa tu correo corporativo para solicitar un token de recuperación.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Correo electrónico") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            errorLocal = ""
                            pasoCambio = true
                        },
                        enabled = !cargando
                    ) {
                        Text("Ya tengo un token de recuperación")
                    }
                } else {
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Token de recuperación") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nuevaPassword,
                        onValueChange = { nuevaPassword = it },
                        label = { Text("Nueva contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmarPassword,
                        onValueChange = { confirmarPassword = it },
                        label = { Text("Confirmar contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorLocal.isNotBlank()) {
                    Text(
                        text = errorLocal,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!pasoCambio) {
                        if (email.isBlank()) {
                            errorLocal = "Ingresa tu correo electrónico."
                        } else {
                            errorLocal = ""
                            onSolicitarCodigo(
                                email.trim(),
                                { msg ->
                                    mensajePaso = msg
                                    pasoCambio = true
                                },
                                { err -> errorLocal = err }
                            )
                        }
                    } else {
                        when {
                            token.isBlank() -> errorLocal = "Ingresa el token recibido."
                            nuevaPassword.length < 8 -> errorLocal = "La contraseña debe tener al menos 8 caracteres."
                            nuevaPassword != confirmarPassword -> errorLocal = "Las contraseñas no coinciden."
                            else -> {
                                errorLocal = ""
                                onCambiarPassword(token.trim(), nuevaPassword) { err -> errorLocal = err }
                            }
                        }
                    }
                },
                enabled = !cargando
            ) {
                Text(if (!pasoCambio) "Enviar solicitud" else "Actualizar clave")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !cargando) {
                Text("Cancelar")
            }
        }
    )
}
