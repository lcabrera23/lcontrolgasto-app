package com.lcontrol.finanzas.features.gastos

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
import androidx.compose.material.icons.rounded.Person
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
import com.lcontrol.finanzas.core.dinero.sumar
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.BorradorGastoRecurrente
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.GastoRecurrente
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoMonto
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import com.lcontrol.finanzas.features.ingresos.EtiquetaEstadoPlantilla
import com.lcontrol.finanzas.navigation.RutaFormGastoRecurrente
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
import com.lcontrol.finanzas.presentation.components.FilaMovimiento
import com.lcontrol.finanzas.presentation.components.HojaNombreRapido
import com.lcontrol.finanzas.presentation.components.IconosCategoria
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.components.SelectorOpciones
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
class GastosRecurrentesViewModel @Inject constructor(repositorio: GastoRecurrenteRepositorio) : ViewModel() {
    val plantillas: StateFlow<List<GastoRecurrente>?> = repositorio.observar()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun GastosRecurrentesScreen(
    onAtras: () -> Unit,
    onNuevo: () -> Unit,
    onAbrir: (Long) -> Unit,
    viewModel: GastosRecurrentesViewModel = hiltViewModel(),
) {
    val lista by viewModel.plantillas.collectAsStateWithLifecycle()
    val c = LControlTheme.colores
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Gastos fijos", onAtras = onAtras)
            val datos = lista ?: return@Column
            if (datos.isEmpty()) {
                EstadoVacio(
                    Icons.Rounded.EventRepeat,
                    "Sin gastos fijos",
                    "Registra la casa, la luz, el internet o lo que le pagas a alguien cada mes y LControlGasto creará cada compromiso con su vencimiento.",
                )
            } else {
                val activos = datos.filter { it.estado == EstadoPlantilla.ACTIVO }
                LazyColumn(
                    contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, top = Espaciado.s, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(Espaciado.m),
                ) {
                    item {
                        TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.m) {
                            Text("Activos: ${activos.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Mensuales ${activos.filter { it.recurrencia.frecuencia == Frecuencia.MENSUAL }.map { it.monto }.sumar().formatear()}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    item {
                        TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                            datos.forEachIndexed { i, p ->
                                FilaMovimiento(
                                    icono = IconosCategoria.de(p.categoriaIcono),
                                    color = c.gasto,
                                    titulo = p.nombre,
                                    subtitulo = listOfNotNull(
                                        p.recurrencia.descripcion(),
                                        p.beneficiario?.takeIf { !it.equals(p.nombre, ignoreCase = true) },
                                        if (p.tipoMonto == TipoMonto.VARIABLE) "Variable" else null,
                                    ).joinToString(" · "),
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
        BotonAgregar("Gasto fijo", onNuevo, Modifier.align(Alignment.BottomEnd).padding(Espaciado.l))
    }
}

// ---------- Formulario ----------

data class FormGastoRecurrenteUi(
    val cargando: Boolean = true,
    val id: Long = 0,
    val monto: String = "",
    val nombre: String = "",
    val categoriaId: Long? = null,
    val beneficiarioId: Long? = null,
    val tipoMonto: TipoMonto = TipoMonto.FIJO,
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
class FormGastoRecurrenteViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val repositorio: GastoRecurrenteRepositorio,
    private val categoriasRepo: CategoriaRepositorio,
    private val beneficiariosRepo: BeneficiarioRepositorio,
    reloj: Reloj,
) : ViewModel() {

    private val ruta = estadoGuardado.toRoute<RutaFormGastoRecurrente>()
    val ui = MutableStateFlow(
        FormGastoRecurrenteUi(id = ruta.id, recurrencia = EstadoRecurrencia(fechaInicio = reloj.hoy(), mesAnual = reloj.hoy().monthValue)),
    )
    val categorias: StateFlow<List<Categoria>> = categoriasRepo.observar(TipoCategoria.GASTO, incluirInactivas = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val beneficiarios: StateFlow<List<Beneficiario>> = beneficiariosRepo.observar(incluirInactivos = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val altaRapida = MutableStateFlow<AltaRapida?>(null)
    val errorAltaRapida = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val p = if (ruta.id != 0L) repositorio.obtener(ruta.id) else null
            ui.update {
                if (p == null) {
                    it.copy(cargando = false)
                } else {
                    it.copy(
                        cargando = false, monto = FormatoMoneda.aTextoEditable(p.monto), nombre = p.nombre, categoriaId = p.categoriaId,
                        beneficiarioId = p.beneficiarioId, tipoMonto = p.tipoMonto, recurrencia = EstadoRecurrencia.desde(p.recurrencia),
                        observaciones = p.observaciones.orEmpty(), estado = p.estado,
                    )
                }
            }
        }
    }

    fun cambiar(t: (FormGastoRecurrenteUi) -> FormGastoRecurrenteUi) = ui.update { t(it).copy(error = null) }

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
        // Como en la web: si no se escribe nombre se usa el beneficiario o la categoría.
        val nombre = s.nombre.ifBlank {
            beneficiarios.value.firstOrNull { it.id == s.beneficiarioId }?.nombre
                ?: categorias.value.firstOrNull { it.id == s.categoriaId }?.nombre.orEmpty()
        }
        ui.value = s.copy(guardando = true, errorMonto = null, errorCategoria = null)
        viewModelScope.launch {
            runCatching {
                repositorio.guardar(
                    BorradorGastoRecurrente(s.id, nombre, s.categoriaId, s.beneficiarioId, monto, s.tipoMonto, recurrencia, s.observaciones),
                )
            }.onSuccess { ui.update { it.copy(guardando = false, terminado = if (s.esNuevo) "Gasto fijo creado" else "Cambios aplicados desde hoy") } }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun cambiarEstado(estado: EstadoPlantilla) {
        viewModelScope.launch {
            runCatching { repositorio.cambiarEstado(ui.value.id, estado) }
                .onSuccess {
                    ui.update {
                        it.copy(
                            terminado = when (estado) {
                                EstadoPlantilla.ACTIVO -> "Reactivado: se genera desde hoy"
                                EstadoPlantilla.PAUSADO -> "Pausado: no se generarán nuevos compromisos"
                                EstadoPlantilla.FINALIZADO -> "Finalizado: el historial se conserva"
                            },
                        )
                    }
                }
                .onFailure { e -> ui.update { it.copy(error = e.message) } }
        }
    }

    fun crearRapido(nombre: String) {
        val tipo = altaRapida.value ?: return
        viewModelScope.launch {
            runCatching {
                when (tipo) {
                    AltaRapida.CATEGORIA -> categoriasRepo.guardar(0, nombre, TipoCategoria.GASTO, "otros", true)
                    AltaRapida.BENEFICIARIO -> beneficiariosRepo.guardar(0, nombre, null, null, true)
                }
            }.onSuccess { id ->
                ui.update { if (tipo == AltaRapida.CATEGORIA) it.copy(categoriaId = id, errorCategoria = null) else it.copy(beneficiarioId = id) }
                altaRapida.value = null
                errorAltaRapida.value = null
            }.onFailure { errorAltaRapida.value = it.message }
        }
    }
}

@Composable
fun FormGastoRecurrenteScreen(onTerminar: (String?) -> Unit, viewModel: FormGastoRecurrenteViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    val beneficiarios by viewModel.beneficiarios.collectAsStateWithLifecycle()
    val altaRapida by viewModel.altaRapida.collectAsStateWithLifecycle()
    val errorAlta by viewModel.errorAltaRapida.collectAsStateWithLifecycle()
    var confirmarFinalizar by remember { mutableStateOf(false) }
    LaunchedEffect(s.terminado) { s.terminado?.let(onTerminar) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(if (s.esNuevo) "Nuevo gasto fijo" else "Gasto fijo", onAtras = { onTerminar(null) })
        if (s.cargando) return@Column
        val editable = s.estado != EstadoPlantilla.FINALIZADO
        CuerpoFormulario(
            Modifier.weight(1f),
            pie = {
                if (editable) BotonPrincipal(if (s.esNuevo) "Crear gasto fijo" else "Guardar cambios", viewModel::guardar, habilitado = !s.guardando)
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
                        "Los cambios se aplican desde hoy a los compromisos que no tienen pagos. Los meses pasados y lo ya pagado no se modifican.",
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
                accionNueva = "Nueva categoría",
                onAccionNueva = { viewModel.altaRapida.value = AltaRapida.CATEGORIA },
                error = s.errorCategoria,
            )
            CampoMonto(
                s.monto,
                { v -> viewModel.cambiar { it.copy(monto = v, errorMonto = null) } },
                Modifier.focusRequester(focoMonto),
                etiqueta = if (s.tipoMonto == TipoMonto.VARIABLE) "Monto estimado" else "Monto",
                error = s.errorMonto,
            )
            SelectorOpciones(
                etiqueta = "Tipo de monto",
                opciones = TipoMonto.entries.map { OpcionSeleccion(it, it.etiqueta) },
                seleccion = s.tipoMonto,
                onSeleccion = { t -> viewModel.cambiar { it.copy(tipoMonto = t) } },
            )
            if (s.tipoMonto == TipoMonto.VARIABLE) {
                Text(
                    "Para gastos como la luz: cada mes podrás ajustar el monto real del compromiso antes de pagarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CampoSeleccion(
                etiqueta = "Beneficiario (opcional)",
                seleccion = s.beneficiarioId,
                opciones = beneficiarios.filter { it.activo || it.id == s.beneficiarioId }.map { OpcionSeleccion(it.id, it.nombre, Icons.Rounded.Person) },
                onSeleccion = { id -> viewModel.cambiar { it.copy(beneficiarioId = id) } },
                textoNinguno = "Ninguno",
                accionNueva = "Nuevo beneficiario",
                onAccionNueva = { viewModel.altaRapida.value = AltaRapida.BENEFICIARIO },
                color = LControlTheme.colores.prestamo,
            )
            CampoTexto(s.nombre, { v -> viewModel.cambiar { it.copy(nombre = v) } }, "Nombre (p. ej. Internet)")
            EditorRecurrencia(
                s.recurrencia,
                { r -> viewModel.cambiar { it.copy(recurrencia = r) } },
                etiquetaDia = if (s.recurrencia.frecuencia == Frecuencia.MENSUAL) "Día de pago" else "Día",
            )
            CampoTexto(s.observaciones, { v -> viewModel.cambiar { it.copy(observaciones = v) } }, "Observaciones (opcional)", unaLinea = false)
            if (s.error != null) Text(s.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }

    altaRapida?.let { tipo ->
        HojaNombreRapido(
            titulo = if (tipo == AltaRapida.CATEGORIA) "Nueva categoría" else "Nuevo beneficiario",
            etiqueta = "Nombre",
            error = errorAlta,
            onCerrar = { viewModel.altaRapida.value = null; viewModel.errorAltaRapida.value = null },
            onCrear = viewModel::crearRapido,
        )
    }

    if (confirmarFinalizar) {
        DialogoConfirmacion(
            titulo = "¿Finalizar gasto fijo?",
            mensaje = "Dejará de generar compromisos a partir de hoy y se quitan los próximos que no tengan pagos. Lo ya registrado se conserva.",
            textoConfirmar = "Finalizar",
            onConfirmar = { confirmarFinalizar = false; viewModel.cambiarEstado(EstadoPlantilla.FINALIZADO) },
            onCancelar = { confirmarFinalizar = false },
            destructivo = true,
        )
    }
}
