package com.lcontrol.finanzas.features.ingresos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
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
import com.lcontrol.finanzas.domain.model.BorradorIngreso
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoIngreso
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import com.lcontrol.finanzas.navigation.RutaFormIngreso
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoSeleccion
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.CuerpoFormulario
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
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

data class FormIngresoUi(
    val cargando: Boolean = true,
    val id: Long = 0,
    val monto: String = "",
    val descripcion: String = "",
    val categoriaId: Long? = null,
    val origen: String = "",
    val fecha: LocalDate = LocalDate.now(),
    val tipo: TipoIngreso = TipoIngreso.EXTRAORDINARIO,
    val estado: EstadoIngreso = EstadoIngreso.RECIBIDO,
    val observaciones: String = "",
    val generado: Boolean = false,
    val errorMonto: String? = null,
    val errorCategoria: String? = null,
    val error: String? = null,
    val guardando: Boolean = false,
    val terminado: String? = null,
) {
    val esNuevo get() = id == 0L
}

@HiltViewModel
class FormIngresoViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val ingresos: IngresoRepositorio,
    private val categoriasRepo: CategoriaRepositorio,
    private val ultimaFecha: UltimaFecha,
    private val reloj: Reloj,
) : ViewModel() {

    private val ruta = estadoGuardado.toRoute<RutaFormIngreso>()
    val ui = MutableStateFlow(FormIngresoUi(id = ruta.id, fecha = ultimaFecha.propuesta()))
    val categorias: StateFlow<List<Categoria>> = categoriasRepo.observar(TipoCategoria.INGRESO, incluirInactivas = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val altaCategoria = MutableStateFlow(false)
    val errorAlta = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val i = if (ruta.id != 0L) ingresos.obtener(ruta.id) else null
            ui.update {
                if (i == null) {
                    it.copy(cargando = false)
                } else {
                    it.copy(
                        cargando = false, monto = FormatoMoneda.aTextoEditable(i.monto), descripcion = i.descripcion,
                        categoriaId = i.categoriaId, origen = i.origen.orEmpty(), fecha = i.fechaRecepcion, tipo = i.tipo,
                        estado = i.estado, observaciones = i.observaciones.orEmpty(), generado = i.ingresoRecurrenteId != null,
                    )
                }
            }
        }
    }

    fun cambiar(t: (FormIngresoUi) -> FormIngresoUi) = ui.update { t(it).copy(error = null) }

    /** Al marcarlo recibido, una fecha futura pasa a hoy. */
    fun cambiarEstado(e: EstadoIngreso) = cambiar {
        it.copy(estado = e, fecha = if (e == EstadoIngreso.RECIBIDO) minOf(it.fecha, reloj.hoy()) else it.fecha)
    }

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
        val descripcion = s.descripcion.ifBlank { s.origen.ifBlank { categorias.value.firstOrNull { it.id == s.categoriaId }?.nombre.orEmpty() } }
        ui.value = s.copy(guardando = true, errorMonto = null, errorCategoria = null)
        viewModelScope.launch {
            runCatching {
                ingresos.guardar(
                    BorradorIngreso(
                        id = s.id, descripcion = descripcion, categoriaId = s.categoriaId, origen = s.origen, monto = monto,
                        fechaRecepcion = s.fecha, tipo = s.tipo, estado = s.estado, observaciones = s.observaciones,
                    ),
                )
            }.onSuccess {
                if (s.esNuevo) ultimaFecha.recordar(s.fecha)
                ui.update { it.copy(guardando = false, terminado = if (s.esNuevo) "Ingreso registrado" else "Ingreso actualizado") }
            }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun eliminar() {
        viewModelScope.launch {
            ingresos.eliminar(ui.value.id)
            ui.update { it.copy(terminado = if (it.generado) "Marcado como no recibido" else "Ingreso eliminado") }
        }
    }

    fun crearCategoria(nombre: String) {
        viewModelScope.launch {
            runCatching { categoriasRepo.guardar(0, nombre, TipoCategoria.INGRESO, "extra", true) }
                .onSuccess { id -> ui.update { it.copy(categoriaId = id, errorCategoria = null) }; altaCategoria.value = false; errorAlta.value = null }
                .onFailure { errorAlta.value = it.message }
        }
    }
}

