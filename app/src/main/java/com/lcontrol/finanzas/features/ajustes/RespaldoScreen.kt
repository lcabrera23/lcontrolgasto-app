package com.lcontrol.finanzas.features.ajustes

import android.content.Context
import com.lcontrol.finanzas.presentation.components.avisar
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.RespaldoLeido
import com.lcontrol.finanzas.domain.repository.RespaldoRepositorio
import com.lcontrol.finanzas.domain.usecase.GenerarRecurrentesUseCase
import com.lcontrol.finanzas.features.seguridad.GestorBloqueo
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.CampoContrasena
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

private const val MINIMO_CLAVE = 8
private const val DIAS_RECORDATORIO = 30

enum class ModoClave { CREAR, RESTAURAR }

data class HojaClaveUi(
    val modo: ModoClave,
    val clave: String = "",
    val confirmacion: String = "",
    val uri: Uri? = null,
    val error: String? = null,
    val trabajando: Boolean = false,
)

@HiltViewModel
class RespaldoViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repositorio: RespaldoRepositorio,
    private val preferencias: PreferenciasRepositorio,
    private val generarRecurrentes: GenerarRecurrentesUseCase,
    private val reloj: Reloj,
    private val gestor: GestorBloqueo,
) : ViewModel() {

    fun antesDeSelector() = gestor.permitirSalidaTemporal()


    val ultimo: StateFlow<LocalDate?> = preferencias.ultimoRespaldo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val hoja = MutableStateFlow<HojaClaveUi?>(null)
    val porConfirmar = MutableStateFlow<RespaldoLeido?>(null)
    val trabajando = MutableStateFlow(false)
    val mensaje = MutableStateFlow<String?>(null)

    /** Pide al selector de archivos dónde guardar, una vez validada la contraseña. */
    private val eventos = Channel<String>(Channel.CONFLATED)
    val pedirDestino = eventos.receiveAsFlow()

    private var clavePendiente: CharArray? = null

    fun hoy(): LocalDate = reloj.hoy()

    fun crear() {
        hoja.value = HojaClaveUi(ModoClave.CREAR)
    }

    fun archivoElegidoParaRestaurar(uri: Uri?) {
        if (uri != null) hoja.value = HojaClaveUi(ModoClave.RESTAURAR, uri = uri)
    }

    fun cambiarHoja(t: (HojaClaveUi) -> HojaClaveUi) = hoja.update { it?.let(t)?.copy(error = null) }

    fun cerrarHoja() {
        hoja.value = null
    }

    fun confirmarHoja() {
        val h = hoja.value ?: return
        when (h.modo) {
            ModoClave.CREAR -> {
                val error = when {
                    h.clave.length < MINIMO_CLAVE -> "Usa al menos $MINIMO_CLAVE caracteres"
                    h.clave != h.confirmacion -> "Las contraseñas no coinciden"
                    else -> null
                }
                if (error != null) {
                    hoja.value = h.copy(error = error)
                    return
                }
                clavePendiente = h.clave.toCharArray()
                hoja.value = null
                gestor.permitirSalidaTemporal()
                eventos.trySend("LControlGasto-${reloj.hoy()}.lcbak")
            }
            ModoClave.RESTAURAR -> {
                val uri = h.uri ?: return
                hoja.value = h.copy(trabajando = true)
                viewModelScope.launch {
                    val clave = h.clave.toCharArray()
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { repositorio.leer(it, clave) }
                            ?: error("No se pudo abrir el archivo")
                    }.onSuccess {
                        hoja.value = null
                        porConfirmar.value = it
                    }.onFailure { e -> hoja.update { it?.copy(trabajando = false, error = e.message) } }
                    clave.fill(' ')
                }
            }
        }
    }

    fun destinoElegido(uri: Uri?) {
        val clave = clavePendiente ?: return
        clavePendiente = null
        if (uri == null) {
            clave.fill(' ')
            return
        }
        trabajando.value = true
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { repositorio.exportar(it, clave) }
                    ?: error("No se pudo crear el archivo")
            }.onSuccess {
                preferencias.guardarUltimoRespaldo(reloj.hoy())
                mensaje.value = "Respaldo guardado: ${it.gastos} gastos, ${it.pagos} pagos, ${it.ingresos} ingresos"
            }.onFailure { mensaje.value = it.message ?: "No se pudo guardar el respaldo" }
            clave.fill(' ')
            trabajando.value = false
        }
    }

    fun cancelarRestauracion() {
        porConfirmar.value = null
    }

    fun restaurar() {
        val r = porConfirmar.value ?: return
        porConfirmar.value = null
        trabajando.value = true
        viewModelScope.launch {
            runCatching {
                repositorio.restaurar(r)
                generarRecurrentes()
            }.onSuccess { mensaje.value = "Datos restaurados" }
                .onFailure { mensaje.value = "No se restauró nada: ${it.message}" }
            trabajando.value = false
        }
    }

    fun exportarCsv(uri: Uri?) {
        uri ?: return
        trabajando.value = true
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { repositorio.exportarCsv(it) }
                    ?: error("No se pudo crear el archivo")
            }.onSuccess { mensaje.value = "CSV exportado ($it filas)" }
                .onFailure { mensaje.value = it.message ?: "No se pudo exportar" }
            trabajando.value = false
        }
    }
}

