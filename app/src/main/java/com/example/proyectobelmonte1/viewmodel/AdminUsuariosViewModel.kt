package com.example.proyectobelmonte1.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectobelmonte1.data.AdminUsuariosRepository
import com.example.proyectobelmonte1.data.CatalogoRepository
import com.example.proyectobelmonte1.data.Resultado
import com.example.proyectobelmonte1.data.remote.dto.CrearPersonaRequest
import com.example.proyectobelmonte1.data.remote.dto.CrearUsuarioDirectoRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.EmpresaRequest
import com.example.proyectobelmonte1.data.remote.dto.EmpresaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.InvitacionDto
import com.example.proyectobelmonte1.data.remote.dto.PaisDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaDetalleDto
import com.example.proyectobelmonte1.data.remote.dto.PersonaRefRequest
import com.example.proyectobelmonte1.data.remote.dto.PersonaResumenDto
import com.example.proyectobelmonte1.data.remote.dto.ResumenSesionDto
import com.example.proyectobelmonte1.data.remote.dto.RolDto
import com.example.proyectobelmonte1.data.remote.dto.RolRefRequest
import com.example.proyectobelmonte1.data.remote.dto.TipoDocumentoDto
import com.example.proyectobelmonte1.data.remote.dto.UsuarioAuthDto
import com.example.proyectobelmonte1.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * ViewModel dedicado a los módulos administrativos de usuarios-service:
 * Usuarios, Roles, Sesiones administrativas, Personas, Invitaciones y Empresas.
 *
 * No persiste PII administrativa en Room (respeta Cache-Control: no-store),
 * bloquea mutaciones en modo offline y protege al ADMIN contra autoacciones destructivas.
 */
