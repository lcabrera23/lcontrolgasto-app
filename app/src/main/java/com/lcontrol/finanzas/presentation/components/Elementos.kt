package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lcontrol.finanzas.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.nombreLargo
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import java.time.YearMonth

/** Logotipo: icono de la app + "LControlGasto" con la "L" en verde de marca. */
@Composable
fun LogoLControl(modifier: Modifier = Modifier, conLema: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.logo_lcontrol),
            contentDescription = null,
            modifier = Modifier.size(if (conLema) 44.dp else 36.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(Espaciado.s))
        Column {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = LControlTheme.colores.marca)) { append("L") }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) { append("Control") }
                    withStyle(SpanStyle(color = LControlTheme.colores.marca)) { append("Gasto") }
                },
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
            )
            if (conLema) {
                Text("Control de Gastos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Etiqueta de estado de un compromiso con su color semántico. */
@Composable
fun ChipEstado(estado: EstadoCompromiso, modifier: Modifier = Modifier) {
    // Con abonos sigue pendiente: se muestra como tal (lo que falta va en el monto de la fila).
    val (texto, color) = when (estado) {
        EstadoCompromiso.PARCIAL -> "Pendiente" to LControlTheme.colores.pendiente
        else -> estado.etiqueta to LControlTheme.colores.de(estado)
    }
    EtiquetaColor(texto, color, modifier)
}

@Composable
fun EtiquetaColor(texto: String, color: ColorSemantico, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(color.contenedor)
            .padding(horizontal = Espaciado.s, vertical = Espaciado.xxs + 1.dp),
    ) {
        Text(texto, style = MaterialTheme.typography.labelMedium, color = color.contenido, maxLines = 1)
    }
}

/** Selector de mes/año en forma de píldora con flechas. */
@Composable
fun SelectorMes(mes: YearMonth, onCambiar: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Espaciado.xs)) {
            IconButton(onClick = { onCambiar(mes.minusMonths(1)) }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mes anterior")
            }
            Row(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { onCambiar(YearMonth.now()) }.padding(vertical = Espaciado.s),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(Espaciado.s))
                Text(mes.nombreLargo().replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.titleMedium)
            }
            IconButton(onClick = { onCambiar(mes.plusMonths(1)) }) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Mes siguiente")
            }
        }
    }
}

/** Título de sección con acción opcional ("Ver todos →"). */
@Composable
fun EncabezadoSeccion(titulo: String, modifier: Modifier = Modifier, accion: String? = null, onAccion: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (accion != null) {
            TextButton(onClick = onAccion) {
                Text(accion, color = LControlTheme.colores.informacion.contenido)
                Spacer(Modifier.width(Espaciado.xs))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = LControlTheme.colores.informacion.contenido)
            }
        }
    }
}

/** Fila de movimiento: icono, descripción, fecha/detalle, importe y estado opcional. */
@Composable
fun FilaMovimiento(
    icono: ImageVector,
    color: ColorSemantico,
    titulo: String,
    subtitulo: String?,
    monto: Dinero,
    modifier: Modifier = Modifier,
    estado: EstadoCompromiso? = null,
    colorMonto: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    etiqueta: (@Composable () -> Unit)? = null,
    accion: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Espaciado.s, horizontal = Espaciado.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoCircular(icono, color)
        Spacer(Modifier.width(Espaciado.m))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitulo != null) {
                Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(Espaciado.s))
        Column(horizontalAlignment = Alignment.End) {
            Text(monto.formatear(), style = EstilosImporte.lista, color = colorMonto, maxLines = 1)
            if (estado != null) {
                Spacer(Modifier.height(Espaciado.xxs))
                ChipEstado(estado)
            }
            if (etiqueta != null) {
                Spacer(Modifier.height(Espaciado.xxs))
                etiqueta()
            }
        }
        if (accion != null) accion()
    }
}

/** Barra de progreso redondeada (préstamos, pagado vs comprometido). */
@Composable
fun BarraProgreso(progreso: Float, color: Color, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progreso.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Mensaje centrado para listas vacías o secciones en construcción. */
@Composable
fun EstadoVacio(icono: ImageVector, titulo: String, mensaje: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(Espaciado.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconoCircular(icono, LControlTheme.colores.informacion, tamano = 64.dp)
        Spacer(Modifier.height(Espaciado.l))
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Espaciado.xs))
        Text(mensaje, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
