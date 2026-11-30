package com.example.proyectobelmonte1.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val BelmonteDarkColorScheme = darkColorScheme(
    primary = BelmonteVioleta,
    onPrimary = BelmonteTexto,
    secondary = BelmonteTurquesa,
    onSecondary = BelmonteFondo,
    tertiary = BelmonteTurquesa,
    background = BelmonteFondo,
    onBackground = BelmonteTexto,
    surface = BelmontePanel,
    onSurface = BelmonteTexto,
    onSurfaceVariant = BelmonteTextoSecundario
)

internal val BelmonteLightColorScheme = lightColorScheme(
    primary = BelmonteVioletaClaro,
    onPrimary = Color.White,
    secondary = BelmonteTurquesaClaro,
    onSecondary = Color.White,
    tertiary = BelmonteVioletaClaro,
    onTertiary = Color.White,
    background = BelmonteFondoClaro,
    onBackground = BelmonteTextoClaro,
    surface = BelmontePanelClaro,
    onSurface = BelmonteTextoClaro,
    surfaceVariant = BelmonteSuperficieVarianteClara,
    onSurfaceVariant = BelmonteTextoSecundarioClaro,
    outline = BelmonteContornoClaro,
    error = BelmonteErrorClaro,
    onError = Color.White
)

@Composable
fun ProyectoBelmonte1Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        BelmonteDarkColorScheme
    } else {
        BelmonteLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
