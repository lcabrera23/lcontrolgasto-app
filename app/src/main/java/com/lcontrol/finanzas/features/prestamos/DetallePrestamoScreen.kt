package com.lcontrol.finanzas.features.prestamos

import androidx.compose.foundation.layout.Arrangement
import com.lcontrol.finanzas.presentation.components.avisar
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.domain.model.BorradorAbono
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.Prestamo
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import com.lcontrol.finanzas.domain.model.PagoRapido
import com.lcontrol.finanzas.navigation.RutaPrestamo
import com.lcontrol.finanzas.presentation.components.BarraProgreso
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.EncabezadoSeccion
import com.lcontrol.finanzas.presentation.components.AvisoPagoRapido
import com.lcontrol.finanzas.presentation.components.FilaCompromiso
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.components.SelectorOpciones
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.components.descripcion
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DetallePrestamoUi(
    val cargado: Boolean = false,
    val prestamo: Prestamo? = null,
    val cuotas: List<CompromisoDetalle> = emptyList(),
)

data class HojaAbonoUi(
    val monto: String = "",
    val fecha: LocalDate,
    val metodo: MetodoPago = MetodoPago.EFECTIVO,
    val observaciones: String = "",
    val error: String? = null,
    val guardando: Boolean = false,
)

@HiltViewModel
class DetallePrestamoViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val repositorio: PrestamoRepositorio,
    private val pagoRepositorio: PagoRepositorio,
    private val reloj: Reloj,
) : ViewModel() {

    private val id = estadoGuardado.toRoute<RutaPrestamo>().id

    val estado: StateFlow<DetallePrestamoUi> =
        combine(repositorio.observarUno(id), repositorio.observarCuotas(id)) { p, c -> DetallePrestamoUi(true, p, c) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetallePrestamoUi())

    val hoja = MutableStateFlow<HojaAbonoUi?>(null)
    val mensaje = MutableStateFlow<String?>(null)
    val pagoRapido = MutableStateFlow<PagoRapido?>(null)

    /** Check de pagado: si está pendiente lo paga todo con fecha de hoy; si está pagado quita el último pago. */
    fun alternarPagado(c: CompromisoDetalle) {
        viewModelScope.launch {
            runCatching {
                if (c.estado == EstadoCompromiso.PAGADO) pagoRepositorio.quitarUltimoPago(c.id) else pagoRepositorio.pagarSaldo(c.id)
            }
                .onSuccess { pagoRapido.value = it }
                .onFailure { mensaje.value = it.message }
        }
    }

    fun deshacerPago(p: PagoRapido) {
        viewModelScope.launch { runCatching { pagoRepositorio.deshacerPagoRapido(p) }.onSuccess { mensaje.value = "Pago deshecho" } }
    }

    fun abrirAbono() {
        hoja.value = HojaAbonoUi(fecha = reloj.hoy())
    }

    fun cambiarHoja(t: (HojaAbonoUi) -> HojaAbonoUi) = hoja.update { it?.let(t)?.copy(error = null) }

    fun cerrarHoja() {
        hoja.value = null
    }

    fun guardarAbono() {
        val h = hoja.value ?: return
        val monto = FormatoMoneda.leer(h.monto)?.takeIf { it.esPositivo }
        if (monto == null) {
            hoja.value = h.copy(error = "Indica un monto mayor que cero")
            return
        }
        hoja.value = h.copy(guardando = true)
        viewModelScope.launch {
            runCatching { repositorio.registrarAbono(BorradorAbono(id, monto, h.fecha, h.metodo, h.observaciones)) }
                .onSuccess {
                    hoja.value = null
                    mensaje.value = "Abono registrado"
                }
                .onFailure { e -> hoja.update { it?.copy(guardando = false, error = e.message) } }
        }
    }

    fun cambiarEstado(estado: EstadoPrestamo) {
        viewModelScope.launch {
            runCatching { repositorio.cambiarEstado(id, estado) }
                .onSuccess { mensaje.value = if (estado == EstadoPrestamo.PAUSADO) "Pausado: no se generarán cuotas" else "Reactivado: cuotas desde hoy" }
                .onFailure { mensaje.value = it.message }
        }
    }
}

