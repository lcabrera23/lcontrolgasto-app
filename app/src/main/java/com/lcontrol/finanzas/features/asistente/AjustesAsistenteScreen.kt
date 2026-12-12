package com.lcontrol.finanzas.features.asistente

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.domain.asistente.ConversacionRepositorio
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Qué sale del teléfono y qué no, en cada pregunta a LControl AI. */
internal const val TEXTO_PRIVACIDAD =
    "Cada pregunta envía al servicio de LControl un resumen de tus cifras del mes: totales, porcentajes, " +
        "categorías y los 10 gastos más altos (concepto y categoría). Claude Haiku (Anthropic) redacta la respuesta " +
        "con ese resumen.\n\nNunca se envían nombres de beneficiarios, teléfonos, observaciones ni tu base de datos. " +
        "El historial del chat se queda en este teléfono. Sin conexión, el asistente responde con el análisis local."

@HiltViewModel
class AjustesAsistenteViewModel @Inject constructor(
    private val conversaciones: ConversacionRepositorio,
) : ViewModel() {
    val totalConversaciones: StateFlow<Int> = conversaciones.observarConversaciones()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val servicioConfigurado: Boolean = BuildConfig.LCONTROL_AI_URL.isNotBlank()

    fun borrarHistorial() {
        viewModelScope.launch { conversaciones.eliminarTodo() }
    }
}

@Composable
fun AjustesAsistenteScreen(onAtras: () -> Unit, viewModel: AjustesAsistenteViewModel = hiltViewModel()) {
    val total by viewModel.totalConversaciones.collectAsStateWithLifecycle()
    var confirmarBorrado by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior("LControl AI", onAtras = onAtras)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Espaciado.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espaciado.l),
        ) {
            TarjetaLControl(Modifier.fillMaxWidth()) {
                Text("Análisis en tu teléfono", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Las métricas, la evaluación y las recomendaciones se calculan siempre en este dispositivo, " +
                        "solo con lo que registraste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EtiquetaColor("Siempre activo", LControlTheme.colores.ingreso, Modifier.padding(top = Espaciado.s))
            }

            TarjetaLControl(Modifier.fillMaxWidth()) {
                Text("Respuestas con Claude Haiku", style = MaterialTheme.typography.titleSmall)
                Text(TEXTO_PRIVACIDAD, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val (estado, color) =
                    if (viewModel.servicioConfigurado) "Siempre activo · requiere conexión a internet" to LControlTheme.colores.ingreso
                    else "Servicio no configurado en esta versión" to LControlTheme.colores.vencido
                EtiquetaColor(estado, color, Modifier.padding(top = Espaciado.s))
            }

            TarjetaLControl(Modifier.fillMaxWidth()) {
                Text("Historial del chat", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (total == 0) "No hay conversaciones guardadas." else "$total conversación(es) guardadas solo en este teléfono.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BotonSecundario(
                    "Borrar todo el historial",
                    onClick = { confirmarBorrado = true },
                    modifier = Modifier.fillMaxWidth().padding(top = Espaciado.m),
                    habilitado = total > 0,
                )
            }

            Text(
                "El asistente es orientativo: no sustituye a un asesor financiero y nunca modifica tus ingresos, gastos, pagos ni préstamos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmarBorrado) {
        DialogoConfirmacion(
            titulo = "¿Borrar todo el historial?",
            mensaje = "Se eliminarán todas las conversaciones con LControl AI. Tus datos financieros no se tocan.",
            textoConfirmar = "Borrar",
            onConfirmar = { confirmarBorrado = false; viewModel.borrarHistorial() },
            onCancelar = { confirmarBorrado = false },
            destructivo = true,
        )
    }
}
