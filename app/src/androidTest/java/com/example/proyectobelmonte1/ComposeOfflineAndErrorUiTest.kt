package com.example.proyectobelmonte1

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyectobelmonte1.ui.theme.ProyectoBelmonte1Theme
import com.example.proyectobelmonte1.view.DialogoAltaVehiculo
import com.example.proyectobelmonte1.view.TarjetaViajeConductor
import com.example.proyectobelmonte1.view.components.BannerCacheOffline
import com.example.proyectobelmonte1.view.components.FormularioCancelarTrasladoInline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComposeOfflineAndErrorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tarjetaConductorEnModoOfflineBloqueaMutacionesYMantieneGpsYDetalle() {
        composeRule.setContent {
            ProyectoBelmonte1Theme {
                TarjetaViajeConductor(
                    trasladoId = 12L,
                    pasajero = "Pasajero Prueba",
                    origen = "Av. Providencia 1234",
                    latOrigen = -33.42,
                    lngOrigen = -70.61,
                    destino = "Aeropuerto SCL",
                    latDestino = -33.39,
                    lngDestino = -70.78,
                    fechaHora = "29/11/2026 09:00",
                    fechaTermino = "29/11/2026 10:00",
                    vehiculo = "ABCD12 · Hyundai Staria",
                    estado = "ASIGNADO",
                    numeroVuelo = "LA2401",
                    cargando = false,
                    modoOffline = true,
                    onCambiarEstado = { _, _ -> },
                    onCancelar = { _, _ -> },
                    onVerDetalle = {},
                    onVerQR = {}
                )
            }
        }

        composeRule.onNodeWithText("Sin conexión: iniciar, finalizar o cancelar requiere internet.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar Viaje").assertDoesNotExist()
        composeRule.onNodeWithText("Cancelar Viaje").assertDoesNotExist()
        composeRule.onNodeWithText("Navegar a punto de recogida").assertIsDisplayed()
        composeRule.onNodeWithText("Timeline y Detalle").assertIsDisplayed()
    }

    @Test
    fun bannerCacheOfflineMuestraAvisoYPermiteReintentarConexion() {
        var reintentos = 0

        composeRule.setContent {
            ProyectoBelmonte1Theme(darkTheme = false) {
                BannerCacheOffline(
                    visible = true,
                    texto = "Modo offline: mostrando caché local.",
                    onReintentar = { reintentos++ }
                )
            }
        }

        composeRule.onNodeWithText("Modo offline: mostrando caché local.").assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar conexión").assertIsDisplayed().performClick()
        assertEquals(1, reintentos)
    }

    @Test
    fun formularioCancelarInlineExigeMotivoObligatorioAntesDeConfirmar() {
        var motivoConfirmado = ""

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                FormularioCancelarTrasladoInline(
                    trasladoId = 20L,
                    cargando = false,
                    onConfirmar = { motivo, reset ->
                        motivoConfirmado = motivo
                        reset()
                    },
                    onVolver = {}
                )
            }
        }

        composeRule.onNodeWithText("Confirmar").assertIsNotEnabled()
        composeRule.onNodeWithText("Motivo obligatorio de cancelación")
            .performTextInput("Cambio de itinerario de vuelo")
        composeRule.onNodeWithText("Confirmar").assertIsEnabled().performClick()

        assertTrue(motivoConfirmado == "Cambio de itinerario de vuelo")
    }

    @Test
    fun dialogoAltaVehiculoSinCatalogosNoSeBloqueaYPermiteIngresoLibre() {
        var capturadoTipo = ""
        var capturadoMarca = ""
        var capturadoModelo = ""
        var capturadaPatente = ""

        composeRule.setContent {
            ProyectoBelmonte1Theme {
                DialogoAltaVehiculo(
                    tipos = emptyList(),
                    marcas = emptyList(),
                    modelos = emptyList(),
                    cargando = false,
                    cargandoSugerencias = false,
                    errorSugerencias = "Sin conexión al cargar tipos de vehículo.",
                    onDismiss = {},
                    onCrear = { tipo, marca, modelo, patente, _, _, _, _, _ ->
                        capturadoTipo = tipo
                        capturadoMarca = marca
                        capturadoModelo = modelo
                        capturadaPatente = patente
                    }
                )
            }
        }

        composeRule.onNodeWithText("Cargando tipos...").assertDoesNotExist()
        composeRule.onNodeWithText("Cargando marcas...").assertDoesNotExist()
        composeRule.onNodeWithText("Selecciona una marca primero").assertDoesNotExist()

        composeRule.onNodeWithText("Modelo").assertIsEnabled().performTextInput("Hiace GL")
        composeRule.onNodeWithText("Marca").assertIsEnabled().performTextInput("Toyota")
        composeRule.onNodeWithText("Tipo de vehículo").assertIsEnabled().performTextInput("Minibús Ejecutivo")
        composeRule.onNodeWithText("Patente (ej.: ABCD12)").performTextInput("abcd12")

        composeRule.onNodeWithText("Registrar").assertIsEnabled().performClick()

        assertEquals("Minibús Ejecutivo", capturadoTipo)
        assertEquals("Toyota", capturadoMarca)
        assertEquals("Hiace GL", capturadoModelo)
        assertEquals("ABCD12", capturadaPatente)
    }
}
