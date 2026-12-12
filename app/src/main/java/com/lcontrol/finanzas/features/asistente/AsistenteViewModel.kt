package com.lcontrol.finanzas.features.asistente

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.asistente.Conversacion
import com.lcontrol.finanzas.domain.asistente.ConversacionRepositorio
import com.lcontrol.finanzas.domain.asistente.MensajeAsistente
import com.lcontrol.finanzas.domain.asistente.RespondedorLocal
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import com.lcontrol.finanzas.domain.asistente.TurnoPrevio
import com.lcontrol.finanzas.domain.usecase.AnalisisActual
import com.lcontrol.finanzas.domain.usecase.ResponderPreguntaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

val PREGUNTAS_SUGERIDAS = listOf(
    "Analiza mis finanzas",
    "¿Qué debo pagar primero?",
    "Hazme un plan de pagos",
    "¿Qué debo mejorar?",
    "¿Cuánto puedo ahorrar?",
    "¿Dónde gasto más dinero?",
    "¿Cómo están mis deudas?",
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AsistenteViewModel @Inject constructor(
    private val responder: ResponderPreguntaUseCase,
    private val conversaciones: ConversacionRepositorio,
    private val reloj: Reloj,
) : ViewModel() {

    private val _actual = MutableStateFlow<AnalisisActual?>(null)
    val actual: StateFlow<AnalisisActual?> = _actual.asStateFlow()

    private val _conversacionId = MutableStateFlow<Long?>(null)
    val conversacionId: StateFlow<Long?> = _conversacionId.asStateFlow()

    private val _pensando = MutableStateFlow(false)
    val pensando: StateFlow<Boolean> = _pensando.asStateFlow()

    val mensajes: StateFlow<List<MensajeAsistente>> = _conversacionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else conversaciones.observarMensajes(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val historial: StateFlow<List<Conversacion>> = conversaciones.observarConversaciones()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Texto de la respuesta mientras Claude la escribe; null cuando no hay ninguna en curso. */
    private val _borrador = MutableStateFlow<String?>(null)
    val borrador: StateFlow<String?> = _borrador.asStateFlow()

    init {
        refrescar()
    }

    /** Recalcula los indicadores con los datos actuales (al abrir la pantalla). */
    fun refrescar() {
        viewModelScope.launch { _actual.value = responder.analizar() }
    }

    fun bienvenida(a: AnalisisActual): String = RespondedorLocal.bienvenida(a.analisis, a.evaluacion)

    fun enviar(texto: String) {
        val pregunta = texto.trim()
        if (pregunta.isEmpty() || _pensando.value) return
        _pensando.value = true
        viewModelScope.launch {
            try {
                val id = _conversacionId.value ?: conversaciones.crear(pregunta).also { _conversacionId.value = it }
                // Seguimiento: últimos turnos en texto; las cifras se vuelven a calcular en cada pregunta.
                val previos = conversaciones.ultimos(id, MAX_TURNOS_PREVIOS).map { TurnoPrevio(it.rol, it.texto) }
                conversaciones.agregar(MensajeAsistente(conversacionId = id, rol = RolMensaje.USUARIO, texto = pregunta, creadoEn = ahora()))
                val r = responder(pregunta, previos) { parcial -> _borrador.value = parcial }
                _actual.value = r.actual
                conversaciones.agregar(
                    MensajeAsistente(
                        conversacionId = id,
                        rol = RolMensaje.ASISTENTE,
                        texto = r.respuesta.texto,
                        origen = r.origen,
                        recomendaciones = r.respuesta.recomendaciones,
                        aviso = r.aviso,
                        creadoEn = ahora(),
                    ),
                )
                // El borrador sigue visible hasta que el mensaje guardado aparece en la lista (sin parpadeo).
                withTimeoutOrNull(1_000) { mensajes.first { it.lastOrNull()?.rol == RolMensaje.ASISTENTE && it.last().texto == r.respuesta.texto } }
            } finally {
                _borrador.value = null
                _pensando.value = false
            }
        }
    }

    fun nuevaConversacion() { _conversacionId.value = null }

    fun abrir(id: Long) { _conversacionId.value = id }

    fun eliminar(id: Long) {
        viewModelScope.launch {
            conversaciones.eliminar(id)
            if (_conversacionId.value == id) _conversacionId.value = null
        }
    }

    fun eliminarTodo() {
        viewModelScope.launch {
            conversaciones.eliminarTodo()
            _conversacionId.value = null
        }
    }

    /** Milisegundos crecientes aunque dos mensajes se guarden en el mismo instante. */
    private var ultimo = 0L
    private fun ahora(): Long = maxOf(reloj.ahora().toEpochMilli(), ultimo + 1).also { ultimo = it }

    private companion object {
        const val MAX_TURNOS_PREVIOS = 10
    }
}