@Composable
fun FormIngresoScreen(onTerminar: (String?) -> Unit, viewModel: FormIngresoViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    val alta by viewModel.altaCategoria.collectAsStateWithLifecycle()
    val errorAlta by viewModel.errorAlta.collectAsStateWithLifecycle()
    var confirmarEliminar by remember { mutableStateOf(false) }
    LaunchedEffect(s.terminado) { s.terminado?.let(onTerminar) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(
            if (s.esNuevo) "Nuevo ingreso" else "Editar ingreso",
            onAtras = { onTerminar(null) },
            acciones = {
                if (!s.esNuevo) IconButton(onClick = { confirmarEliminar = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Eliminar ingreso", tint = MaterialTheme.colorScheme.error) }
            },
        )
        if (s.cargando) return@Column
        CuerpoFormulario(
            Modifier.weight(1f),
            pie = { BotonPrincipal(if (s.esNuevo) "Guardar ingreso" else "Guardar cambios", viewModel::guardar, habilitado = !s.guardando) },
        ) {
            val focoMonto = remember { FocusRequester() }
            EnfocarMontoAlElegir(s.categoriaId, s.monto.isBlank(), focoMonto)
            CampoSeleccion(
                etiqueta = "Categoría",
                seleccion = s.categoriaId,
                opciones = categorias.filter { it.activa || it.id == s.categoriaId }.map { OpcionSeleccion(it.id, it.nombre, IconosCategoria.de(it.icono)) },
                onSeleccion = { id -> viewModel.cambiar { it.copy(categoriaId = id, errorCategoria = null) } },
                accionNueva = "Nueva categoría",
                onAccionNueva = { viewModel.altaCategoria.value = true },
                color = LControlTheme.colores.ingreso,
                error = s.errorCategoria,
            )
            CampoMonto(s.monto, { v -> viewModel.cambiar { it.copy(monto = v, errorMonto = null) } }, Modifier.focusRequester(focoMonto), error = s.errorMonto)
            CampoFecha("Fecha de recepción", s.fecha, { f -> f?.let { viewModel.cambiar { it.copy(fecha = f) } } })
            SelectorOpciones(
                etiqueta = "Estado",
                opciones = listOf(EstadoIngreso.RECIBIDO, EstadoIngreso.ESPERADO).map { OpcionSeleccion(it, it.etiqueta) },
                seleccion = s.estado,
                onSeleccion = viewModel::cambiarEstado,
            )
            Text(
                if (s.estado == EstadoIngreso.ESPERADO) "Los esperados no cuentan en tu balance hasta que los confirmes." else "Cuenta en tu balance desde la fecha de recepción.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Lo opcional queda plegado; al editar se abre si ya trae datos para no esconderlos.
            SeccionPlegable(
                "Más detalles",
                expandidaInicial = !s.esNuevo && (s.descripcion.isNotBlank() || s.origen.isNotBlank() || s.observaciones.isNotBlank()),
            ) {
                CampoTexto(s.descripcion, { v -> viewModel.cambiar { it.copy(descripcion = v) } }, "Descripción (opcional)")
                CampoTexto(s.origen, { v -> viewModel.cambiar { it.copy(origen = v) } }, "Origen (empresa, cliente…)")
                CampoTexto(s.observaciones, { v -> viewModel.cambiar { it.copy(observaciones = v) } }, "Observaciones (opcional)", unaLinea = false)
            }
            if (s.error != null) Text(s.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (alta) {
        HojaNombreRapido("Nueva categoría de ingreso", "Nombre", errorAlta, { viewModel.altaCategoria.value = false; viewModel.errorAlta.value = null }, viewModel::crearCategoria)
    }
    if (confirmarEliminar) {
        DialogoConfirmacion(
            titulo = if (s.generado) "¿Marcar como no recibido?" else "¿Eliminar ingreso?",
            mensaje = if (s.generado) {
                "Viene de un ingreso recurrente: se conservará marcado como no recibido para que no se vuelva a generar."
            } else {
                "Esta acción no se puede deshacer."
            },
            textoConfirmar = if (s.generado) "Marcar" else "Eliminar",
            onConfirmar = { confirmarEliminar = false; viewModel.eliminar() },
            onCancelar = { confirmarEliminar = false },
            destructivo = true,
        )
    }
}
