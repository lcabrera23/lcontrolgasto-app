package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import com.lcontrol.finanzas.presentation.theme.Paleta

/**
 * Tarjeta base de LControl: superficie blanca con borde sutil en claro y superficie elevada en oscuro.
 * Todas las tarjetas de la app parten de aquí.
 */
@Composable
fun TarjetaLControl(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contenedor: Color = MaterialTheme.colorScheme.surface,
    relleno: Dp = Espaciado.l,
    content: @Composable ColumnScope.() -> Unit,
) {
    val borde = if (LControlTheme.esOscuro) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val colores = CardDefaults.cardColors(containerColor = contenedor)
    val elevacion = CardDefaults.cardElevation(defaultElevation = if (LControlTheme.esOscuro) 0.dp else 1.dp)
    val interior: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(relleno), content = content) }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, colors = colores, elevation = elevacion, border = borde, content = interior)
    } else {
        Card(modifier = modifier, shape = MaterialTheme.shapes.large, colors = colores, elevation = elevacion, border = borde, content = interior)
    }
}

/** Círculo con icono en el color semántico (ingresos, gastos, estados…). */
@Composable
fun IconoCircular(icono: ImageVector, color: ColorSemantico, modifier: Modifier = Modifier, tamano: Dp = 40.dp) {
    Box(
        modifier = modifier.size(tamano).clip(CircleShape).background(color.contenedor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, contentDescription = null, tint = color.contenido, modifier = Modifier.size(tamano * 0.55f))
    }
}

/** Indicador financiero compacto: icono + título + importe, teñido con su color semántico. */
@Composable
fun TarjetaIndicador(
    titulo: String,
    monto: Dinero,
    icono: ImageVector,
    color: ColorSemantico,
    modifier: Modifier = Modifier,
    detalle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    TarjetaLControl(modifier = modifier, onClick = onClick, relleno = Espaciado.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(icono, color, tamano = 36.dp)
            Spacer(Modifier.size(Espaciado.s))
            Text(
                titulo,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(Espaciado.s))
        Text(monto.formatear(), style = EstilosImporte.tarjeta, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        if (detalle != null) {
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tarjeta principal del dashboard: verde de marca, o roja si el balance es negativo. */
@Composable
fun TarjetaBalance(
    titulo: String,
    monto: Dinero,
    subtitulo: String,
    icono: ImageVector,
    modifier: Modifier = Modifier,
    pie: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colores = LControlTheme.colores
    val fondo = if (monto.esNegativo) {
        Brush.linearGradient(listOf(Paleta.RojoProfundo, Paleta.RojoBalance))
    } else {
        Brush.linearGradient(listOf(Paleta.VerdeProfundo, colores.marcaOscura))
    }
    val texto = Paleta.BlancoSuave
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(fondo)
            .padding(Espaciado.xl),
        verticalArrangement = Arrangement.spacedBy(Espaciado.xs),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, color = texto)
                Spacer(Modifier.height(Espaciado.xs))
                Text(monto.formatear(), style = EstilosImporte.destacado, color = texto, maxLines = 1)
            }
            Icon(icono, contentDescription = null, tint = texto.copy(alpha = 0.85f), modifier = Modifier.size(36.dp))
        }
        Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = texto.copy(alpha = 0.85f))
        pie?.invoke(this)
    }
}
