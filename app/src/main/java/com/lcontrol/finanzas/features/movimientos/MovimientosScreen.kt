package com.lcontrol.finanzas.features.movimientos

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.dinero.sumar
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.Ingreso
import com.lcontrol.finanzas.domain.repository.GastoRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import com.lcontrol.finanzas.domain.model.PagoRapido
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.FichaFiltro
import com.lcontrol.finanzas.presentation.components.AvisoPagoRapido
import com.lcontrol.finanzas.presentation.components.FilaCompromiso
import com.lcontrol.finanzas.presentation.components.FilaIngreso
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.PestanasLControl
import com.lcontrol.finanzas.presentation.components.SelectorMes
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** Hoja para confirmar un ingreso esperado ajustando monto y fecha reales. */
data class ConfirmacionIngreso(val ingreso: Ingreso, val monto: String, val fecha: LocalDate, val error: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MovimientosViewModel @Inject constructor(
    gastoRepositorio: GastoRepositorio,
    private val ingresoRepositorio: IngresoRepositorio,
    private val pagoRepositorio: PagoRepositorio,
    private val reloj: Reloj,
    private val estadoGuardado: SavedStateHandle,
) : ViewModel() {

    val pestana: StateFlow<Int> = estadoGuardado.getStateFlow(CLAVE_PESTANA, 0)
    val mes: StateFlow<YearMonth> = estadoGuardado.getStateFlow(CLAVE_MES, YearMonth.from(reloj.hoy()).toString())
        .map(YearMonth::parse)
        .stateIn(viewModelScope, SharingStarted.Eagerly, YearMonth.from(reloj.hoy()))

    val filtroGasto = MutableStateFlow<EstadoCompromiso?>(null)
    val filtroIngreso = MutableStateFlow<EstadoIngreso?>(null)

    val gastos: StateFlow<List<CompromisoDetalle>?> = mes.flatMapLatest { gastoRepositorio.observarDelMes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val ingresos: StateFlow<List<Ingreso>?> = mes.flatMapLatest { ingresoRepositorio.observarDelMes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val confirmacion = MutableStateFlow<ConfirmacionIngreso?>(null)
    val mensaje = MutableStateFlow<String?>(null)
    val pagoRapido = MutableStateFlow<PagoRapido?>(null)

    /** Pago rápido: abona todo lo que falta con fecha de hoy, sin abrir el gasto. */
    fun pagar(compromisoId: Long) {
        viewModelScope.launch {
            runCatching { pagoRepositorio.pagarSaldo(compromisoId) }
                .onSuccess { pagoRapido.value = it }
                .onFailure { mensaje.value = it.message }
        }
    }

    fun deshacerPago(p: PagoRapido) {
        viewModelScope.launch { runCatching { pagoRepositorio.deshacerPagoRapido(p) }.onSuccess { mensaje.value = "Pago deshecho" } }
    }

    fun cambiarPestana(i: Int) { estadoGuardado[CLAVE_PESTANA] = i }
    fun cambiarMes(m: YearMonth) { estadoGuardado[CLAVE_MES] = m.toString() }

    fun abrirConfirmacion(i: Ingreso) {
        confirmacion.value = ConfirmacionIngreso(i, FormatoMoneda.aTextoEditable(i.monto), minOf(i.fechaRecepcion, reloj.hoy()))
    }
    fun cerrarConfirmacion() { confirmacion.value = null }
    fun cambiarConfirmacion(t: (ConfirmacionIngreso) -> ConfirmacionIngreso) = confirmacion.update { it?.let(t)?.copy(error = null) }

    fun confirmar() {
        val c = confirmacion.value ?: return
        val monto = FormatoMoneda.leer(c.monto)
        if (monto == null || !monto.esPositivo) {
            confirmacion.value = c.copy(error = "Indica un monto válido")
            return
        }
        viewModelScope.launch {
            runCatching { ingresoRepositorio.confirmarRecibido(c.ingreso.id, monto, c.fecha) }
                .onSuccess { confirmacion.value = null; mensaje.value = "Ingreso confirmado" }
                .onFailure { confirmacion.value = c.copy(error = it.message) }
        }
    }

    private companion object {
        const val CLAVE_MES = "mes"
        const val CLAVE_PESTANA = "pestana"
    }
}

@Composable
fun MovimientosScreen(
    onNuevoGasto: () -> Unit,
    onAbrirGasto: (Long) -> Unit,
    onNuevoIngreso: () -> Unit,
    onAbrirIngreso: (Long) -> Unit,
    onAbrirRecurrentes: () -> Unit,
    onAbrirGastosFijos: () -> Unit,
    viewModel: MovimientosViewModel = hiltViewModel(),
) {
    val pestana by viewModel.pestana.collectAsStateWithLifecycle()
    val mes by viewModel.mes.collectAsStateWithLifecycle()
    val confirmacion by viewModel.confirmacion.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.showSnackbar(it); viewModel.mensaje.value = null } }
    val pagoRapido by viewModel.pagoRapido.collectAsStateWithLifecycle()
    AvisoPagoRapido(pagoRapido, snackbar, viewModel::deshacerPago) { viewModel.pagoRapido.value = null }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Movimientos")
            PestanasLControl(listOf("Gastos", "Ingresos"), pestana, viewModel::cambiarPestana)
            SelectorMes(mes, viewModel::cambiarMes, Modifier.padding(horizontal = Espaciado.pantalla, vertical = Espaciado.m))
            if (pestana == 0) ListaGastos(viewModel, onAbrirGasto, onAbrirGastosFijos) else ListaIngresos(viewModel, onAbrirIngreso, onAbrirRecurrentes)
        }
        BotonAgregar(
            if (pestana == 0) "Gasto" else "Ingreso",
            if (pestana == 0) onNuevoGasto else onNuevoIngreso,
            Modifier.align(Alignment.BottomEnd).padding(Espaciado.l),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    confirmacion?.let { c ->
        HojaEdicion(
            titulo = "Confirmar ingreso recibido",
            onCerrar = viewModel::cerrarConfirmacion,
            onGuardar = viewModel::confirmar,
            error = c.error,
            textoGuardar = "Confirmar recibido",
        ) {
            Text(c.ingreso.descripcion, style = MaterialTheme.typography.titleSmall)
            CampoMonto(c.monto, { v -> viewModel.cambiarConfirmacion { it.copy(monto = v) } }, etiqueta = "Monto recibido")
            CampoFecha("Fecha de recepción", c.fecha, { f -> f?.let { viewModel.cambiarConfirmacion { it.copy(fecha = f) } } })
        }
    }
}

@Composable
private fun ListaGastos(viewModel: MovimientosViewModel, onAbrir: (Long) -> Unit, onAbrirGastosFijos: () -> Unit) {
    val lista by viewModel.gastos.collectAsStateWithLifecycle()
    val filtro by viewModel.filtroGasto.collectAsStateWithLifecycle()
    val datos = lista ?: return
    val c = LControlTheme.colores
    LazyColumn(contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(Espaciado.m)) {
        item {
            Resumen(
                "Total del mes" to (datos.map { it.monto }.sumar() to c.gasto),
                "Pagado" to (datos.map { it.pagado }.sumar() to c.pagado),
                "Por pagar" to (datos.map { it.saldo }.sumar() to c.pendiente),
            )
        }
        item { TarjetaAcceso(Icons.Rounded.EventRepeat, c.gasto, "Gastos fijos", "Casa, luz, internet y pagos de cada mes", onAbrirGastosFijos) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                FichaFiltro("Todos", filtro == null, { viewModel.filtroGasto.value = null })
                listOf(EstadoCompromiso.PENDIENTE, EstadoCompromiso.PARCIAL, EstadoCompromiso.VENCIDO, EstadoCompromiso.PAGADO).forEach { e ->
                    val n = datos.count { it.estado == e }
                    FichaFiltro(if (e == EstadoCompromiso.PARCIAL) "Con abono ($n)" else "${e.etiqueta} ($n)", filtro == e, { viewModel.filtroGasto.value = e })
                }
            }
        }
        val visibles = datos.filter { filtro == null || it.estado == filtro }
        if (visibles.isEmpty()) {
            item {
                EstadoVacio(
                    Icons.Rounded.CreditCard,
                    if (datos.isEmpty()) "Sin gastos este mes" else "Nada con este filtro",
                    if (datos.isEmpty()) "Toca \"+ Gasto\" para registrar lo que debes pagar." else "Prueba con otro estado.",
                )
            }
        } else {
            item {
                TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                    visibles.forEachIndexed { i, g ->
                        FilaCompromiso(g, onClick = { onAbrir(g.id) }, onPagar = { viewModel.pagar(g.id) })
                        if (i < visibles.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListaIngresos(viewModel: MovimientosViewModel, onAbrir: (Long) -> Unit, onAbrirRecurrentes: () -> Unit) {
    val lista by viewModel.ingresos.collectAsStateWithLifecycle()
    val filtro by viewModel.filtroIngreso.collectAsStateWithLifecycle()
    val datos = lista ?: return
    val c = LControlTheme.colores
    LazyColumn(contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(Espaciado.m)) {
        item {
            Resumen(
                "Recibido" to (datos.filter { it.estado == EstadoIngreso.RECIBIDO }.map { it.monto }.sumar() to c.ingreso),
                "Esperado" to (datos.filter { it.estado == EstadoIngreso.ESPERADO }.map { it.monto }.sumar() to c.pendiente),
            )
        }
        item { TarjetaAcceso(Icons.Rounded.EventRepeat, c.ingreso, "Ingresos recurrentes", "Sueldo, quincenas y entradas fijas", onAbrirRecurrentes) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                FichaFiltro("Todos", filtro == null, { viewModel.filtroIngreso.value = null })
                EstadoIngreso.entries.forEach { e ->
                    FichaFiltro("${e.etiqueta} (${datos.count { it.estado == e }})", filtro == e, { viewModel.filtroIngreso.value = e })
                }
            }
        }
        val visibles = datos.filter { filtro == null || it.estado == filtro }
        if (visibles.isEmpty()) {
            item {
                EstadoVacio(
                    Icons.Rounded.ArrowDownward,
                    if (datos.isEmpty()) "Sin ingresos este mes" else "Nada con este filtro",
                    if (datos.isEmpty()) "Registra tu sueldo como recurrente o toca \"+ Ingreso\" para uno extraordinario." else "Prueba con otro estado.",
                )
            }
        } else {
            item {
                TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                    visibles.forEachIndexed { i, ing ->
                        FilaIngreso(
                            ing,
                            onClick = { onAbrir(ing.id) },
                            onConfirmar = if (ing.estado == EstadoIngreso.ESPERADO) ({ viewModel.abrirConfirmacion(ing) }) else null,
                        )
                        if (i < visibles.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            if (visibles.any { it.estado == EstadoIngreso.ESPERADO }) {
                item {
                    Text(
                        "Toca ✓ para confirmar un ingreso esperado cuando lo recibas, o tócalo para editarlo o eliminarlo. Solo los recibidos cuentan en tu balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Fila de totales del período en la parte superior de cada lista. */
@Composable
private fun Resumen(vararg valores: Pair<String, Pair<Dinero, ColorSemantico>>) {
    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.m) {
        Row(Modifier.fillMaxWidth()) {
            valores.forEach { (titulo, par) ->
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Espaciado.xxs))
                    Text(par.first.formatear(), style = EstilosImporte.lista, color = par.second.contenido, maxLines = 1)
                }
            }
        }
    }
}

/** Acceso a la pantalla de plantillas recurrentes desde la lista del mes. */
@Composable
private fun TarjetaAcceso(icono: ImageVector, color: ColorSemantico, titulo: String, detalle: String, onClick: () -> Unit) {
    TarjetaLControl(Modifier.fillMaxWidth(), onClick = onClick, relleno = Espaciado.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(icono, color)
            Column(Modifier.weight(1f).padding(horizontal = Espaciado.m)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