@Composable
fun DetallePrestamoScreen(
    onAtras: () -> Unit,
    onEditar: (Long) -> Unit,
    onAbrirCompromiso: (Long) -> Unit,
    viewModel: DetallePrestamoViewModel = hiltViewModel(),
) {
    val s by viewModel.estado.collectAsStateWithLifecycle()
    val hoja by viewModel.hoja.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }
    val pagoRapido by viewModel.pagoRapido.collectAsStateWithLifecycle()
    AvisoPagoRapido(pagoRapido, snackbar, viewModel::deshacerPago) { viewModel.pagoRapido.value = null }
    LaunchedEffect(s.cargado, s.prestamo) { if (s.cargado && s.prestamo == null) onAtras() }

    val p = s.prestamo
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior(
                p?.beneficiario ?: "",
                onAtras = onAtras,
                acciones = { if (p != null) IconButton(onClick = { onEditar(p.id) }) { Icon(Icons.Rounded.Edit, contentDescription = "Editar préstamo") } },
            )
            if (p == null) return@Column
            val saldado = p.estadoVisible == EstadoPrestamo.SALDADO
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(Espaciado.pantalla),
                verticalArrangement = Arrangement.spacedBy(Espaciado.m),
            ) {
                item { ResumenPrestamo(p) }
                item { EncabezadoSeccion("Cuotas y abonos") }
                item {
                    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                        if (s.cuotas.isEmpty()) {
                            Text(
                                if (p.estado == EstadoPrestamo.PAUSADO) "En pausa: no se generan cuotas." else "Aún no hay cuotas en el período.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(Espaciado.m),
                            )
                        }
                        s.cuotas.forEachIndexed { i, c ->
                            FilaCompromiso(c, onClick = { onAbrirCompromiso(c.id) }, onAlternarPagado = { viewModel.alternarPagado(c) })
                            if (i < s.cuotas.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                item {
                    Text(
                        "Las cuotas aparecen en tus gastos del mes. Toca una para pagarla, completa o por partes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!saldado) {
                Row(
                    Modifier.padding(Espaciado.pantalla).navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(Espaciado.s),
                ) {
                    BotonSecundario("Abono extra", viewModel::abrirAbono, Modifier.weight(1f))
                    if (p.estado == EstadoPrestamo.ACTIVO) {
                        BotonSecundario("Pausar", { viewModel.cambiarEstado(EstadoPrestamo.PAUSADO) }, Modifier.weight(1f))
                    } else {
                        BotonSecundario("Reactivar", { viewModel.cambiarEstado(EstadoPrestamo.ACTIVO) }, Modifier.weight(1f))
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    hoja?.let { h ->
        HojaEdicion(
            titulo = "Abono extraordinario",
            onCerrar = viewModel::cerrarHoja,
            onGuardar = viewModel::guardarAbono,
            error = h.error,
            guardando = h.guardando,
            textoGuardar = "Registrar abono",
        ) {
            p?.situacion?.saldo?.let {
                Text("Debes ${it.formatear()}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CampoMonto(h.monto, { v -> viewModel.cambiarHoja { it.copy(monto = v) } }, etiqueta = "Monto del abono")
            CampoFecha("Fecha", h.fecha, { f -> f?.let { viewModel.cambiarHoja { it.copy(fecha = f) } } })
            SelectorOpciones(
                etiqueta = "Método de pago",
                opciones = MetodoPago.entries.map { OpcionSeleccion(it, it.etiqueta) },
                seleccion = h.metodo,
                onSeleccion = { m -> viewModel.cambiarHoja { it.copy(metodo = m) } },
            )
            CampoTexto(h.observaciones, { v -> viewModel.cambiarHoja { it.copy(observaciones = v) } }, "Nota (opcional)")
            Text(
                "Se registra como pagado hoy y las próximas cuotas se ajustan a lo que quede por deber.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ResumenPrestamo(p: Prestamo) {
    val c = LControlTheme.colores
    val s = p.situacion
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (s.saldo != null) "Resta por pagar" else "Abonado", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            EtiquetaEstadoPrestamo(p.estadoVisible)
        }
        Text((s.saldo ?: s.abonado).formatear(), style = EstilosImporte.destacado, color = c.prestamo.contenido)
        if (s.progreso != null) {
            Spacer(Modifier.height(Espaciado.s))
            BarraProgreso(s.progreso, c.pagado.contenido)
        }
        Spacer(Modifier.height(Espaciado.m))
        s.montoInicial?.let { Dato("Monto total", it.formatear()) }
        Dato("Abonado", s.abonado.formatear())
        Dato("Cuota", p.cuota.formatear())
        Dato("Frecuencia", p.recurrencia.descripcion())
        Dato("Fecha del préstamo", p.fechaPrestamo.formatoCorto())
        if (!p.descripcion.equals(p.beneficiario, true)) Dato("Descripción", p.descripcion)
        p.observaciones?.let { Dato("Notas", it) }
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Espaciado.xxs)) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(valor, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}
