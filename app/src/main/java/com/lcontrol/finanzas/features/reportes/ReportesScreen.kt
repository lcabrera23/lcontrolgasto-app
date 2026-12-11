package com.lcontrol.finanzas.features.reportes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.calculo.GrupoReporte
import com.lcontrol.finanzas.domain.calculo.ReporteFinanciero
import com.lcontrol.finanzas.domain.repository.ReporteRepositorio
import com.lcontrol.finanzas.presentation.components.BarraComparativa
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.FichaFiltro
import com.lcontrol.finanzas.presentation.components.FilaLeyenda
import com.lcontrol.finanzas.presentation.components.GraficoBarrasMensual
import com.lcontrol.finanzas.presentation.components.GraficoDona
import com.lcontrol.finanzas.presentation.components.SelectorMes
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.components.compacto
import com.lcontrol.finanzas.presentation.components.paletaGraficos
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import androidx.compose.ui.unit.dp
import javax.inject.Inject
import kotlin.math.roundToInt

enum class ModoReporte { MES, ANIO }

data class ReportesUi(val modo: ModoReporte, val mes: YearMonth, val reporte: ReporteFinanciero? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportesViewModel @Inject constructor(
    private val estadoGuardado: SavedStateHandle,
    repositorio: ReporteRepositorio,
    reloj: Reloj,
) : ViewModel() {

    private val modo = estadoGuardado.getStateFlow("modo", ModoReporte.MES)
    private val mes = estadoGuardado.getStateFlow("mes", YearMonth.from(reloj.hoy()).toString())

    val estado: StateFlow<ReportesUi?> = combine(modo, mes) { m, t -> m to YearMonth.parse(t) }
        .flatMapLatest { (m, t) ->
            val (desde, hasta) = if (m == ModoReporte.MES) t to t else YearMonth.of(t.year, 1) to YearMonth.of(t.year, 12)
            repositorio.observar(desde, hasta).map { ReportesUi(m, t, it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cambiarModo(m: ModoReporte) {
        estadoGuardado["modo"] = m
    }

    fun cambiarMes(m: YearMonth) {
        estadoGuardado["mes"] = m.toString()
    }
}

@Composable
fun ReportesScreen(viewModel: ReportesViewModel = hiltViewModel()) {
    val s by viewModel.estado.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Reportes")
        val ui = s ?: return@Column
        val r = ui.reporte ?: return@Column
        LazyColumn(
            contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, bottom = Espaciado.xxl),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                    FichaFiltro("Mes", ui.modo == ModoReporte.MES, { viewModel.cambiarModo(ModoReporte.MES) })
                    FichaFiltro("Año", ui.modo == ModoReporte.ANIO, { viewModel.cambiarModo(ModoReporte.ANIO) })
                }
            }
            item {
                if (ui.modo == ModoReporte.MES) {
                    SelectorMes(ui.mes, viewModel::cambiarMes)
                } else {
                    SelectorAnio(ui.mes.year) { viewModel.cambiarMes(YearMonth.of(it, ui.mes.monthValue)) }
                }
            }
            item { Totales(r) }
            if (r.vacio) {
                item {
                    EstadoVacio(
                        Icons.Rounded.BarChart,
                        "Sin movimientos en este período",
                        "Cuando registres ingresos y gastos verás aquí en qué se va tu dinero.",
                    )
                }
            }
            if (r.gastosPorCategoria.isNotEmpty()) item { TarjetaCategorias("Gastos por categoría", r.gastosPorCategoria, r.gastos) }
            if (r.serieMensual.any { it.ingresos.esPositivo || it.gastos.esPositivo }) item { TarjetaEvolucion(r) }
            if (r.gastosPorBeneficiario.isNotEmpty()) item { TarjetaBeneficiarios(r.gastosPorBeneficiario) }
            if (r.ingresosPorCategoria.isNotEmpty()) item { TarjetaCategorias("Ingresos por categoría", r.ingresosPorCategoria, r.ingresos) }
        }
    }
}

@Composable
private fun SelectorAnio(anio: Int, onCambiar: (Int) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Espaciado.xs)) {
            IconButton(onClick = { onCambiar(anio - 1) }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Año anterior") }
            Text("$anio", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { onCambiar(anio + 1) }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Año siguiente") }
        }
    }
}

@Composable
private fun Totales(r: ReporteFinanciero) {
    val c = LControlTheme.colores
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
            Total("Ingresos", r.ingresos, c.ingreso.contenido, Modifier.weight(1f))
            Total("Gastos", r.gastos, c.gasto.contenido, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Espaciado.m))
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
            Total("Diferencia", r.diferencia, if (r.diferencia.centavos < 0) c.vencido.contenido else c.pagado.contenido, Modifier.weight(1f))
            Total("Pagado", r.pagado, c.pagado.contenido, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Total(etiqueta: String, monto: Dinero, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(monto.formatear(), style = EstilosImporte.tarjeta, color = color, maxLines = 1)
    }
}

@Composable
private fun TarjetaCategorias(titulo: String, grupos: List<GrupoReporte>, total: Dinero) {
    val paleta = paletaGraficos()
    val otros = MaterialTheme.colorScheme.outline
    fun color(i: Int, g: GrupoReporte) = if (g.nombre == "Otros" && g.icono == null && i == grupos.lastIndex && grupos.size > 1) otros else paleta[i % paleta.size]
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Espaciado.m))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            GraficoDona(
                grupos.mapIndexed { i, g -> g.porcentaje to color(i, g) },
                descripcion = grupos.joinToString { "${it.nombre} ${(it.porcentaje * 100).roundToInt()} por ciento" },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(total.compacto(), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Spacer(Modifier.height(Espaciado.m))
        Column(verticalArrangement = Arrangement.spacedBy(Espaciado.s)) {
            grupos.forEachIndexed { i, g -> FilaLeyenda(color(i, g), g.nombre, g.porcentaje, g.total.formatear()) }
        }
    }
}

@Composable
private fun TarjetaEvolucion(r: ReporteFinanciero) {
    val c = LControlTheme.colores
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Text("Ingresos vs gastos", style = MaterialTheme.typography.titleMedium)
        Text("Últimos 12 meses", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Espaciado.m))
        GraficoBarrasMensual(r.serieMensual, c.ingreso.base, c.gasto.base)
        Spacer(Modifier.height(Espaciado.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.l)) {
            Leyenda(c.ingreso.base, "Ingresos")
            Leyenda(c.gasto.base, "Gastos")
        }
    }
}

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(Espaciado.xs))
        Text(texto, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TarjetaBeneficiarios(grupos: List<GrupoReporte>) {
    val c = LControlTheme.colores
    val maximo = grupos.maxOf { it.total.centavos }.coerceAtLeast(1)
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Text("Por beneficiario", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Espaciado.m))
        Column(verticalArrangement = Arrangement.spacedBy(Espaciado.m)) {
            grupos.forEach { g ->
                BarraComparativa(
                    g.nombre,
                    g.total.formatear(),
                    g.total.centavos.toFloat() / maximo,
                    c.prestamo.base,
                    detalle = "Pagado ${g.pagado.formatear()}",
                )
            }
        }
    }
}
