package com.lcontrol.finanzas.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class DashboardUiState(
    val mes: YearMonth,
    val resumen: ResumenFinanciero? = null,
    val compromisos: List<CompromisoDetalle> = emptyList(),
) {
    val cargando: Boolean get() = resumen == null
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val resumenRepositorio: ResumenRepositorio,
    private val preferencias: PreferenciasRepositorio,
    reloj: Reloj,
) : ViewModel() {

    private val mes = MutableStateFlow(YearMonth.from(reloj.hoy()))

    val estado: StateFlow<DashboardUiState> = mes
        .flatMapLatest { m ->
            combine(resumenRepositorio.observarResumen(m), resumenRepositorio.observarCompromisos(m)) { r, c ->
                DashboardUiState(mes = m, resumen = r, compromisos = c)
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
