package com.example.proyectobelmonte1

import com.example.proyectobelmonte1.data.remote.dto.ComunaDto
import com.example.proyectobelmonte1.data.remote.dto.ConductorDto
import com.example.proyectobelmonte1.data.remote.dto.MarcaVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.ModeloVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.TipoVehiculoDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.data.remote.dto.VehiculoResponse
import com.example.proyectobelmonte1.data.session.UserSession
import com.example.proyectobelmonte1.view.components.FormHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class FormHelpersTest {

    @Test
    fun resuelveIdSeleccionadoCuandoCatalogoLlegaDespuesDeLosTraslados() {
        // Estado inicial sin catálogos -> queda null
        assertNull(FormHelpers.resolverIdSeleccionado(actual = null, idsDisponibles = emptyList()))

        // Llegan los catálogos -> preselecciona preferido si existe, si no el primero
        assertEquals(8L, FormHelpers.resolverIdSeleccionado(actual = null, idsDisponibles = listOf(8L, 9L)))
        assertEquals(9L, FormHelpers.resolverIdSeleccionado(actual = null, idsDisponibles = listOf(8L, 9L), preferido = 9L))

        // Conserva selección manual válida del usuario
        assertEquals(9L, FormHelpers.resolverIdSeleccionado(actual = 9L, idsDisponibles = listOf(8L, 9L), preferido = 8L))

        // Si el elemento seleccionado deja de existir (ej. vehículo desactivado), cae al preferido o al primero activo
        assertEquals(10L, FormHelpers.resolverIdSeleccionado(actual = 2L, idsDisponibles = listOf(10L, 11L)))
    }

    @Test
    fun construyeRangoIsoConOffsetYValidaDuracionPositiva() {
        val zone = ZoneOffset.ofHours(-3)
        val rango = FormHelpers.construirRangoIsoConOffset(
            fecha = LocalDate.of(2026, 11, 29),
            hora = LocalTime.of(14, 30),
            duracionMinutos = 90L,
            zoneId = zone
        )
        assertEquals("2026-11-29T14:30:00-03:00", rango?.first)
        assertEquals("2026-11-29T16:00:00-03:00", rango?.second)

        assertNull(
            FormHelpers.construirRangoIsoConOffset(
                fecha = LocalDate.of(2026, 11, 29),
                hora = LocalTime.of(14, 30),
                duracionMinutos = 0L,
                zoneId = zone
            )
        )
    }

    @Test
    fun conversionDatePickerUtcNoDesplazaFecha() {
        val fecha = LocalDate.of(2026, 11, 29)
        val millis = FormHelpers.localDateToPickerMillis(fecha)
        assertEquals(fecha, FormHelpers.pickerMillisToLocalDate(millis))
    }

    @Test
    fun parseaFechaHoraLocalYCalculaDuracion() {
        val zone = ZoneOffset.ofHours(-3)
        val parsed = FormHelpers.parsearFechaHoraLocal("2026-11-29T17:15:00Z", zone)
        assertEquals(LocalDate.of(2026, 11, 29), parsed?.first)
        assertEquals(LocalTime.of(14, 15), parsed?.second)

        val duracion = FormHelpers.calcularDuracionMinutos(
            inicioIso = "2026-11-29T17:15:00Z",
            terminoIso = "2026-11-29T18:45:00Z"
        )
        assertEquals(90L, duracion)
    }

    @Test
    fun sanitizaNumeroVueloSegunContrato() {
        assertNull(FormHelpers.sanitizarNumeroVuelo(null))
        assertNull(FormHelpers.sanitizarNumeroVuelo("   "))
        assertEquals("LA100", FormHelpers.sanitizarNumeroVuelo("  LA100  "))
        val largo = "A".repeat(50)
        assertEquals(30, FormHelpers.sanitizarNumeroVuelo(largo)?.length)
    }

    @Test
    fun filtraConductoresActivosVehiculosActivosYModelosPorMarca() {
        val usuarios = listOf(
            UsuarioAuthDto(1L, 1L, "Admin", "a@b.cl", "ADMINISTRADOR", 1),
            UsuarioAuthDto(8L, 8L, "Conductor Activo", "c1@b.cl", "CONDUCTOR", 1),
            UsuarioAuthDto(9L, 9L, "Conductor Inactivo", "c2@b.cl", "CONDUCTOR", 0)
        )
        val conductores = FormHelpers.filtrarConductoresActivos(usuarios)
        assertEquals(listOf(8L), conductores.map { it.idUsuario })
        assertEquals(
            "Conductor Activo (#8)",
            FormHelpers.etiquetaConductor(ConductorDto(usuarioId = 8L, nombreCompleto = "Conductor Activo"))
        )
        assertEquals(
            "Conductor (#12)",
            FormHelpers.etiquetaConductor(ConductorDto(usuarioId = 12L, nombreCompleto = "   "))
        )

        val vehiculos = listOf(
            VehiculoResponse(1L, marca = "Toyota", modelo = "Corolla", patente = "ABCD12", capacidadPasajeros = 4, activo = true),
            VehiculoResponse(2L, marca = "Mercedes-Benz", modelo = "Vito", patente = "EFGH34", capacidadPasajeros = 8, activo = false)
        )
        val activos = FormHelpers.filtrarVehiculosActivos(vehiculos)
        assertEquals(listOf(1L), activos.map { it.id })
        val etiqueta = FormHelpers.etiquetaVehiculo(activos.first())
        assertTrue(etiqueta.contains("ABCD12"))
        assertTrue(etiqueta.contains("Toyota Corolla"))
        assertTrue(etiqueta.contains("Cap: 4"))

        val modelos = listOf(
            ModeloVehiculoDto(1L, 10L, "Corolla"),
            ModeloVehiculoDto(2L, 20L, "Vito")
        )
        assertEquals(listOf(1L), FormHelpers.filtrarModelosPorMarca(modelos, 10L).map { it.id })
    }

    @Test
    fun formateaFechaHoraLocalDesdeUtcYOffset() {
        val cl = ZoneOffset.ofHours(-3)
        assertEquals("29/11/2026 06:08", FormHelpers.formatearFechaHoraLocal("2026-11-29T09:08:40Z", cl))
        assertEquals("29/11/2026 14:30", FormHelpers.formatearFechaHoraLocal("2026-11-29T14:30:00-03:00", cl))
        assertEquals("texto-no-iso", FormHelpers.formatearFechaHoraLocal("texto-no-iso", cl))
        assertEquals("", FormHelpers.formatearFechaHoraLocal("  ", cl))
    }

    @Test
    fun validaFechaHoraFuturaCorrectamente() {
        val ahora = java.time.LocalDateTime.of(2026, 11, 29, 14, 30, 0)
        val hoy = ahora.toLocalDate()

        // 1. Fecha pasada (ayer) -> Error
        val errorPasado = FormHelpers.validarFechaHoraFutura(
            fecha = hoy.minusDays(1),
            hora = LocalTime.of(15, 0),
            ahora = ahora
        )
        assertTrue(errorPasado != null && errorPasado.contains("día pasado"))

        // 2. Fecha hoy, hora igual a la actual (14:30) -> Error
        val errorHoraActual = FormHelpers.validarFechaHoraFutura(
            fecha = hoy,
            hora = LocalTime.of(14, 30),
            ahora = ahora
        )
        assertTrue(errorHoraActual != null && errorHoraActual.contains("posterior a la actual"))

        // 3. Fecha hoy, hora anterior a la actual (14:00) -> Error
        val errorHoraPasada = FormHelpers.validarFechaHoraFutura(
            fecha = hoy,
            hora = LocalTime.of(14, 0),
            ahora = ahora
        )
        assertTrue(errorHoraPasada != null && errorHoraPasada.contains("posterior a la actual"))

        // 4. Fecha hoy, hora posterior a la actual (15:00) -> Válida (null)
        val okHoyHoraFutura = FormHelpers.validarFechaHoraFutura(
            fecha = hoy,
            hora = LocalTime.of(15, 0),
            ahora = ahora
        )
        assertNull(okHoyHoraFutura)

        // 5. Fecha futura (mañana) -> Válida (null)
        val okManana = FormHelpers.validarFechaHoraFutura(
            fecha = hoy.plusDays(1),
            hora = LocalTime.of(9, 0),
            ahora = ahora
        )
        assertNull(okManana)
    }

    @Test
    fun userSessionEvaluaExpiracionYNecesidadDeRenovacion() {
        val ahora = 1_800_000_000_000L
        val cuatroHoras = 4L * 60L * 60L * 1_000L
        val unaHora = 60L * 60L * 1_000L

        val vigente = UserSession(
            accessToken = "tok",
            expiresAtEpochMillis = ahora + cuatroHoras,
            idUsuario = 6L,
            idPersona = 6L,
            nombreCompleto = "Admin",
            email = "admin@belmonte.cl",
            rol = "ADMINISTRADOR",
            activo = 1
        )
        assertFalse(vigente.estaExpirada(ahora))
        assertFalse(vigente.necesitaRenovacion(ahora))

        val proxima = vigente.copy(expiresAtEpochMillis = ahora + unaHora)
        assertFalse(proxima.estaExpirada(ahora))
        assertTrue(proxima.necesitaRenovacion(ahora))

        val expirada = vigente.copy(expiresAtEpochMillis = ahora - 1_000L)
        assertTrue(expirada.estaExpirada(ahora))
        assertTrue(expirada.necesitaRenovacion(ahora))
    }

    @Test
    fun construyeVehiculoRequestConTextoLibreYCatalogosExistentes() {
        val tipos = listOf(TipoVehiculoDto(1L, "MINIBUS", "Minibús Ejecutivo"))
        val marcas = listOf(MarcaVehiculoDto(10L, "Toyota"))
        val modelos = listOf(ModeloVehiculoDto(100L, 10L, "Hiace GL"))

        // 1. Demo en blanco: sin catálogos previos -> envía texto libre normalizado
        val reqNuevo = FormHelpers.construirVehiculoRequest(
            tipoTexto = "  Minibús   Ejecutivo ",
            marcaTexto = "  Toyota ",
            modeloTexto = " Hiace  GL ",
            tiposDisponibles = emptyList(),
            marcasDisponibles = emptyList(),
            modelosDisponibles = emptyList(),
            patente = " abcd12 ",
            anio = 2025,
            color = "  Blanco  ",
            capacidadPasajeros = 12,
            activo = true
        )
        assertNull(reqNuevo.tipoId)
        assertEquals("Minibús Ejecutivo", reqNuevo.tipo)
        assertNull(reqNuevo.marcaId)
        assertEquals("Toyota", reqNuevo.marca)
        assertNull(reqNuevo.modeloId)
        assertEquals("Hiace GL", reqNuevo.modelo)
        assertEquals("ABCD12", reqNuevo.patente)
        assertEquals("Blanco", reqNuevo.color)

        // 2. Coincidencia exacta normalizada -> referencia por IDs
        val reqExistente = FormHelpers.construirVehiculoRequest(
            tipoTexto = "minibús ejecutivo",
            marcaTexto = "TOYOTA",
            modeloTexto = "hiace gl",
            tiposDisponibles = tipos,
            marcasDisponibles = marcas,
            modelosDisponibles = modelos,
            patente = "EFGH34",
            anio = 2026,
            color = "   ",
            capacidadPasajeros = 14,
            activo = true
        )
        assertEquals(1L, reqExistente.tipoId)
        assertNull(reqExistente.tipo)
        assertEquals(10L, reqExistente.marcaId)
        assertNull(reqExistente.marca)
        assertEquals(100L, reqExistente.modeloId)
        assertNull(reqExistente.modelo)
        assertNull(reqExistente.color)

        // 3. Marca existente con modelo nuevo -> marcaId + modelo texto
        val reqModeloNuevo = FormHelpers.construirVehiculoRequest(
            tipoTexto = "MINIBUS",
            marcaTexto = "Toyota",
            modeloTexto = "Coaster",
            tiposDisponibles = tipos,
            marcasDisponibles = marcas,
            modelosDisponibles = modelos,
            patente = "IJKL56",
            anio = 2025,
            color = null,
            capacidadPasajeros = 24,
            activo = true
        )
        assertEquals(1L, reqModeloNuevo.tipoId)
        assertEquals(10L, reqModeloNuevo.marcaId)
        assertNull(reqModeloNuevo.modeloId)
        assertEquals("Coaster", reqModeloNuevo.modelo)

        // 4. Marca nueva con nombre de modelo igual a otra marca -> no reutiliza modeloId ajeno
        val reqMarcaNueva = FormHelpers.construirVehiculoRequest(
            tipoTexto = "Van",
            marcaTexto = "Hyundai",
            modeloTexto = "Hiace GL",
            tiposDisponibles = tipos,
            marcasDisponibles = marcas,
            modelosDisponibles = modelos,
            patente = "MNOP78",
            anio = 2025,
            color = "Gris",
            capacidadPasajeros = 9,
            activo = false
        )
        assertNull(reqMarcaNueva.tipoId)
        assertEquals("Van", reqMarcaNueva.tipo)
        assertNull(reqMarcaNueva.marcaId)
        assertEquals("Hyundai", reqMarcaNueva.marca)
        assertNull(reqMarcaNueva.modeloId)
        assertEquals("Hiace GL", reqMarcaNueva.modelo)
        assertEquals(false, reqMarcaNueva.activo)
    }

    @Test
    fun filtraSugerenciasTextoYModelosSinBloquearCuandoMarcaEstaVaciaONueva() {
        val tipos = listOf(
            TipoVehiculoDto(1L, "MINIBUS", "Minibús Ejecutivo"),
            TipoVehiculoDto(2L, "SEDAN", "Sedán")
        )
        val marcas = listOf(
            MarcaVehiculoDto(10L, "Toyota"),
            MarcaVehiculoDto(20L, "Mercedes-Benz")
        )
        val modelos = listOf(
            ModeloVehiculoDto(1L, 10L, "Hiace"),
            ModeloVehiculoDto(2L, 10L, "Coaster"),
            ModeloVehiculoDto(3L, 20L, "Sprinter")
        )

        // Filtrado insensible a mayúsculas y tildes
        val filtradosSinTilde = FormHelpers.filtrarSugerenciasTexto(
            sugerencias = tipos,
            consulta = "minibus",
            textoPrincipal = { FormHelpers.etiquetaTipoVehiculo(it) },
            textoExtra = { it.codigo }
        )
        assertEquals(listOf(1L), filtradosSinTilde.map { it.id })

        // Sin marca escrita -> devuelve todos los modelos disponibles (no bloquea)
        val sinMarca = FormHelpers.sugerenciasModelosVehiculo(modelos, marcas, "", "")
        assertEquals(listOf(1L, 2L, 3L), sinMarca.map { it.id })

        // Con marca existente -> filtra modelos de esa marca
        val marcaToyota = FormHelpers.sugerenciasModelosVehiculo(modelos, marcas, "Toyota", "hi")
        assertEquals(listOf(1L), marcaToyota.map { it.id })

        // Con marca nueva -> sin sugerencias cruzadas de otra marca, permitiendo escribir libremente
        val marcaNueva = FormHelpers.sugerenciasModelosVehiculo(modelos, marcas, "BYD", "Dolphin")
        assertTrue(marcaNueva.isEmpty())
    }

    @Test
    fun construyeUbicacionRequestConComunaLibreYComunasExistentes() {
        val comunas = listOf(
            ComunaDto(15L, "Providencia", 1L, "Metropolitana", 1L),
            ComunaDto(22L, "Ñuñoa", 1L, "Metropolitana", 1L),
            ComunaDto(30L, "Viña del Mar", 2L, "Valparaíso", 1L)
        )

        // 1. Base en blanco -> envía nombre de comuna normalizado sin comunaId
        val reqNuevaBaseVacia = FormHelpers.construirUbicacionRequest(
            comunaTexto = "  Las   Condes  ",
            comunasDisponibles = emptyList(),
            direccion = "  Av. Apoquindo 4500  ",
            latitud = -33.41,
            longitud = -70.58
        )
        assertNull(reqNuevaBaseVacia.comunaId)
        assertEquals("Las Condes", reqNuevaBaseVacia.comuna)
        assertEquals("Av. Apoquindo 4500", reqNuevaBaseVacia.direccion)
        assertEquals(-33.41, reqNuevaBaseVacia.latitud)
        assertEquals(-70.58, reqNuevaBaseVacia.longitud)

        // 2. Coincidencia exacta normalizada (insensible a mayúsculas) -> referencia por comunaId
        val reqExistente = FormHelpers.construirUbicacionRequest(
            comunaTexto = "  providencia ",
            comunasDisponibles = comunas,
            direccion = "Av. Providencia 1234",
            latitud = -33.42,
            longitud = null // coordenadas incompletas se omiten
        )
        assertEquals(15L, reqExistente.comunaId)
        assertNull(reqExistente.comuna)
        assertNull(reqExistente.latitud)
        assertNull(reqExistente.longitud)

        // 3. Coincidencia por etiqueta "Comuna (Región)" -> referencia por comunaId
        val reqPorEtiqueta = FormHelpers.construirUbicacionRequest(
            comunaTexto = "Providencia (Metropolitana)",
            comunasDisponibles = comunas,
            direccion = "Pedro de Valdivia 100"
        )
        assertEquals(15L, reqPorEtiqueta.comunaId)
        assertNull(reqPorEtiqueta.comuna)

        // 4. Usuario tenía comunaIdPreferida pero escribió una comuna nueva -> no reutiliza ID anterior
        val reqEditadaANueva = FormHelpers.construirUbicacionRequest(
            comunaTexto = "Puerto Varas",
            comunasDisponibles = comunas,
            direccion = "Costanera 500",
            comunaIdPreferida = 15L
        )
        assertNull(reqEditadaANueva.comunaId)
        assertEquals("Puerto Varas", reqEditadaANueva.comuna)
    }

    @Test
    fun filtraSugerenciasComunasPorNombreYRegionSinTildes() {
        val comunas = listOf(
            ComunaDto(15L, "Providencia", 1L, "Metropolitana", 1L),
            ComunaDto(22L, "Ñuñoa", 1L, "Metropolitana", 1L),
            ComunaDto(30L, "Viña del Mar", 2L, "Valparaíso", 1L)
        )

        // Consulta vacía -> devuelve todas las sugerencias disponibles
        assertEquals(listOf(15L, 22L, 30L), FormHelpers.sugerenciasComunas(comunas, "").map { it.idComuna })

        // Búsqueda sin tilde ni eñe -> encuentra Viña del Mar y Ñuñoa
        assertEquals(listOf(22L), FormHelpers.sugerenciasComunas(comunas, "nunoa").map { it.idComuna })
        assertEquals(listOf(30L), FormHelpers.sugerenciasComunas(comunas, "valparaiso").map { it.idComuna })

        // Comuna nueva sin coincidencias -> lista vacía sin bloquear escritura
        assertTrue(FormHelpers.sugerenciasComunas(comunas, "Vitacura").isEmpty())
        assertTrue(FormHelpers.sugerenciasComunas(emptyList(), "Providencia").isEmpty())
    }
}
