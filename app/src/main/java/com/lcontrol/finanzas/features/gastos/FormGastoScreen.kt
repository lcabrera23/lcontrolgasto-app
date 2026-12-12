package com.lcontrol.finanzas.features.gastos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.lcontrol.finanzas.presentation.components.EnfocarMontoAlElegir
import com.lcontrol.finanzas.presentation.components.SeccionPlegable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.UltimaFecha
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.BorradorGasto
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRepositorio
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import com.lcontrol.finanzas.navigation.RutaFormGasto
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoSeleccion
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.CuerpoFormulario
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.HojaNombreRapido
import com.lcontrol.finanzas.presentation.components.IconosCategoria
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.components.SelectorOpciones
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class FormGastoUi(
    val cargando: Boolean = true,
    val id: Long = 0,
    val monto: String = "",
    val descripcion: String = "",
    val categoriaId: Long? = null,
    val beneficiarioId: Long? = null,
    val fechaRegistro: LocalDate = LocalDate.now(),
    val fechaVencimiento: LocalDate = LocalDate.now(),
    val tipoGasto: TipoGasto = TipoGasto.VARIABLE,
    val observaciones: String = "",
    val pagadoAhora: Boolean = false,
    val metodoPago: MetodoPago = MetodoPago.EFECTIVO,
    val errorMonto: String? = null,
    val errorCategoria: String? = null,
    val error: String? = null,
    val guardando: Boolean = false,
    /** Mensaje final; no nulo = volver atrás. */
    val terminado: String? = null,
) {
    val esNuevo get() = id == 0L
}

/** Alta rápida abierta desde el formulario. */
enum class AltaRapida { CATEGORIA, BENEFICIARIO }

