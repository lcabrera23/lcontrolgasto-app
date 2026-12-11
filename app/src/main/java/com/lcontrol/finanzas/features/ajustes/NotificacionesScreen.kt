package com.lcontrol.finanzas.features.ajustes

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.domain.model.ConfigRecordatorios
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.FichaFiltro
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import com.lcontrol.finanzas.features.seguridad.GestorBloqueo
import com.lcontrol.finanzas.work.Notificador
import com.lcontrol.finanzas.work.ProgramadorRecordatorios
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificacionesViewModel @Inject constructor(
    private val preferencias: PreferenciasRepositorio,
    private val programador: ProgramadorRecordatorios,
    private val notificador: Notificador,
    private val gestor: GestorBloqueo,
) : ViewModel() {
    fun antesDePermiso() = gestor.permitirSalidaTemporal()

    val config: StateFlow<ConfigRecordatorios?> = preferencias.recordatorios
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun permitido() = notificador.permitido()

    fun cambiar(nueva: ConfigRecordatorios) {
        val anterior = config.value
        viewModelScope.launch {
            preferencias.guardarRecordatorios(nueva)
            if (anterior?.hora != nueva.hora) programador.programar(nueva, reemplazar = true)
        }
    }

    fun probar() = programador.probarAhora()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificacionesScreen(onAtras: () -> Unit, viewModel: NotificacionesViewModel = hiltViewModel()) {
    val c by viewModel.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permitido by remember { mutableStateOf(viewModel.permitido()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permitido = viewModel.permitido() }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido = viewModel.permitido() }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Notificaciones", onAtras = onAtras)
        val config = c ?: return@Column
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Espaciado.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
        ) {
            if (!permitido) {
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Las notificaciones están desactivadas", style = MaterialTheme.typography.titleSmall, color = LControlTheme.colores.vencido.contenido)
                    Text(
                        "Permite que LControlGasto te avise de tus pagos. Los avisos se generan en el teléfono, sin internet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Espaciado.s),
                    )
                    BotonPrincipal("Permitir notificaciones", {
                        viewModel.antesDePermiso()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    })
                }
            }
            TarjetaLControl(Modifier.fillMaxWidth()) {
                FilaInterruptor(
                    "Recordatorios de pagos",
                    config.activos,
                    { viewModel.cambiar(config.copy(activos = it)) },
                    detalle = "Un aviso al día con lo que vence y lo atrasado",
                )
            }
            if (config.activos) {
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Avisar con anticipación", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Espaciado.s), modifier = Modifier.padding(top = Espaciado.s)) {
                        listOf(0 to "El mismo día", 1 to "1 día", 2 to "2 días", 3 to "3 días", 5 to "5 días", 7 to "7 días").forEach { (d, t) ->
                            FichaFiltro(t, config.diasAnticipacion == d, { viewModel.cambiar(config.copy(diasAnticipacion = d)) })
                        }
                    }
                }
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Hora del aviso", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Espaciado.s), modifier = Modifier.padding(top = Espaciado.s)) {
                        listOf(6, 7, 8, 9, 12, 18, 20).forEach { h ->
                            FichaFiltro(etiquetaHora(h), config.hora == h, { viewModel.cambiar(config.copy(hora = h)) })
                        }
                    }
                    Text(
                        "Android puede retrasar el aviso unos minutos para ahorrar batería.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Espaciado.s),
                    )
                }
                BotonSecundario("Probar ahora", viewModel::probar, habilitado = permitido)
            }
            Text(
                "En la pantalla de bloqueo solo se muestra \"Tienes pagos que revisar\", sin montos ni nombres.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun etiquetaHora(h: Int) = when {
    h == 0 -> "12:00 a. m."
    h < 12 -> "$h:00 a. m."
    h == 12 -> "12:00 p. m."
    else -> "${h - 12}:00 p. m."
}