@Composable
fun RespaldoScreen(onAtras: () -> Unit, viewModel: RespaldoViewModel = hiltViewModel()) {
    val ultimo by viewModel.ultimo.collectAsStateWithLifecycle()
    val hoja by viewModel.hoja.collectAsStateWithLifecycle()
    val porConfirmar by viewModel.porConfirmar.collectAsStateWithLifecycle()
    val trabajando by viewModel.trabajando.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }

    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream"), viewModel::destinoElegido)
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), viewModel::archivoElegidoParaRestaurar)
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), viewModel::exportarCsv)
    LaunchedEffect(Unit) { viewModel.pedirDestino.collect { guardar.launch(it) } }

    val c = LControlTheme.colores
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Respaldo", onAtras = onAtras)
            if (trabajando) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Espaciado.pantalla),
                verticalArrangement = Arrangement.spacedBy(Espaciado.m),
            ) {
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Respaldo cifrado", style = MaterialTheme.typography.titleMedium)
                    val dias = ultimo?.let { ChronoUnit.DAYS.between(it, viewModel.hoy()) }
                    Text(
                        when {
                            ultimo == null -> "Aún no has creado ningún respaldo."
                            dias == 0L -> "Último respaldo: hoy"
                            else -> "Último respaldo: ${ultimo!!.formatoCorto()} (hace $dias días)"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (dias == null || dias > DIAS_RECORDATORIO) c.vencido.contenido else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Espaciado.s))
                    Text(
                        "Guarda todos tus datos en un archivo protegido con contraseña (AES-256). Tú eliges dónde: " +
                            "una carpeta del teléfono, una memoria o tu nube. La app no lo envía a ningún lado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Espaciado.m))
                    BotonPrincipal("Crear respaldo", viewModel::crear, habilitado = !trabajando)
                    Spacer(Modifier.height(Espaciado.s))
                    BotonSecundario("Restaurar desde un archivo", { viewModel.antesDeSelector(); abrir.launch(arrayOf("*/*")) }, habilitado = !trabajando)
                }
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Exportar a Excel (CSV)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ingresos, gastos y pagos en un archivo que abre Excel u hojas de cálculo. Ojo: este archivo NO va cifrado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Espaciado.s),
                    )
                    BotonSecundario("Exportar CSV", { viewModel.antesDeSelector(); csv.launch("LControlGasto-movimientos-${viewModel.hoy()}.csv") }, habilitado = !trabajando)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    hoja?.let { h ->
        val crear = h.modo == ModoClave.CREAR
        HojaEdicion(
            titulo = if (crear) "Nuevo respaldo" else "Restaurar respaldo",
            onCerrar = viewModel::cerrarHoja,
            onGuardar = viewModel::confirmarHoja,
            error = h.error,
            guardando = h.trabajando,
            textoGuardar = if (crear) "Elegir dónde guardar" else "Abrir respaldo",
        ) {
            CampoContrasena(h.clave, { v -> viewModel.cambiarHoja { it.copy(clave = v) } }, "Contraseña")
            if (crear) {
                CampoContrasena(h.confirmacion, { v -> viewModel.cambiarHoja { it.copy(confirmacion = v) } }, "Repite la contraseña")
                Text(
                    "Si la olvidas, el respaldo no se puede abrir. Nadie puede recuperarla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.vencido.contenido,
                )
            }
        }
    }

    porConfirmar?.let { r ->
        val s = r.resumen
        val fecha = s.creadoEn.atZone(ZoneId.systemDefault()).toLocalDate().formatoCorto()
        DialogoConfirmacion(
            titulo = "¿Reemplazar tus datos?",
            mensaje = "Respaldo del $fecha (versión ${s.versionApp}) con ${s.gastos} gastos, ${s.pagos} pagos, ${s.ingresos} ingresos, " +
                "${s.prestamos} préstamos y ${s.plantillas} recurrentes.\n\nTodo lo que tienes ahora en la app se reemplazará por este respaldo.",
            textoConfirmar = "Reemplazar",
            onConfirmar = viewModel::restaurar,
            onCancelar = viewModel::cancelarRestauracion,
            destructivo = true,
        )
    }
}
