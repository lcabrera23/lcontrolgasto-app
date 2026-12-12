package com.lcontrol.finanzas.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.model.PagoRapido
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

const val DIAS_POR_VENCER = 7L

data class DashboardUiState(
    val mes: YearMonth,
    val resumen: ResumenFinanciero? = null,
    val compromisos: List<CompromisoDetalle> = emptyList(),
    /** Solo en el mes actual: lo que vence en los próximos 7 días. */
    val porVencer: List<CompromisoDetalle> = emptyList(),
    /** Saldos pendientes de meses anteriores al seleccionado. */
    val atrasados: List<CompromisoDetalle> = emptyList(),
) {
    val cargando: Boolean get() = resumen == null
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val resumenRepositorio: ResumenRepositorio,
    private val preferencias: PreferenciasRepositorio,
    private val pagoRepositorio: PagoRepositorio,
    private val reloj: Reloj,
) : ViewModel() {

    val pagoRapido = MutableStateFlow<PagoRapido?>(null)
    val mensaje = MutableStateFlow<String?>(null)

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

    private val mes = MutableStateFlow(YearMonth.from(reloj.hoy()))

    val estado: StateFlow<DashboardUiState> = mes
        .flatMapLatest { m ->
            val hoy = reloj.hoy()
            val porVencer = if (m == YearMonth.from(hoy)) {
                resumenRepositorio.observarPorVencer(hoy, hoy.plusDays(DIAS_POR_VENCER))
            } else {
                flowOf(emptyList())
            }
            combine(
                resumenRepositorio.observarResumen(m),
                resumenRepositorio.observarCompromisos(m),
                porVencer,
                resumenRepositorio.observarAtrasados(m),
            ) { r, c, v, a ->
                DashboardUiState(mes = m, resumen = r, compromisos = c, porVencer = v, atrasados = a)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState(mes.value))

    fun cambiarMes(nuevo: YearMonth) {
        mes.value = nuevo
    }

    /** Alterna claro/oscuro desde el dashboard (la opción "Según el sistema" está en Más > Apariencia). */
    fun alternarTema(oscuroActual: Boolean) {
        viewModelScope.launch {
            preferencias.guardarModoTema(if (oscuroActual) ModoTema.CLARO else ModoTema.OSCURO)
        }
    }
}