class AdminUsuariosViewModel(
    private val adminRepository: AdminUsuariosRepository?,
    private val catalogoRepository: CatalogoRepository?,
    private val currentUserIdProvider: () -> Long,
    private val injectedScope: CoroutineScope? = null,
    private val onActualizarEmpresaSesionPropia: (suspend (Long, Long?) -> Unit)? = null
) : ViewModel() {

    internal constructor(container: AppContainer) : this(
        adminRepository = container.adminUsuariosRepository,
        catalogoRepository = container.catalogoRepository,
        currentUserIdProvider = { container.sessionManager.getCurrentSession()?.idUsuario ?: 0L },
        onActualizarEmpresaSesionPropia = { usuarioId, empresaId ->
            container.sessionManager.actualizarEmpresaSesionActual(usuarioId, empresaId)
            container.authRepository?.renovarSesion()
        }
    )

    private val scope: CoroutineScope
        get() = injectedScope ?: viewModelScope

    private var ownerUserIdActivo: Long = 0L

    var usuarios by mutableStateOf<List<UsuarioAuthDto>>(emptyList())
        private set

    var roles by mutableStateOf<List<RolDto>>(emptyList())
        private set

    var paises by mutableStateOf<List<PaisDto>>(emptyList())
        private set

    var tiposDocumento by mutableStateOf<List<TipoDocumentoDto>>(emptyList())
        private set

    var personas by mutableStateOf<List<PersonaResumenDto>>(emptyList())
        private set

    var personasPagina by mutableIntStateOf(0)
        private set

    var personasTotal by mutableLongStateOf(0L)
        private set

    var personasHayMas by mutableStateOf(false)
        private set

    var personasFiltroQ by mutableStateOf("")
        private set

    var personasSoloSinUsuario by mutableStateOf(false)
        private set

    var personaDetalleSeleccionada by mutableStateOf<PersonaDetalleDto?>(null)
        private set

    var invitaciones by mutableStateOf<List<InvitacionDto>>(emptyList())
        private set

    var invitacionesFiltroPersonaId by mutableStateOf<Long?>(null)
        private set

    var empresas by mutableStateOf<List<EmpresaResumenDto>>(emptyList())
        private set

    var empresasActivasCatalogo by mutableStateOf<List<EmpresaResumenDto>>(emptyList())
        private set

    var cargandoEmpresasCatalogo by mutableStateOf(false)
        private set

    var empresasPagina by mutableIntStateOf(0)
        private set

    var empresasTotal by mutableLongStateOf(0L)
        private set

    var empresasHayMas by mutableStateOf(false)
        private set

    var empresasFiltroQ by mutableStateOf("")
        private set

    var empresasSoloActivas by mutableStateOf(false)
        private set

    var empresaDetalleSeleccionada by mutableStateOf<EmpresaDetalleDto?>(null)
        private set

    var usuarioSesionesId by mutableStateOf<Long?>(null)
        private set

    var sesionesUsuarioSeleccionado by mutableStateOf<List<ResumenSesionDto>>(emptyList())
        private set

    var cargando by mutableStateOf(false)
        private set

    var modoOffline by mutableStateOf(false)
        private set

    var mensaje by mutableStateOf("")
        private set

    var mensajeEventId by mutableLongStateOf(0L)
        private set

    fun esUsuarioActual(usuarioId: Long): Boolean {
        val actual = currentUserIdProvider()
        return actual > 0L && usuarioId == actual
    }

    fun sincronizarModoOffline(offlineExterno: Boolean) {
        modoOffline = offlineExterno
    }

    fun limpiarMensaje() {
        mensaje = ""
    }

    fun cerrarDetallePersona() {
        personaDetalleSeleccionada = null
    }

    fun cerrarDetalleEmpresa() {
        empresaDetalleSeleccionada = null
    }

    fun cerrarSesionesUsuario() {
        usuarioSesionesId = null
        sesionesUsuarioSeleccionado = emptyList()
    }

    fun limpiarEstado() {
        ownerUserIdActivo = 0L
        usuarios = emptyList()
        roles = emptyList()
        paises = emptyList()
        tiposDocumento = emptyList()
        personas = emptyList()
        personasPagina = 0
        personasTotal = 0L
        personasHayMas = false
        personasFiltroQ = ""
        personasSoloSinUsuario = false
        personaDetalleSeleccionada = null
        invitaciones = emptyList()
        invitacionesFiltroPersonaId = null
        empresas = emptyList()
        empresasActivasCatalogo = emptyList()
        cargandoEmpresasCatalogo = false
        empresasPagina = 0
        empresasTotal = 0L
        empresasHayMas = false
        empresasFiltroQ = ""
        empresasSoloActivas = false
        empresaDetalleSeleccionada = null
        usuarioSesionesId = null
        sesionesUsuarioSeleccionado = emptyList()
        cargando = false
        modoOffline = false
        mensaje = ""
    }

    private fun publicarMensaje(texto: String) {
        mensaje = texto
        if (texto.isNotBlank()) {
            mensajeEventId += 1L
        }
    }

    private fun asegurarAislamientoUsuario(): Long {
        val currentUserId = currentUserIdProvider()
        if (ownerUserIdActivo != 0L && ownerUserIdActivo != currentUserId) {
            limpiarEstado()
        }
        ownerUserIdActivo = currentUserId
        return currentUserId
    }

    private fun esMismaSesion(ownerEnVuelo: Long): Boolean {
        val current = currentUserIdProvider()
        return current == ownerEnVuelo && ownerUserIdActivo == ownerEnVuelo
    }

    private fun bloquearSiOffline(onError: ((String) -> Unit)? = null): Boolean {
        if (!modoOffline) return false
        val aviso = MENSAJE_BLOQUEO_OFFLINE
        publicarMensaje(aviso)
        onError?.invoke(aviso)
        return true
    }

    // --- CARGA DE USUARIOS Y ROLES ---

    fun cargarUsuariosYRoles() {
        val repo = adminRepository ?: run {
            publicarMensaje("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val resUsuarios = repo.obtenerUsuarios()) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        usuarios = resUsuarios.datos
                        modoOffline = false
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(resUsuarios.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!resUsuarios.sesionExpirada) {
                            publicarMensaje(resUsuarios.mensaje)
                        }
                    }
                    else -> Unit
                }

                when (val resRoles = repo.obtenerRoles()) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        roles = resRoles.datos
                        modoOffline = false
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!resRoles.sesionExpirada && roles.isEmpty()) {
                            publicarMensaje(resRoles.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun crearUsuarioDirecto(
        personaId: Long,
        rolId: Long,
        password: String,
        activo: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        if (password.toByteArray(Charsets.UTF_8).size > 72 || password.length < 8) {
            val err = "La contraseña debe tener entre 8 caracteres y 72 bytes UTF-8."
            onError(err)
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                val request = CrearUsuarioDirectoRequest(
                    persona = PersonaRefRequest(idPersona = personaId),
                    rol = RolRefRequest(idRol = rolId),
                    password = password,
                    activo = if (activo) 1 else 0
                )
                when (val res = repo.crearUsuarioDirecto(request)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        usuarios = listOf(res.datos) + usuarios.filterNot { it.idUsuario == res.datos.idUsuario }
                        publicarMensaje("Usuario #${res.datos.idUsuario} creado correctamente.")
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                            if (res.codigo == 409) {
                                cargarUsuariosYRoles()
                            }
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cambiarEstadoUsuario(
        usuarioId: Long,
        activo: Boolean,
        confirmarAutoAccion: Boolean = false
    ) {
        if (bloquearSiOffline()) return
        if (esUsuarioActual(usuarioId) && !activo && !confirmarAutoAccion) {
            publicarMensaje(MENSAJE_PROTECCION_AUTO_DESACTIVACION)
            return
        }
        val repo = adminRepository ?: run {
            publicarMensaje("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.cambiarEstadoUsuario(usuarioId, activo)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        usuarios = usuarios.map {
                            if (it.idUsuario == res.datos.idUsuario) res.datos else it
                        }
                        val etiqueta = if (activo) "activado" else "desactivado"
                        publicarMensaje("Usuario #$usuarioId $etiqueta correctamente.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            when (res.codigo) {
                                404 -> {
                                    usuarios = usuarios.filterNot { it.idUsuario == usuarioId }
                                    publicarMensaje("El usuario #$usuarioId ya no existe (404). Lista actualizada.")
                                }
                                409 -> {
                                    publicarMensaje(res.mensaje)
                                    cargarUsuariosYRoles()
                                }
                                else -> publicarMensaje(res.mensaje)
                            }
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cambiarRolUsuario(
        usuarioId: Long,
        rolId: Long,
        confirmarAutoAccion: Boolean = false
    ) {
        if (bloquearSiOffline()) return
        if (esUsuarioActual(usuarioId) && !confirmarAutoAccion) {
            publicarMensaje(MENSAJE_PROTECCION_AUTO_ROL)
            return
        }
        val repo = adminRepository ?: run {
            publicarMensaje("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.cambiarRolUsuario(usuarioId, rolId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        usuarios = usuarios.map {
                            if (it.idUsuario == res.datos.idUsuario) res.datos else it
                        }
                        publicarMensaje("Rol del usuario #$usuarioId actualizado a ${res.datos.rol ?: "rol #$rolId"}.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            when (res.codigo) {
                                404 -> {
                                    usuarios = usuarios.filterNot { it.idUsuario == usuarioId }
                                    publicarMensaje("El usuario o rol solicitado no existe (404).")
                                }
                                409 -> {
                                    publicarMensaje(res.mensaje)
                                    cargarUsuariosYRoles()
                                }
                                else -> publicarMensaje(res.mensaje)
                            }
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun etiquetaEmpresa(empresaId: Long?): String? {
        if (empresaId == null) return null
        val match = empresasActivasCatalogo.firstOrNull { it.idEmpresa == empresaId }
            ?: empresas.firstOrNull { it.idEmpresa == empresaId }
        return if (match != null) {
            "${match.razonSocial} (${match.rutEmpresa})"
        } else {
            "Empresa #$empresaId"
        }
    }

    fun cargarEmpresasActivasParaAsignacion() {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargarEmpresasActivasSuspend(repo, owner)
        }
    }

    private suspend fun cargarEmpresasActivasSuspend(
        repo: AdminUsuariosRepository,
        owner: Long
    ) {
        cargandoEmpresasCatalogo = true
        try {
            val acumuladas = LinkedHashMap<Long, EmpresaResumenDto>()
            var pagina = 0
            var continuar = true
            var exito = false
            while (continuar && pagina < MAX_PAGINAS_CATALOGO_EMPRESAS) {
                when (val res = repo.obtenerEmpresas(
                    soloActivas = true,
                    pagina = pagina,
                    tamano = TAMANO_CATALOGO_EMPRESAS
                )) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return
                        exito = true
                        val lista = res.datos.empresas.orEmpty().filter { it.activa }
                        lista.forEach { acumuladas[it.idEmpresa] = it }
                        continuar = res.datos.hayMas && lista.isNotEmpty()
                        pagina += 1
                    }
                    else -> {
                        continuar = false
                    }
                }
            }
            if (exito) {
                if (esMismaSesion(owner)) {
                    empresasActivasCatalogo = acumuladas.values.toList()
                }
                return
            }
            val catRepo = catalogoRepository ?: return
            when (val resCat = catRepo.obtenerEmpresas(soloActivas = true)) {
                is Resultado.Exito -> {
                    if (esMismaSesion(owner)) {
                        empresasActivasCatalogo = resCat.datos.filter { it.activa }
                    }
                }
                else -> Unit
            }
        } finally {
            cargandoEmpresasCatalogo = false
        }
    }

    private fun sincronizarEmpresaEnCatalogoActivo(resumen: EmpresaResumenDto) {
        empresasActivasCatalogo = if (resumen.activa) {
            val sinAnterior = empresasActivasCatalogo.filterNot { it.idEmpresa == resumen.idEmpresa }
            (sinAnterior + resumen).sortedBy { it.razonSocial.lowercase() }
        } else {
            empresasActivasCatalogo.filterNot { it.idEmpresa == resumen.idEmpresa }
        }
    }

    fun asignarEmpresaUsuario(
        usuarioId: Long,
        empresaId: Long?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            val msg = "Servicio administrativo no inicializado."
            publicarMensaje(msg)
            onError(msg)
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.asignarEmpresaUsuario(usuarioId, empresaId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        val actualizado = res.datos
                        usuarios = usuarios.map {
                            if (it.idUsuario == actualizado.idUsuario) actualizado else it
                        }
                        if (esUsuarioActual(actualizado.idUsuario)) {
                            runCatching {
                                onActualizarEmpresaSesionPropia?.invoke(
                                    actualizado.idUsuario,
                                    actualizado.empresaId
                                )
                            }
                        }
                        when (val recarga = repo.obtenerUsuarios()) {
                            is Resultado.Exito -> {
                                if (esMismaSesion(owner)) {
                                    usuarios = recarga.datos
                                }
                            }
                            else -> Unit
                        }
                        val descripcion = if (actualizado.empresaId != null) {
                            val nombre = etiquetaEmpresa(actualizado.empresaId)
                                ?: "Empresa #${actualizado.empresaId}"
                            "Empresa asignada al usuario #$usuarioId: $nombre."
                        } else {
                            "Empresa desvinculada del usuario #$usuarioId."
                        }
                        publicarMensaje(descripcion)
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                            if (res.codigo == 404 || res.codigo == 409) {
                                when (val recarga = repo.obtenerUsuarios()) {
                                    is Resultado.Exito -> if (esMismaSesion(owner)) usuarios = recarga.datos
                                    else -> Unit
                                }
                                cargarEmpresasActivasSuspend(repo, owner)
                            }
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cargarSesionesUsuario(usuarioId: Long) {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            usuarioSesionesId = usuarioId
            try {
                when (val res = repo.obtenerSesionesUsuario(usuarioId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        sesionesUsuarioSeleccionado = res.datos.sesiones.orEmpty()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                usuarios = usuarios.filterNot { it.idUsuario == usuarioId }
                                cerrarSesionesUsuario()
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun revocarSesionUsuario(usuarioId: Long, sesionId: String) {
        if (bloquearSiOffline()) return
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.revocarSesionUsuario(usuarioId, sesionId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        sesionesUsuarioSeleccionado = sesionesUsuarioSeleccionado.filterNot { it.sesionId == sesionId }
                        publicarMensaje("Sesión revocada correctamente.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                sesionesUsuarioSeleccionado = sesionesUsuarioSeleccionado.filterNot { it.sesionId == sesionId }
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun revocarTodasSesionesUsuario(usuarioId: Long) {
        if (bloquearSiOffline()) return
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.revocarTodasSesionesUsuario(usuarioId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        sesionesUsuarioSeleccionado = emptyList()
                        publicarMensaje("Se revocaron ${res.datos.sesionesRevocadas} sesión(es) del usuario #$usuarioId.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                usuarios = usuarios.filterNot { it.idUsuario == usuarioId }
                                cerrarSesionesUsuario()
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun enviarCorreoPrueba(
        email: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val limpio = email.trim()
        if (limpio.isBlank() || !limpio.contains("@")) {
            onError("Ingresa un correo electrónico válido.")
            return
        }
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.enviarCorreoPrueba(limpio)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        publicarMensaje(
                            res.datos.mensaje?.takeIf { it.isNotBlank() }
                                ?: "Correo de prueba enviado a ${res.datos.destinatario ?: limpio}."
                        )
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    // --- PERSONAS E INVITACIONES ---

    fun cargarCatalogosPersona() {
        val catRepo = catalogoRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            if (paises.isEmpty()) {
                when (val res = catRepo.obtenerPaises()) {
                    is Resultado.Exito -> if (esMismaSesion(owner)) paises = res.datos
                    else -> Unit
                }
            }
            if (tiposDocumento.isEmpty()) {
                when (val res = catRepo.obtenerTiposDocumento()) {
                    is Resultado.Exito -> if (esMismaSesion(owner)) tiposDocumento = res.datos
                    else -> Unit
                }
            }
        }
    }

    fun cargarPersonas(
        q: String = personasFiltroQ,
        soloSinUsuario: Boolean = personasSoloSinUsuario,
        pagina: Int = 0
    ) {
        val repo = adminRepository ?: run {
            publicarMensaje("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        personasFiltroQ = q
        personasSoloSinUsuario = soloSinUsuario
        scope.launch {
            cargando = true
            try {
                val res = repo.obtenerPersonas(
                    q = q,
                    conUsuario = if (soloSinUsuario) false else null,
                    pagina = pagina.coerceAtLeast(0),
                    tamano = TAMANO_PAGINA_ADMIN
                )
                when (res) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        personas = res.datos.personas.orEmpty()
                        personasPagina = res.datos.pagina
                        personasTotal = res.datos.total
                        personasHayMas = res.datos.hayMas
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cargarPersonaDetalle(personaId: Long) {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.obtenerPersonaDetalle(personaId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        personaDetalleSeleccionada = res.datos
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                personas = personas.filterNot { it.idPersona == personaId }
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun crearPersona(
        pais: PaisDto,
        tipoDocumento: TipoDocumentoDto,
        rutDni: String,
        nombreCompleto: String,
        telefono: String,
        email: String,
        onSuccess: (PersonaDetalleDto) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                val req = CrearPersonaRequest(
                    paisDocumento = pais,
                    tipoDocumento = tipoDocumento,
                    rutDni = rutDni.trim(),
                    nombreCompleto = nombreCompleto.trim(),
                    telefono = telefono.trim(),
                    email = email.trim()
                )
                when (val res = repo.crearPersona(req)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        publicarMensaje("Persona #${res.datos.idPersona} registrada correctamente.")
                        onSuccess(res.datos)
                        cargarPersonas(pagina = 0)
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cargarInvitaciones(personaId: Long? = invitacionesFiltroPersonaId) {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        invitacionesFiltroPersonaId = personaId
        scope.launch {
            cargando = true
            try {
                when (val res = repo.obtenerInvitaciones(personaId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        invitaciones = res.datos
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun crearInvitacion(
        personaId: Long,
        rolId: Long,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.crearInvitacion(personaId, rolId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        publicarMensaje("Invitación #${res.datos.idInvitacion} emitida por correo.")
                        onSuccess()
                        cargarInvitaciones()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                            if (res.codigo == 409) {
                                cargarInvitaciones()
                            }
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun revocarInvitacion(invitacionId: Long) {
        if (bloquearSiOffline()) return
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.revocarInvitacion(invitacionId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        invitaciones = invitaciones.map {
                            if (it.idInvitacion == invitacionId) {
                                it.copy(
                                    estado = "REVOCADA",
                                    revocada = true,
                                    fechaRevocacion = res.datos.fechaRevocacion
                                )
                            } else {
                                it
                            }
                        }
                        publicarMensaje("Invitación #$invitacionId revocada.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            when (res.codigo) {
                                404 -> {
                                    invitaciones = invitaciones.filterNot { it.idInvitacion == invitacionId }
                                    publicarMensaje("La invitación #$invitacionId no existe (404).")
                                }
                                409 -> {
                                    publicarMensaje(res.mensaje)
                                    cargarInvitaciones()
                                }
                                else -> publicarMensaje(res.mensaje)
                            }
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun revocarInvitacionesPersona(personaId: Long) {
        if (bloquearSiOffline()) return
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.revocarInvitacionesPersona(personaId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        publicarMensaje(
                            "Se revocaron ${res.datos.invitacionesRevocadas} invitación(es) pendientes de la persona #$personaId."
                        )
                        cargarInvitaciones()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                personas = personas.filterNot { it.idPersona == personaId }
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    // --- EMPRESAS ADMIN ---

    fun cargarEmpresas(
        q: String = empresasFiltroQ,
        soloActivas: Boolean = empresasSoloActivas,
        pagina: Int = 0
    ) {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        empresasFiltroQ = q
        empresasSoloActivas = soloActivas
        scope.launch {
            cargando = true
            try {
                val res = repo.obtenerEmpresas(
                    q = q,
                    soloActivas = soloActivas,
                    pagina = pagina.coerceAtLeast(0),
                    tamano = TAMANO_PAGINA_ADMIN
                )
                when (res) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        empresas = res.datos.empresas.orEmpty()
                        empresasPagina = res.datos.pagina
                        empresasTotal = res.datos.total
                        empresasHayMas = res.datos.hayMas
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cargarEmpresaDetalle(empresaId: Long) {
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.obtenerEmpresaDetalle(empresaId)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        empresaDetalleSeleccionada = res.datos
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            if (res.codigo == 404) {
                                empresas = empresas.filterNot { it.idEmpresa == empresaId }
                            }
                            publicarMensaje(res.mensaje)
                        }
                    }
                    else -> Unit
                }
            } finally {
                cargando = false
            }
        }
    }

    fun crearEmpresa(
        rutEmpresa: String,
        razonSocial: String,
        telefono: String?,
        email: String?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                val request = EmpresaRequest(
                    rutEmpresa = rutEmpresa.trim(),
                    razonSocial = razonSocial.trim(),
                    telefono = telefono?.trim()?.takeIf { it.isNotEmpty() },
                    email = email?.trim()?.takeIf { it.isNotEmpty() }
                )
                when (val res = repo.crearEmpresa(request)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        sincronizarEmpresaEnCatalogoActivo(res.datos.aResumen())
                        publicarMensaje("Empresa ${res.datos.razonSocial} creada correctamente.")
                        onSuccess()
                        cargarEmpresas(pagina = 0)
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                            if (res.codigo == 409) {
                                cargarEmpresas(pagina = empresasPagina)
                            }
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun actualizarEmpresa(
        empresaId: Long,
        rutEmpresa: String,
        razonSocial: String,
        telefono: String?,
        email: String?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (bloquearSiOffline(onError)) return
        val repo = adminRepository ?: run {
            onError("Servicio administrativo no inicializado.")
            return
        }
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                val request = EmpresaRequest(
                    rutEmpresa = rutEmpresa.trim(),
                    razonSocial = razonSocial.trim(),
                    telefono = telefono?.trim()?.takeIf { it.isNotEmpty() },
                    email = email?.trim()?.takeIf { it.isNotEmpty() }
                )
                when (val res = repo.actualizarEmpresa(empresaId, request)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        empresaDetalleSeleccionada = null
                        val resumen = res.datos.aResumen()
                        empresas = empresas.map {
                            if (it.idEmpresa == res.datos.idEmpresa) resumen else it
                        }
                        sincronizarEmpresaEnCatalogoActivo(resumen)
                        publicarMensaje("Empresa ${res.datos.razonSocial} actualizada.")
                        onSuccess()
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            when (res.codigo) {
                                404 -> {
                                    empresas = empresas.filterNot { it.idEmpresa == empresaId }
                                    empresaDetalleSeleccionada = null
                                }
                                409 -> cargarEmpresas(pagina = empresasPagina)
                            }
                            publicarMensaje(res.mensaje)
                            onError(res.mensaje)
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                        onError(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cambiarEstadoEmpresa(empresaId: Long, activa: Boolean) {
        if (bloquearSiOffline()) return
        val repo = adminRepository ?: return
        val owner = asegurarAislamientoUsuario()
        scope.launch {
            cargando = true
            try {
                when (val res = repo.cambiarEstadoEmpresa(empresaId, activa)) {
                    is Resultado.Exito -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = false
                        val resumen = res.datos.aResumen()
                        empresas = empresas.map {
                            if (it.idEmpresa == res.datos.idEmpresa) resumen else it
                        }
                        sincronizarEmpresaEnCatalogoActivo(resumen)
                        if (empresasSoloActivas && !activa) {
                            empresas = empresas.filterNot { it.idEmpresa == empresaId }
                        }
                        val accion = if (activa) "reactivada" else "desactivada"
                        publicarMensaje("Empresa ${res.datos.razonSocial} $accion.")
                    }
                    is Resultado.ErrorRed -> {
                        if (!esMismaSesion(owner)) return@launch
                        modoOffline = true
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ErrorNegocio -> {
                        if (!esMismaSesion(owner)) return@launch
                        if (!res.sesionExpirada) {
                            when (res.codigo) {
                                404 -> {
                                    empresas = empresas.filterNot { it.idEmpresa == empresaId }
                                    publicarMensaje("La empresa #$empresaId ya no existe (404).")
                                }
                                409 -> {
                                    publicarMensaje(res.mensaje)
                                    cargarEmpresas(pagina = empresasPagina)
                                }
                                else -> publicarMensaje(res.mensaje)
                            }
                        }
                    }
                    is Resultado.OperacionPendiente -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                    is Resultado.ResultadoIncierto -> {
                        if (!esMismaSesion(owner)) return@launch
                        publicarMensaje(res.mensaje)
                    }
                }
            } finally {
                cargando = false
            }
        }
    }

    companion object {
        private const val TAMANO_PAGINA_ADMIN = 20
        private const val TAMANO_CATALOGO_EMPRESAS = 100
        private const val MAX_PAGINAS_CATALOGO_EMPRESAS = 5
        const val MENSAJE_BLOQUEO_OFFLINE =
            "Modo offline: las acciones administrativas requieren conexión con el servidor."
        const val MENSAJE_PROTECCION_AUTO_DESACTIVACION =
            "Acción protegida: desactivar tu propia cuenta revocará tu sesión actual inmediatamente."
        const val MENSAJE_PROTECCION_AUTO_ROL =
            "Acción protegida: cambiar tu propio rol revocará tu sesión administradora actual."
    }
}
