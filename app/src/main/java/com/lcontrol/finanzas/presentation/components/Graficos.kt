package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.domain.calculo.PuntoMensual
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Colores para series de categorías, derivados de la paleta semántica. */
@Composable
fun paletaGraficos(): List<Color> {
    val c = LControlTheme.colores
    return listOf(c.gasto.base, c.prestamo.base, c.informacion.base, c.pendiente.base, c.ingreso.base, c.vencido.base, c.parcial.base)
}

/** Dona de proporciones. [fracciones] deben sumar ~1; el contenido va en el centro. */
@Composable
fun GraficoDona(
    fracciones: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    tamano: Dp = 168.dp,
    grosor: Dp = 26.dp,
    descripcion: String = "",
    centro: @Composable () -> Unit = {},
) {
    val pista = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(tamano).semantics { contentDescription = descripcion }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(tamano)) {
            val g = grosor.toPx()
            val area = Size(size.width - g, size.height - g)
            val origen = Offset(g / 2, g / 2)
            drawArc(pista, 0f, 360f, false, origen, area, style = Stroke(g))
            // Pequeño espacio entre segmentos solo si hay más de uno.
            val hueco = if (fracciones.count { it.first > 0f } > 1) 1.5f else 0f
            var inicio = -90f
            fracciones.forEach { (f, color) ->
                val barrido = 360f * f
                if (barrido > hueco) drawArc(color, inicio + hueco / 2, barrido - hueco, false, origen, area, style = Stroke(g, cap = StrokeCap.Butt))
                inicio += barrido
            }
        }
        centro()
    }
}

/** Barras agrupadas de ingresos vs gastos por mes. */
@Composable
fun GraficoBarrasMensual(puntos: List<PuntoMensual>, colorIngreso: Color, colorGasto: Color, modifier: Modifier = Modifier, alto: Dp = 160.dp) {
    val maximo = puntos.maxOfOrNull { maxOf(it.ingresos.centavos, it.gastos.centavos) }?.takeIf { it > 0 } ?: 1L
    val guia = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.semantics { contentDescription = "Ingresos y gastos de los últimos ${puntos.size} meses" }) {
        Canvas(Modifier.fillMaxWidth().height(alto)) {
            val n = puntos.size.coerceAtLeast(1)
            val anchoGrupo = size.width / n
            val anchoBarra = (anchoGrupo * 0.32f).coerceAtMost(14.dp.toPx())
            val radio = CornerRadius(anchoBarra / 2, anchoBarra / 2)
            listOf(0f, 0.5f, 1f).forEach { y ->
                val yy = size.height * y
                drawLine(guia, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1f)
            }
            puntos.forEachIndexed { i, p ->
                val centro = anchoGrupo * i + anchoGrupo / 2
                val hIng = size.height * (p.ingresos.centavos.toFloat() / maximo)
                val hGas = size.height * (p.gastos.centavos.toFloat() / maximo)
                if (hIng > 0f) drawRoundRect(colorIngreso, Offset(centro - anchoBarra - 1.dp.toPx(), size.height - hIng), Size(anchoBarra, hIng), radio)
                if (hGas > 0f) drawRoundRect(colorGasto, Offset(centro + 1.dp.toPx(), size.height - hGas), Size(anchoBarra, hGas), radio)
            }
        }
        Spacer(Modifier.height(Espaciado.xs))
        Row(Modifier.fillMaxWidth()) {
            puntos.forEach { p ->
                Text(
                    p.mes.month.getDisplayName(TextStyle.NARROW, Locale.forLanguageTag("es-DO")).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Leyenda de una serie: punto de color, nombre, porcentaje e importe. */
@Composable
fun FilaLeyenda(color: Color, nombre: String, porcentaje: Float, importe: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(Espaciado.s))
        Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
        Text("${(porcentaje * 100).roundToInt()} %", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Espaciado.m))
        Text(importe, style = EstilosImporte.lista)
    }
}

/** Barra horizontal proporcional al mayor valor, con nombre e importe. */
@Composable
fun BarraComparativa(nombre: String, importe: String, proporcion: Float, color: Color, detalle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(Espaciado.xxs)) {
        Row(Modifier.fillMaxWidth()) {
            Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
            Text(importe, style = EstilosImporte.lista)
        }
        BarraProgreso(proporcion, color)
        detalle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Importe compacto para el centro de la dona: "RD$ 12.5k". */
fun com.lcontrol.finanzas.core.dinero.Dinero.compacto(): String {
    val pesos = centavos / 100.0
    return when {
        pesos >= 1_000_000 -> "RD$ %.1fM".format(Locale.US, pesos / 1_000_000)
        pesos >= 10_000 -> "RD$ %.1fk".format(Locale.US, pesos / 1_000)
        else -> formatear()
    }
}
