package com.lcontrol.finanzas.features.seguridad

import androidx.compose.foundation.layout.Arrangement
import com.lcontrol.finanzas.presentation.components.avisar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.seguridad.HashPin
import com.lcontrol.finanzas.domain.model.ConfigSeguridad
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.CampoContrasena
import com.lcontrol.finanzas.presentation.components.FichaFiltro
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AccionPin { ACTIVAR, CAMBIAR, QUITAR }

data class HojaPinUi(
    val accion: AccionPin,
    val actual: String = "",
    val nuevo: String = "",
    val confirmacion: String = "",
    val error: String? = null,
    val trabajando: Boolean = false,
)

@HiltViewModel
class SeguridadViewModel @Inject constructor(
    private val preferencias: PreferenciasRepositorio,
    private val gestor: GestorBloqueo,
) : ViewModel() {
    val config: StateFlow<ConfigSeguridad?> = preferencias.seguridad
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val hoja = MutableStateFlow<HojaPinUi?>(null)
    val mensaje = MutableStateFlow<String?>(null)

    fun abrir(accion: AccionPin) {
        hoja.value = HojaPinUi(accion)
    }

    fun cerrar() {
        hoja.value = null
    }

    fun cambiarHoja(t: (HojaPinUi) -> HojaPinUi) = hoja.update { it?.let(t)?.copy(error = null) }

    fun guardarHoja() {
        val h = hoja.value ?: return
        if (h.accion != AccionPin.QUITAR) {
            val error = when {
                !HashPin.valido(h.nuevo) -> "El PIN debe tener de 4 a 6 números"
                h.nuevo != h.confirmacion -> "Los PIN no coinciden"
                else -> null
            }
            if (error != null) {
                hoja.value = h.copy(error = error)
                return
            }
        }
        hoja.value = h.copy(trabajando = true)
        viewModelScope.launch {
            if (h.accion != AccionPin.ACTIVAR) {
                when (val r = gestor.verificar(h.actual)) {
                    ResultadoPin.Correcto -> Unit
                    is ResultadoPin.Incorrecto -> {
                        hoja.update { it?.copy(trabajando = false, error = "El PIN actual no es correcto") }
                        return@launch
                    }
                    is ResultadoPin.Esperar -> {
                        hoja.update { it?.copy(trabajando = false, error = "Demasiados intentos. Espera ${r.segundos} s") }
                        return@launch
                    }
                }
            }
            when (h.accion) {
                AccionPin.ACTIVAR, AccionPin.CAMBIAR -> gestor.activarPin(h.nuevo)
                AccionPin.QUITAR -> gestor.quitarPin()
            }
            hoja.value = null
            mensaje.value = when (h.accion) {
                AccionPin.ACTIVAR -> "PIN activado"
                AccionPin.CAMBIAR -> "PIN cambiado"
                AccionPin.QUITAR -> "PIN desactivado"
            }
        }
    }

    fun guardar(c: ConfigSeguridad) {
        viewModelScope.launch { preferencias.guardarSeguridad(c) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeguridadScreen(onAtras: () -> Unit, viewModel: SeguridadViewModel = hiltViewModel()) {
    val c by viewModel.config.collectAsStateWithLifecycle()
    val hoja by viewModel.hoja.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }
    val actividad = LocalContext.current as? FragmentActivity
    val hayHuella = actividad != null && biometriaDisponible(actividad)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Seguridad", onAtras = onAtras)
            val config = c ?: return@Column
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Espaciado.pantalla),
                verticalArrangement = Arrangement.spacedBy(Espaciado.m),
            ) {
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Bloqueo con PIN", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (config.pinActivo) "Activo: la app pide el PIN al abrirse." else "Pide un PIN de 4 a 6 números para abrir la app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Espaciado.s),
                    )
                    if (!config.pinActivo) {
                        BotonPrincipal("Activar PIN", { viewModel.abrir(AccionPin.ACTIVAR) })
                    } else {
                        BotonSecundario("Cambiar PIN", { viewModel.abrir(AccionPin.CAMBIAR) })
                        BotonSecundario("Quitar PIN", { viewModel.abrir(AccionPin.QUITAR) }, Modifier.padding(top = Espaciado.s))
                    }
                }
                if (config.pinActivo) {
                    TarjetaLControl(Modifier.fillMaxWidth()) {
                        if (hayHuella) {
                            FilaInterruptor(
                                "Desbloquear con huella",
                                config.biometria,
                                { activar ->
                                    if (activar && actividad != null) {
                                        pedirBiometria(actividad, "Confirma tu huella") { viewModel.guardar(config.copy(biometria = true)) }
                                    } else {
                                        viewModel.guardar(config.copy(biometria = false))
                                    }
                                },
                                detalle = "El PIN sigue funcionando como respaldo",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        Text("Pedir el PIN al volver a la app", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Espaciado.s))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Espaciado.s), modifier = Modifier.padding(top = Espaciado.s)) {
                            listOf(0 to "Siempre", 1 to "Tras 1 min", 5 to "Tras 5 min", 15 to "Tras 15 min").forEach { (m, t) ->
                                FichaFiltro(t, config.bloqueoMinutos == m, { viewModel.guardar(config.copy(bloqueoMinutos = m)) })
                            }
                        }
                    }
                }
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    FilaInterruptor(
                        "Ocultar contenido",
                        config.ocultarPantalla,
                        { viewModel.guardar(config.copy(ocultarPantalla = it)) },
                        detalle = "No se ve en \"Recientes\" y no se pueden hacer capturas de pantalla",
                    )
                }
                Text(
                    "Si olvidas el PIN, la única forma de entrar es borrar los datos de la app desde los ajustes de Android, " +
                        "y perderás lo que no tengas respaldado. Crea un respaldo cifrado de vez en cuando.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    hoja?.let { h ->
        HojaEdicion(
            titulo = when (h.accion) {
                AccionPin.ACTIVAR -> "Nuevo PIN"
                AccionPin.CAMBIAR -> "Cambiar PIN"
                AccionPin.QUITAR -> "Quitar PIN"
            },
            onCerrar = viewModel::cerrar,
            onGuardar = viewModel::guardarHoja,
            error = h.error,
            guardando = h.trabajando,
            textoGuardar = if (h.accion == AccionPin.QUITAR) "Quitar PIN" else "Guardar PIN",
        ) {
            if (h.accion != AccionPin.ACTIVAR) {
                CampoContrasena(h.actual, { v -> viewModel.cambiarHoja { it.copy(actual = v.filter(Char::isDigit).take(6)) } }, "PIN actual", soloNumeros = true)
            }
            if (h.accion != AccionPin.QUITAR) {
                CampoContrasena(h.nuevo, { v -> viewModel.cambiarHoja { it.copy(nuevo = v.filter(Char::isDigit).take(6)) } }, "PIN nuevo (4 a 6 números)", soloNumeros = true)
                CampoContrasena(h.confirmacion, { v -> viewModel.cambiarHoja { it.copy(confirmacion = v.filter(Char::isDigit).take(6)) } }, "Repite el PIN", soloNumeros = true)
            }
        }
    }
}
