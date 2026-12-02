package com.example.proyectobelmonte1.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.proyectobelmonte1.data.fcm.FcmNotificationEventBus
import com.example.proyectobelmonte1.data.fcm.NetworkConnectivityMonitor
import com.example.proyectobelmonte1.di.AppContainerProvider
import com.example.proyectobelmonte1.view.AdministradorScreen
import com.example.proyectobelmonte1.view.ConductorQRScreen
import com.example.proyectobelmonte1.view.ConductorScreen
import com.example.proyectobelmonte1.view.DetalleViajeScreen
import com.example.proyectobelmonte1.view.LoginScreen
import com.example.proyectobelmonte1.view.SolicitanteScreen
import com.example.proyectobelmonte1.view.SplashScreen
import com.example.proyectobelmonte1.viewmodel.AdminUsuariosViewModel
import com.example.proyectobelmonte1.viewmodel.AuthViewModel
import com.example.proyectobelmonte1.viewmodel.ViajeViewModel

@Composable
fun AppNavigation(
    authViewModel: AuthViewModel? = null,
    viajeViewModel: ViajeViewModel? = null,
    adminUsuariosViewModel: AdminUsuariosViewModel? = null
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModelFactory = remember(application) {
        AppContainerProvider.get(application).viewModelFactory(application)
    }
    val resolvedAuthViewModel = authViewModel ?: viewModel(factory = viewModelFactory)
    val resolvedViajeViewModel = viajeViewModel ?: viewModel(factory = viewModelFactory)
    val resolvedAdminUsuariosViewModel = adminUsuariosViewModel ?: viewModel(factory = viewModelFactory)
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current

    val userRole by resolvedAuthViewModel.userRole.collectAsState()
    val sessionState by resolvedAuthViewModel.sessionState.collectAsState()
    val navegacionPendiente by FcmNotificationEventBus.navegacionPendiente.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = navBackStackEntry?.destination?.route

    var primerResumeConsumido by remember { mutableStateOf(false) }
    var rutaAnterior by remember { mutableStateOf<String?>(null) }

    fun trasladoPrioritarioActual(): Long? {
        val entry = navController.currentBackStackEntry ?: return null
        val route = entry.destination.route.orEmpty()
        if (!route.startsWith(Routes.DETALLE_VIAJE) && !route.startsWith(Routes.CONDUCTOR_QR)) {
            return null
        }
        return entry.arguments?.getLong("viajeId")?.takeIf { it > 0L }
    }

    // Monitor de conectividad: al recuperar red, reintenta token FCM pendiente y reconcilia traslados.
    val connectivityMonitor = remember(application) {
        NetworkConnectivityMonitor(application)
    }
    DisposableEffect(connectivityMonitor) {
        connectivityMonitor.iniciar()
        onDispose { connectivityMonitor.detener() }
    }

    LaunchedEffect(connectivityMonitor, resolvedAuthViewModel, resolvedViajeViewModel) {
        connectivityMonitor.conectividadRecuperada.collect {
            if (resolvedAuthViewModel.sessionState.value?.esActiva == true) {
                resolvedAuthViewModel.sincronizarFcmToken(forzarConsultaFirebase = true)
                resolvedViajeViewModel.reconciliarTrasladosEnSegundoPlano(
                    trasladoPrioritarioId = trasladoPrioritarioActual()
                )
            }
        }
    }

    // Al volver a primer plano, reintenta token FCM pendiente y reconcilia estado autoritativo de traslados.
    DisposableEffect(lifecycleOwner, resolvedAuthViewModel, resolvedViajeViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (primerResumeConsumido && resolvedAuthViewModel.sessionState.value?.esActiva == true) {
                    resolvedAuthViewModel.sincronizarFcmToken(forzarConsultaFirebase = false)
                    val esperandoRetornoWebpay = resolvedViajeViewModel.pagoWebpayPendiente?.navegadorAbierto == true
                    if (!esperandoRetornoWebpay) {
                        resolvedViajeViewModel.reconciliarTrasladosEnSegundoPlano(
                            trasladoPrioritarioId = trasladoPrioritarioActual()
                        )
                    }
                }
                primerResumeConsumido = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Al volver desde Detalle o QR a una pantalla principal de perfil, refresca avisos y estado de cobro/evaluación.
    LaunchedEffect(rutaActual, sessionState?.idUsuario) {
        val previa = rutaAnterior
        rutaAnterior = rutaActual
        val esPantallaPrincipal = rutaActual == Routes.SOLICITANTE ||
            rutaActual == Routes.ADMINISTRADOR ||
            rutaActual == Routes.CONDUCTOR
        val veniaDePantallaSecundaria = previa != null &&
            (previa.startsWith(Routes.DETALLE_VIAJE) || previa.startsWith(Routes.CONDUCTOR_QR))
        if (esPantallaPrincipal && veniaDePantallaSecundaria && sessionState?.esActiva == true) {
            resolvedViajeViewModel.reconciliarTrasladosEnSegundoPlano()
        }
    }

    // Al recibir un push FCM con la app abierta, reconcilia inmediatamente el traslado afectado.
    LaunchedEffect(resolvedViajeViewModel) {
        FcmNotificationEventBus.mensajesRecibidos.collect { parsed ->
            if (resolvedAuthViewModel.sessionState.value?.esActiva == true) {
                resolvedViajeViewModel.reconciliarTrasladosEnSegundoPlano(
                    trasladoPrioritarioId = parsed.trasladoId ?: trasladoPrioritarioActual()
                )
            }
        }
    }

    // Al tocar una notificación navegable con sesión activa y fuera de Splash/Login, abre el traslado.
    LaunchedEffect(navegacionPendiente, sessionState, rutaActual) {
        if (navegacionPendiente == null) return@LaunchedEffect
        val sesionActiva = sessionState?.esActiva == true
        val enPantallaAutenticada = rutaActual != null &&
            rutaActual != Routes.SPLASH &&
            rutaActual != Routes.LOGIN

        if (sesionActiva && enPantallaAutenticada) {
            val consumido = FcmNotificationEventBus.consumirNavegacionPendiente() ?: return@LaunchedEffect
            resolvedViajeViewModel.registrarAvisoDesdeIntentSiCorresponde(consumido)
            val trasladoId = consumido.trasladoId
            if (trasladoId != null && trasladoId > 0L) {
                resolvedViajeViewModel.reconciliarTrasladosEnSegundoPlano(
                    trasladoPrioritarioId = trasladoId
                )
                navController.navigate("${Routes.DETALLE_VIAJE}/$trasladoId") {
                    launchSingleTop = true
                }
            }
        }
    }

    // Ante cualquier 401 en rutas protegidas, limpiar estado/caché (incluida PII admin) y volver a Login.
    LaunchedEffect(resolvedAuthViewModel) {
        resolvedAuthViewModel.sessionInvalidatedEvents.collect {
            resolvedViajeViewModel.limpiarEstado()
            resolvedAdminUsuariosViewModel.limpiarEstado()
            resolvedAuthViewModel.limpiarSesionLocal()
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(route = Routes.SPLASH) {
            SplashScreen(
                navController = navController,
                authViewModel = resolvedAuthViewModel
            )
        }

        composable(route = Routes.LOGIN) {
            LoginScreen(
                navController = navController,
                authViewModel = resolvedAuthViewModel
            )
        }

        composable(route = Routes.ADMINISTRADOR) {
            AdministradorScreen(
                viajeViewModel = resolvedViajeViewModel,
                navController = navController,
                authViewModel = resolvedAuthViewModel,
                adminUsuariosViewModel = resolvedAdminUsuariosViewModel
            )
        }

        composable(route = Routes.SOLICITANTE) {
            SolicitanteScreen(
                viajeViewModel = resolvedViajeViewModel,
                navController = navController,
                authViewModel = resolvedAuthViewModel
            )
        }

        composable(route = Routes.CONDUCTOR) {
            ConductorScreen(
                viajeViewModel = resolvedViajeViewModel,
                navController = navController,
                authViewModel = resolvedAuthViewModel,
                onAbrirDetalle = { viajeId ->
                    navController.navigate("${Routes.DETALLE_VIAJE}/$viajeId")
                }
            )
        }

        composable(
            route = "${Routes.DETALLE_VIAJE}/{viajeId}",
            arguments = listOf(
                navArgument("viajeId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val viajeId = backStackEntry.arguments?.getLong("viajeId") ?: -1L
            DetalleViajeScreen(
                viajeId = viajeId,
                viajeViewModel = resolvedViajeViewModel,
                navController = navController,
                userRole = userRole,
                onVolver = { navController.popBackStack() }
            )
        }

        composable(
            route = "${Routes.CONDUCTOR_QR}/{viajeId}",
            arguments = listOf(
                navArgument("viajeId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val viajeId = backStackEntry.arguments?.getLong("viajeId") ?: -1L
            ConductorQRScreen(
                viajeId = viajeId,
                navController = navController,
                onVolver = { navController.popBackStack() },
                authViewModel = resolvedAuthViewModel
            )
        }
    }
}
