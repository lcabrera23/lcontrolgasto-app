package com.lcontrol.finanzas.features.pagos

import androidx.compose.foundation.layout.Arrangement
import com.lcontrol.finanzas.presentation.components.avisar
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
import androidx.compose.material.icons.rounded.Payments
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
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ErrorExcedeSaldo
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.Pago
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import com.lcontrol.finanzas.navigation.RutaCompromiso
import com.lcontrol.finanzas.presentation.components.BarraProgreso
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.ChipEstado
import com.lcontrol.finanzas.presentation.components.EncabezadoSeccion
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.FilaMovimiento
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.components.SelectorOpciones
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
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

data class DetalleCompromisoUi(
    val cargado: Boolean = false,
    val compromiso: CompromisoDetalle? = null,
    val pagos: List<Pago> = emptyList(),
)

data class HojaPagoUi(
    val id: Long = 0,
    val monto: String,
    val fecha: LocalDate,
    val metodo: MetodoPago = MetodoPago.EFECTIVO,
    val observaciones: String = "",
    val error: String? = null,
    /** Pago mayor al saldo en un gasto variable: se ofrece subir el monto del compromiso. */
    val ajusteOfrecido: ErrorExcedeSaldo? = null,
    val ajustar: Boolean = false,
    val guardando: Boolean = false,
) {
    val esNuevo get() = id == 0L
}

@HiltViewModel
class DetalleCompromisoViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val repositorio: PagoRepositorio,
    private val reloj: Reloj,
) : ViewModel() {

    private val id = estadoGuardado.toRoute<RutaCompromiso>().id

    val estado: StateFlow<DetalleCompromisoUi> =
        combine(repositorio.observarCompromiso(id), repositorio.observarPagos(id)) { c, p -> DetalleCompromisoUi(true, c, p) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleCompromisoUi())

    val hoja = MutableStateFlow<HojaPagoUi?>(null)
    val mensaje = MutableStateFlow<String?>(null)

    fun nuevoPago() {
        val saldo = estado.value.compromiso?.saldo ?: return
        hoja.value = HojaPagoUi(monto = FormatoMoneda.aTextoEditable(saldo), fecha = reloj.hoy())
    }

    fun corregirPago(p: Pago) {
        hoja.value = HojaPagoUi(
            id = p.id, monto = FormatoMoneda.aTextoEditable(p.monto), fecha = p.fecha,
            metodo = p.metodo ?: MetodoPago.OTRO, observaciones = p.observaciones.orEmpty(),
        )
    }

    /** "Marcar como pagado": abona todo lo que falta con fecha de hoy, sin abrir la hoja. */
    fun pagarTodo() {
        viewModelScope.launch {
            runCatching { repositorio.pagarSaldo(id) }
                .onSuccess { mensaje.value = "Marcado como pagado" }
                .onFailure { mensaje.value = it.message }
        }
    }

    /** Desmarca el pagado: quita el último pago y vuelve a pendiente. */
    fun marcarPendiente() {
        viewModelScope.launch {
            runCatching { repositorio.quitarUltimoPago(id) }
                .onSuccess { mensaje.value = "Vuelve a pendiente" }
                .onFailure { mensaje.value = it.message }
        }
    }

    fun cambiarHoja(t: (HojaPagoUi) -> HojaPagoUi) = hoja.update { it?.let(t)?.copy(error = null) }

    fun cerrarHoja() {
        hoja.value = null
    }

    fun guardarPago() {
        val h = hoja.value ?: return
        val monto = FormatoMoneda.leer(h.monto)?.takeIf { it.esPositivo }
        if (monto == null) {
            hoja.value = h.copy(error = "Indica un monto mayor que cero")
            return
        }
        hoja.value = h.copy(guardando = true)
        viewModelScope.launch {
            runCatching {
                repositorio.guardar(BorradorPago(h.id, id, monto, h.fecha, h.metodo, h.observaciones, ajustarMonto = h.ajustar))
            }.onSuccess {
                hoja.value = null
                mensaje.value = when {
                    !h.esNuevo -> "Pago corregido"
                    h.ajustar -> "Monto actualizado y pago registrado"
                    else -> "Pago registrado"
                }
            }.onFailure { e ->
                hoja.update {
                    it?.copy(
                        guardando = false,
                        error = e.message,
                        ajusteOfrecido = (e as? ErrorExcedeSaldo)?.takeIf { x -> x.permiteAjuste } ?: it.ajusteOfrecido,
                    )
                }
            }
        }
    }
}