@HiltViewModel
class FormGastoViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val gastos: GastoRepositorio,
    private val categoriasRepo: CategoriaRepositorio,
    private val beneficiariosRepo: BeneficiarioRepositorio,
    reloj: Reloj,
    private val ultimaFecha: UltimaFecha,
) : ViewModel() {

    private val ruta = estadoGuardado.toRoute<RutaFormGasto>()
    val ui = MutableStateFlow(FormGastoUi(id = ruta.id, fechaRegistro = reloj.hoy(), fechaVencimiento = ultimaFecha.propuesta()))

    val categorias: StateFlow<List<Categoria>> = categoriasRepo.observar(TipoCategoria.GASTO, incluirInactivas = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val beneficiarios: StateFlow<List<Beneficiario>> = beneficiariosRepo.observar(incluirInactivos = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val altaRapida = MutableStateFlow<AltaRapida?>(null)
    val errorAltaRapida = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val b = if (ruta.id != 0L) gastos.obtenerBorrador(ruta.id) else null
            ui.update {
                if (b == null) {
                    it.copy(cargando = false)
                } else {
                    it.copy(
                        cargando = false, monto = FormatoMoneda.aTextoEditable(b.monto), descripcion = b.descripcion,
                        categoriaId = b.categoriaId, beneficiarioId = b.beneficiarioId, fechaRegistro = b.fechaRegistro,
                        fechaVencimiento = b.fechaVencimiento, tipoGasto = b.tipoGasto, observaciones = b.observaciones.orEmpty(),
                    )
                }
            }
        }
    }

    fun cambiar(t: (FormGastoUi) -> FormGastoUi) = ui.update { t(it).copy(error = null) }

    fun guardar() {
        val s = ui.value
        val monto = FormatoMoneda.leer(s.monto)?.takeIf { it.esPositivo }
        val errorMonto = if (monto == null) "Indica un monto mayor que cero" else null
        val errorCategoria = if (s.categoriaId == null) "Selecciona una categoría" else null
        if (errorMonto != null || errorCategoria != null || monto == null || s.categoriaId == null) {
            ui.value = s.copy(errorMonto = errorMonto, errorCategoria = errorCategoria)
            return
        }
        // Como en la web: si no se escribe descripción se usa el beneficiario o la categoría.
        val descripcion = s.descripcion.ifBlank {
            beneficiarios.value.firstOrNull { it.id == s.beneficiarioId }?.nombre
                ?: categorias.value.firstOrNull { it.id == s.categoriaId }?.nombre.orEmpty()
        }
        ui.value = s.copy(guardando = true, errorMonto = null, errorCategoria = null)
        viewModelScope.launch {
            runCatching {
                gastos.guardar(
                    BorradorGasto(
                        id = s.id, descripcion = descripcion, categoriaId = s.categoriaId, beneficiarioId = s.beneficiarioId,
                        monto = monto, fechaRegistro = s.fechaRegistro, fechaVencimiento = s.fechaVencimiento, tipoGasto = s.tipoGasto,
                        observaciones = s.observaciones, pagadoAhora = s.esNuevo && s.pagadoAhora,
                        metodoPago = if (s.pagadoAhora) s.metodoPago else null,
                    ),
                )
            }.onSuccess {
                if (s.esNuevo) ultimaFecha.recordar(s.fechaVencimiento)
                ui.update { it.copy(guardando = false, terminado = if (s.esNuevo) "Gasto registrado" else "Gasto actualizado") }
            }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun eliminar() {
        viewModelScope.launch {
            val r = gastos.eliminar(ui.value.id)
            ui.update { it.copy(terminado = if (r == ResultadoEliminacion.DESACTIVADO) "Gasto anulado: su historial se conserva" else "Gasto eliminado") }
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
fun FormGastoScreen(onTerminar: (String?) -> Unit, viewModel: FormGastoViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    val beneficiarios by viewModel.beneficiarios.collectAsStateWithLifecycle()
    val altaRapida by viewModel.altaRapida.collectAsStateWithLifecycle()
    val errorAlta by viewModel.errorAltaRapida.collectAsStateWithLifecycle()
    var confirmarEliminar by remember { mutableStateOf(false) }
    LaunchedEffect(s.terminado) { s.terminado?.let(onTerminar) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(
            if (s.esNuevo) "Nuevo gasto" else "Editar gasto",
            onAtras = { onTerminar(null) },
            acciones = {
                if (!s.esNuevo) {
                    IconButton(onClick = { confirmarEliminar = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Eliminar gasto", tint = MaterialTheme.colorScheme.error) }
                }
            },
        )
        if (s.cargando) return@Column
        CuerpoFormulario(
            Modifier.weight(1f),
            pie = { BotonPrincipal(if (s.esNuevo) "Guardar gasto" else "Guardar cambios", viewModel::guardar, habilitado = !s.guardando) },
        ) {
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
            CampoMonto(s.monto, { v -> viewModel.cambiar { it.copy(monto = v, errorMonto = null) } }, Modifier.focusRequester(focoMonto), error = s.errorMonto)
            CampoFecha("Fecha de vencimiento", s.fechaVencimiento, { f -> f?.let { viewModel.cambiar { it.copy(fechaVencimiento = f) } } })
            if (s.esNuevo) {
                FilaInterruptor(
                    "Ya está pagado",
                    s.pagadoAhora,
                    { v -> viewModel.cambiar { it.copy(pagadoAhora = v) } },
                    detalle = "Registra también el pago completo de hoy",
                )
                if (s.pagadoAhora) {
                    SelectorOpciones(
                        etiqueta = "Método de pago",
                        opciones = MetodoPago.entries.map { OpcionSeleccion(it, it.etiqueta) },
                        seleccion = s.metodoPago,
                        onSeleccion = { m -> viewModel.cambiar { it.copy(metodoPago = m) } },
                    )
                }
            }
            // Lo opcional queda plegado; al editar se abre si ya trae datos para no esconderlos.
            SeccionPlegable(
                "Más detalles",
                expandidaInicial = !s.esNuevo &&
                    (s.beneficiarioId != null || s.descripcion.isNotBlank() || s.observaciones.isNotBlank() || s.tipoGasto != TipoGasto.VARIABLE),
            ) {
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
                CampoTexto(s.descripcion, { v -> viewModel.cambiar { it.copy(descripcion = v) } }, "Descripción (opcional)")
                SelectorOpciones(
                    etiqueta = "Tipo de gasto",
                    opciones = TipoGasto.entries.map { OpcionSeleccion(it, it.etiqueta) },
                    seleccion = s.tipoGasto,
                    onSeleccion = { t -> viewModel.cambiar { it.copy(tipoGasto = t) } },
                )
                CampoTexto(s.observaciones, { v -> viewModel.cambiar { it.copy(observaciones = v) } }, "Observaciones (opcional)", unaLinea = false)
            }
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
    if (confirmarEliminar) {
        DialogoConfirmacion(
            titulo = "¿Eliminar gasto?",
            mensaje = "Si tiene pagos registrados no se borra: se anula y su historial se conserva.",
            textoConfirmar = "Eliminar",
            onConfirmar = { confirmarEliminar = false; viewModel.eliminar() },
            onCancelar = { confirmarEliminar = false },
            destructivo = true,
        )
    }
}
