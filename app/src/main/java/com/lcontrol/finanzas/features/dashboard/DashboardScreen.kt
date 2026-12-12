package com.lcontrol.finanzas.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import com.lcontrol.finanzas.presentation.components.avisar
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.HojaRegistrar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.presentation.components.BarraProgreso
import com.lcontrol.finanzas.presentation.components.EncabezadoSeccion
import com.lcontrol.finanzas.presentation.components.AvisoPagoRapido
import com.lcontrol.finanzas.presentation.components.FilaCompromiso
import com.lcontrol.finanzas.presentation.components.LogoLControl
import com.lcontrol.finanzas.presentation.components.SelectorMes
import com.lcontrol.finanzas.presentation.components.TarjetaBalance
import com.lcontrol.finanzas.presentation.components.TarjetaIndicador
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import com.lcontrol.finanzas.presentation.theme.Paleta

private const val MAX_COMPROMISOS_INICIO = 6

@Composable
fun DashboardScreen(
    onVerMovimientos: () -> Unit,
    onAbrirGasto: (Long) -> Unit,
    onAbrirAsistente: () -> Unit,
    onNuevoGasto: () -> Unit,
    onNuevoIngreso: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val oscuro = LControlTheme.esOscuro
    val resumen = estado.resumen
    val snackbar = remember { SnackbarHostState() }
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }
    val pagoRapido by viewModel.pagoRapido.collectAsStateWithLifecycle()
    AvisoPagoRapido(pagoRapido, snackbar, viewModel::deshacerPago) { viewModel.pagoRapido.value = null }
    val pagar: (CompromisoDetalle) -> Unit = viewModel::alternarPagado
    var registrar by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Espacio inferior para que el botón Registrar no tape el último compromiso.
        contentPadding = PaddingValues(start = Espaciado.pantalla, top = Espaciado.pantalla, end = Espaciado.pantalla, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Espaciado.m),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoLControl(Modifier.weight(1f), conLema = true)
                // LControl AI en la cabecera: siempre a mano sin interrumpir el resumen financiero.
                IconButton(onClick = onAbrirAsistente) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "Abrir LControl AI",
                        tint = if (oscuro) LControlTheme.colores.marca else LControlTheme.colores.marcaOscura,
                    )
                }
            }
        }
        item { SelectorMes(estado.mes, viewModel::cambiarMes) }

        if (resumen != null) {
            item {
                TarjetaBalance(
                    titulo = "Balance disponible",
                    monto = resumen.balanceDespuesCompromisos,
                    subtitulo = "Después de pagos y compromisos",
                    icono = Icons.Rounded.AccountBalanceWallet,
                ) {
                    Spacer(Modifier.height(Espaciado.xs))
                    Text(
                        "Balance real ${resumen.balanceReal.formatear()}\nComprometido ${resumen.compromisosPendientes.formatear()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Paleta.BlancoSuave.copy(alpha = 0.9f),
                    )
                }
            }
            item { CuadriculaIndicadores(resumen) }
            item { DetalleDelMes(resumen) }
        }

        if (estado.cargando) return@LazyColumn

        if (estado.atrasados.isNotEmpty()) {
            item { EncabezadoSeccion("Atrasados de meses anteriores") }
            item { ListaCompromisos(estado.atrasados, onAbrirGasto, pagar) }
        }
        if (estado.porVencer.isNotEmpty()) {
            item { EncabezadoSeccion("Vencen en los próximos $DIAS_POR_VENCER días") }
            item { ListaCompromisos(estado.porVencer, onAbrirGasto, pagar) }
        }

        item {
            EncabezadoSeccion("Compromisos del mes", accion = if (estado.compromisos.isNotEmpty()) "Ver todos" else null, onAccion = onVerMovimientos)
        }
        if (estado.compromisos.isEmpty()) {
            item {
                TarjetaLControl(Modifier.fillMaxWidth()) {
                    Text("Sin compromisos este mes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Cuando registres gastos, gastos fijos o cuotas de préstamos aparecerán aquí con su estado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item { ListaCompromisos(estado.compromisos.take(MAX_COMPROMISOS_INICIO), onAbrirGasto, pagar) }
        }
    }
    BotonAgregar("Registrar", { registrar = true }, Modifier.align(Alignment.BottomEnd).padding(Espaciado.l))
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    if (registrar) {
        HojaRegistrar(
            onGasto = { registrar = false; onNuevoGasto() },
            onIngreso = { registrar = false; onNuevoIngreso() },
            onCerrar = { registrar = false },
        )
    }
}

@Composable
private fun CuadriculaIndicadores(r: ResumenFinanciero) {
    val c = LControlTheme.colores
    Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
        TarjetaIndicador("Ingresos", r.ingresosMes, Icons.Rounded.ArrowDownward, c.ingreso, Modifier.weight(1f))
        TarjetaIndicador("Gastos", r.gastosMes, Icons.Rounded.CreditCard, c.gasto, Modifier.weight(1f))
    }
    Spacer(Modifier.height(Espaciado.m))
    Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
        TarjetaIndicador("Pendientes", r.totalPendiente + r.totalParcial, Icons.Rounded.Schedule, c.pendiente, Modifier.weight(1f))
        TarjetaIndicador("Vencidos", r.totalVencido, Icons.Rounded.ErrorOutline, c.vencido, Modifier.weight(1f))
    }
}

@Composable
private fun DetalleDelMes(r: ResumenFinanciero) {
    val c = LControlTheme.colores
    TarjetaLControl(Modifier.fillMaxWidth()) {
        Text("Resumen del mes", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Espaciado.s))
        LineaImporte("Gastos fijos", r.gastosFijos)
        LineaImporte("Pagado", r.totalPagado, c.pagado.contenido)
        LineaImporte("Pendiente con abonos (falta)", r.totalParcial, c.parcial.contenido)
        LineaImporte("Compromisos pendientes", r.compromisosPendientes, c.pendiente.contenido)
        LineaImporte("Disponible acumulado", r.disponibleAcumulado)
        if (r.gastosMes.esPositivo) {
            Spacer(Modifier.height(Espaciado.m))
            // Proporción solo para la barra; los importes mostrados son exactos.
            val progreso = r.abonadoPeriodo.centavos.toFloat() / r.gastosMes.centavos
            Text(
                "Abonado ${r.abonadoPeriodo.formatear()} de ${r.gastosMes.formatear()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Espaciado.xs))
            BarraProgreso(progreso, c.pagado.base)
        }
    }
}

@Composable
private fun LineaImporte(etiqueta: String, monto: Dinero, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth().padding(vertical = Espaciado.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(monto.formatear(), style = EstilosImporte.lista, color = color)
    }
}


@Composable
private fun ListaCompromisos(lista: List<CompromisoDetalle>, onAbrir: (Long) -> Unit, onPagar: (CompromisoDetalle) -> Unit) {
    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
        lista.forEachIndexed { i, c ->
            FilaCompromiso(c, onClick = { onAbrir(c.id) }, onAlternarPagado = { onPagar(c) })
            if (i < lista.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