@Composable
fun DetalleCompromisoScreen(
    onAtras: () -> Unit,
    onEditar: (Long) -> Unit,
    viewModel: DetalleCompromisoViewModel = hiltViewModel(),
) {
    val s by viewModel.estado.collectAsStateWithLifecycle()
    val hoja by viewModel.hoja.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) {
        mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null }
    }
    // Si se eliminó desde el formulario de edición, no hay nada que mostrar.
    LaunchedEffect(s.cargado, s.compromiso) { if (s.cargado && s.compromiso == null) onAtras() }

    val c = s.compromiso
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior(
                c?.descripcion ?: "",
                onAtras = onAtras,
                acciones = {
                    if (c != null && !c.anulado) {
                        IconButton(onClick = { onEditar(c.id) }) { Icon(Icons.Rounded.Edit, contentDescription = "Editar gasto") }
                    }
                },
            )
            if (c == null) return@Column
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(Espaciado.pantalla),
                verticalArrangement = Arrangement.spacedBy(Espaciado.m),
            ) {
                item { ResumenCompromiso(c) }
                item { EncabezadoSeccion("Historial de pagos") }
                item {
                    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
                        if (s.pagos.isEmpty()) {
                            Text(
                                "Aún no hay pagos. Puedes pagar por partes: cada abono queda registrado aquí.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(Espaciado.m),
                            )
                        }
                        s.pagos.forEachIndexed { i, p ->
                            FilaMovimiento(
                                icono = Icons.Rounded.Payments,
                                color = LControlTheme.colores.pagado,
                                titulo = p.fecha.formatoCorto(),
                                subtitulo = listOfNotNull(p.metodo?.etiqueta, p.observaciones).joinToString(" · ").ifEmpty { null },
                                monto = p.monto,
                                onClick = if (c.anulado) null else ({ viewModel.corregirPago(p) }),
                            )
                            if (i < s.pagos.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                if (s.pagos.isNotEmpty() && !c.anulado) {
                    item {
                        Text(
                            "Toca un pago para corregirlo. Los pagos no se eliminan para conservar el historial.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!c.anulado && c.saldo.esPositivo) {
                Column(
                    Modifier.padding(Espaciado.pantalla).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(Espaciado.s),
                ) {
                    BotonPrincipal("Marcar como pagado (${c.saldo.formatear()})", viewModel::pagarTodo)
                    BotonSecundario("Registrar abono parcial", viewModel::nuevoPago)
                }
            } else if (!c.anulado && s.pagos.isNotEmpty()) {
                Box(Modifier.padding(Espaciado.pantalla).navigationBarsPadding()) {
                    BotonSecundario("Desmarcar pagado (vuelve a pendiente)", viewModel::marcarPendiente)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    hoja?.let { h -> HojaPago(h, c, viewModel) }
}

@Composable
private fun ResumenCompromiso(c: CompromisoDetalle) {
    val colores = LControlTheme.colores
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (c.estado == EstadoCompromiso.PAGADO) "Pagado" else "Resta", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (c.anulado) EtiquetaColor("Anulado", colores.vencido) else ChipEstado(c.estado)
        }
        Text(
            (if (c.estado == EstadoCompromiso.PAGADO) c.pagado else c.saldo).formatear(),
            style = EstilosImporte.destacado,
            color = if (c.estado == EstadoCompromiso.VENCIDO) colores.vencido.contenido else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(Espaciado.s))
        val progreso = if (c.monto.esPositivo) (c.pagado.centavos.toFloat() / c.monto.centavos).coerceIn(0f, 1f) else 0f
        BarraProgreso(progreso, colores.pagado.contenido)
        Spacer(Modifier.height(Espaciado.m))
        Dato("Monto", c.monto.formatear())
        Dato("Pagado", c.pagado.formatear() + if (c.cantidadPagos > 1) " (${c.cantidadPagos} pagos)" else "")
        Dato("Vence", c.fechaVencimiento.formatoCorto())
        Dato("Categoría", c.categoria)
        c.beneficiario?.let { Dato("Beneficiario", it) }
        Dato(
            "Tipo",
            listOfNotNull(
                c.tipoGasto.etiqueta,
                when (c.origen) {
                    OrigenCompromiso.RECURRENTE -> "Gasto fijo"
                    OrigenCompromiso.CUOTA_PRESTAMO -> "Cuota de préstamo"
                    OrigenCompromiso.ABONO_PRESTAMO -> "Abono a préstamo"
                    OrigenCompromiso.UNICO -> null
                },
            ).joinToString(" · "),
        )
        c.observaciones?.let { Dato("Notas", it) }
        if (c.anulado) {
            Spacer(Modifier.height(Espaciado.s))
            Text(
                "Este gasto fue anulado: no cuenta en tus balances, pero su historial de pagos se conserva.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Espaciado.xxs)) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(valor, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}

@Composable
private fun HojaPago(h: HojaPagoUi, c: CompromisoDetalle?, viewModel: DetalleCompromisoViewModel) {
    HojaEdicion(
        titulo = if (h.esNuevo) "Registrar pago" else "Corregir pago",
        onCerrar = viewModel::cerrarHoja,
        onGuardar = viewModel::guardarPago,
        error = h.error,
        guardando = h.guardando,
        textoGuardar = if (h.esNuevo) "Registrar pago" else "Guardar",
    ) {
        if (c != null && h.esNuevo) {
            Text("Resta ${c.saldo.formatear()} de ${c.monto.formatear()}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CampoMonto(h.monto, { v -> viewModel.cambiarHoja { it.copy(monto = v, ajustar = false) } }, etiqueta = "Monto del pago")
        CampoFecha("Fecha del pago", h.fecha, { f -> f?.let { viewModel.cambiarHoja { it.copy(fecha = f) } } })
        SelectorOpciones(
            etiqueta = "Método de pago",
            opciones = MetodoPago.entries.map { OpcionSeleccion(it, it.etiqueta) },
            seleccion = h.metodo,
            onSeleccion = { m -> viewModel.cambiarHoja { it.copy(metodo = m) } },
        )
        CampoTexto(h.observaciones, { v -> viewModel.cambiarHoja { it.copy(observaciones = v) } }, "Nota (opcional)")
        val ajuste = h.ajusteOfrecido
        if (ajuste != null && c?.tipoGasto == TipoGasto.VARIABLE) {
            FilaInterruptor(
                "Actualizar el monto a ${ajuste.montoAjustado.formatear()}",
                h.ajustar,
                { v -> viewModel.cambiarHoja { it.copy(ajustar = v) } },
                detalle = "Es un gasto variable: cambia solo este período para que el pago quepa.",
            )
        }
    }
}
