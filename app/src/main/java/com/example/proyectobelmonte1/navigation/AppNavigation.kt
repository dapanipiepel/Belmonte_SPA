package com.example.proyectobelmonte1.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
    val userRole by resolvedAuthViewModel.userRole.collectAsState()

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
