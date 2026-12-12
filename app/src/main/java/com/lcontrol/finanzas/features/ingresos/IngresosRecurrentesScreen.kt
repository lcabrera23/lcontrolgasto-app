package com.lcontrol.finanzas.features.ingresos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.lcontrol.finanzas.presentation.components.EnfocarMontoAlElegir
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.model.BorradorIngresoRecurrente
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.IngresoRecurrente
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import com.lcontrol.finanzas.navigation.RutaFormIngresoRecurrente
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoSeleccion
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.CuerpoFormulario
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
import com.lcontrol.finanzas.presentation.components.EditorRecurrencia
import com.lcontrol.finanzas.presentation.components.EstadoRecurrencia
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.FilaMovimiento
import com.lcontrol.finanzas.presentation.components.IconosCategoria
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.components.descripcion
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Lista ----------

@HiltViewModel
class IngresosRecurrentesViewModel @Inject constructor(repositorio: IngresoRepositorio) : ViewModel() {
    val plantillas: StateFlow<List<IngresoRecurrente>?> = repositorio.observarRecurrentes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun IngresosRecurrentesScreen(
    onAtras: () -> Unit,
    onNuevo: () -> Unit,
    onAbrir: (Long) -> Unit,
    viewModel: IngresosRecurrentesViewModel = hiltViewModel(),
) {
    val lista by viewModel.plantillas.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Ingresos recurrentes", onAtras = onAtras)
            val datos = lista ?: return@Column
            if (datos.isEmpty()) {
                EstadoVacio(Icons.Rounded.EventRepeat, "Sin ingresos recurrentes", "Registra tu sueldo o quincena y LControlGasto creará cada mes el ingreso esperado para que solo lo confirmes.")
            } else {
                LazyColumn(contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, top = Espaciado.s, bottom = 96.dp)) {
                    item {
                        TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                            datos.forEachIndexed { i, p ->
                                FilaMovimiento(
                                    icono = Icons.Rounded.EventRepeat,
                                    color = LControlTheme.colores.ingreso,
                                    titulo = p.descripcion,
                                    subtitulo = p.recurrencia.descripcion(),
                                    monto = p.monto,
                                    onClick = { onAbrir(p.id) },
                                    etiqueta = { EtiquetaEstadoPlantilla(p.estado) },
                                )
                                if (i < datos.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
        BotonAgregar("Recurrente", onNuevo, Modifier.align(Alignment.BottomEnd).padding(Espaciado.l))
    }
}

@Composable
fun EtiquetaEstadoPlantilla(estado: EstadoPlantilla) {
    val c = LControlTheme.colores
    EtiquetaColor(
        estado.etiqueta,
        when (estado) {
            EstadoPlantilla.ACTIVO -> c.pagado
            EstadoPlantilla.PAUSADO -> c.pendiente
            EstadoPlantilla.FINALIZADO -> c.informacion
        },
    )
}

// ---------- Formulario ----------

data class FormIngresoRecurrenteUi(
    val cargando: Boolean = true,
    val id: Long = 0,
    val monto: String = "",
    val descripcion: String = "",
    val categoriaId: Long? = null,
    val origen: String = "",
    val recurrencia: EstadoRecurrencia = EstadoRecurrencia(),
    val observaciones: String = "",
    val estado: EstadoPlantilla = EstadoPlantilla.ACTIVO,
    val errorMonto: String? = null,
    val errorCategoria: String? = null,
    val error: String? = null,
    val guardando: Boolean = false,
    val terminado: String? = null,
) {
    val esNuevo get() = id == 0L
}

@HiltViewModel
class FormIngresoRecurrenteViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val repositorio: IngresoRepositorio,
    categoriasRepo: CategoriaRepositorio,
    reloj: Reloj,
) : ViewModel() {

    private val ruta = estadoGuardado.toRoute<RutaFormIngresoRecurrente>()
    val ui = MutableStateFlow(
        FormIngresoRecurrenteUi(id = ruta.id, recurrencia = EstadoRecurrencia(fechaInicio = reloj.hoy(), mesAnual = reloj.hoy().monthValue)),
    )
    val categorias: StateFlow<List<Categoria>> = categoriasRepo.observar(TipoCategoria.INGRESO, incluirInactivas = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val p = if (ruta.id != 0L) repositorio.obtenerRecurrente(ruta.id) else null
            ui.update {
                if (p == null) {
                    it.copy(cargando = false)
                } else {
                    it.copy(
                        cargando = false, monto = FormatoMoneda.aTextoEditable(p.monto), descripcion = p.descripcion,
                        categoriaId = p.categoriaId, origen = p.origen.orEmpty(), recurrencia = EstadoRecurrencia.desde(p.recurrencia),
                        observaciones = p.observaciones.orEmpty(), estado = p.estado,
                    )
                }
            }
        }
    }

    fun cambiar(t: (FormIngresoRecurrenteUi) -> FormIngresoRecurrenteUi) = ui.update { t(it).copy(error = null) }

    fun guardar() {
        val s = ui.value
        val monto = FormatoMoneda.leer(s.monto)?.takeIf { it.esPositivo }
        if (monto == null || s.categoriaId == null) {
            ui.value = s.copy(
                errorMonto = if (monto == null) "Indica un monto mayor que cero" else null,
                errorCategoria = if (s.categoriaId == null) "Selecciona una categoría" else null,
            )
            return
        }
        val recurrencia = s.recurrencia.validar().getOrElse {
            ui.value = s.copy(error = it.message)
            return
        }
        val descripcion = s.descripcion.ifBlank { s.origen.ifBlank { categorias.value.firstOrNull { it.id == s.categoriaId }?.nombre.orEmpty() } }
        ui.value = s.copy(guardando = true, errorMonto = null, errorCategoria = null)
        viewModelScope.launch {
            runCatching {
                repositorio.guardarRecurrente(
                    BorradorIngresoRecurrente(s.id, descripcion, s.categoriaId, s.origen, monto, recurrencia, s.observaciones),
                )
            }.onSuccess { ui.update { it.copy(guardando = false, terminado = if (s.esNuevo) "Ingreso recurrente creado" else "Cambios aplicados desde hoy") } }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun cambiarEstado(estado: EstadoPlantilla) {
        viewModelScope.launch {
            runCatching { repositorio.cambiarEstadoRecurrente(ui.value.id, estado) }
                .onSuccess {
                    ui.update {
                        it.copy(
                            terminado = when (estado) {
                                EstadoPlantilla.ACTIVO -> "Reactivado: se genera desde hoy"
                                EstadoPlantilla.PAUSADO -> "Pausado: no se generarán nuevos ingresos"
                                EstadoPlantilla.FINALIZADO -> "Finalizado: el historial se conserva"
                            },
                        )
                    }
                }
                .onFailure { e -> ui.update { it.copy(error = e.message) } }
        }
    }
}

@Composable
fun FormIngresoRecurrenteScreen(onTerminar: (String?) -> Unit, viewModel: FormIngresoRecurrenteViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    var confirmarFinalizar by remember { mutableStateOf(false) }
    LaunchedEffect(s.terminado) { s.terminado?.let(onTerminar) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(if (s.esNuevo) "Nuevo ingreso recurrente" else "Ingreso recurrente", onAtras = { onTerminar(null) })
        if (s.cargando) return@Column
        val editable = s.estado != EstadoPlantilla.FINALIZADO
        CuerpoFormulario(
            Modifier.weight(1f),
            pie = {
                if (editable) BotonPrincipal(if (s.esNuevo) "Crear" else "Guardar cambios", viewModel::guardar, habilitado = !s.guardando)
                if (!s.esNuevo) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                        when (s.estado) {
                            EstadoPlantilla.ACTIVO -> BotonSecundario("Pausar", { viewModel.cambiarEstado(EstadoPlantilla.PAUSADO) }, Modifier.weight(1f))
                            EstadoPlantilla.PAUSADO -> BotonSecundario("Reactivar", { viewModel.cambiarEstado(EstadoPlantilla.ACTIVO) }, Modifier.weight(1f))
                            EstadoPlantilla.FINALIZADO -> Unit
                        }
                        if (editable) BotonSecundario("Finalizar", { confirmarFinalizar = true }, Modifier.weight(1f))
                    }
                }
            },
        ) {
            if (!s.esNuevo) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                    Text("Estado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    EtiquetaEstadoPlantilla(s.estado)
                }
                if (editable) {
                    Text(
                        "Los cambios se aplican desde hoy. Los ingresos ya recibidos y los meses pasados no se modifican.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val focoMonto = remember { FocusRequester() }
            EnfocarMontoAlElegir(s.categoriaId, s.monto.isBlank(), focoMonto)
            CampoSeleccion(
                etiqueta = "Categoría",
                seleccion = s.categoriaId,
                opciones = categorias.filter { it.activa || it.id == s.categoriaId }.map { OpcionSeleccion(it.id, it.nombre, IconosCategoria.de(it.icono)) },
                onSeleccion = { id -> viewModel.cambiar { it.copy(categoriaId = id, errorCategoria = null) } },
                color = LControlTheme.colores.ingreso,
                error = s.errorCategoria,
            )
            CampoMonto(
                s.monto,
                { v -> viewModel.cambiar { it.copy(monto = v, errorMonto = null) } },
                Modifier.focusRequester(focoMonto),
                etiqueta = "Monto esperado",
                error = s.errorMonto,
            )
            CampoTexto(s.descripcion, { v -> viewModel.cambiar { it.copy(descripcion = v) } }, "Descripción (p. ej. Sueldo)")
            CampoTexto(s.origen, { v -> viewModel.cambiar { it.copy(origen = v) } }, "Origen (empresa, cliente…)")
            EditorRecurrencia(
                s.recurrencia,
                { r -> viewModel.cambiar { it.copy(recurrencia = r) } },
                etiquetaDia = if (s.recurrencia.frecuencia == Frecuencia.MENSUAL) "Día de cobro" else "Día",
            )
            CampoTexto(s.observaciones, { v -> viewModel.cambiar { it.copy(observaciones = v) } }, "Observaciones (opcional)", unaLinea = false)
            if (s.error != null) Text(s.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (confirmarFinalizar) {
        DialogoConfirmacion(
            titulo = "¿Finalizar ingreso recurrente?",
            mensaje = "Dejará de generar ingresos a partir de hoy. Los ingresos ya registrados se conservan.",
            textoConfirmar = "Finalizar",
            onConfirmar = { confirmarFinalizar = false; viewModel.cambiarEstado(EstadoPlantilla.FINALIZADO) },
            onCancelar = { confirmarFinalizar = false },
            destructivo = true,
        )
    }
}
