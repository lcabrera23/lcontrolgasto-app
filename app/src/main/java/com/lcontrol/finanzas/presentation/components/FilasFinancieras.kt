package com.lcontrol.finanzas.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.Ingreso
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.presentation.theme.LControlTheme

/** Fila de un compromiso (gasto) con su estado calculado. La usan Inicio y Movimientos. */
@Composable
fun FilaCompromiso(c: CompromisoDetalle, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colores = LControlTheme.colores
    val esPrestamo = c.origen == OrigenCompromiso.CUOTA_PRESTAMO || c.origen == OrigenCompromiso.ABONO_PRESTAMO
    val partes = buildList {
        // Si la descripción ya es el beneficiario (valor por defecto) se muestra la categoría.
        (c.beneficiario?.takeIf { !it.equals(c.descripcion, true) } ?: c.categoria.takeIf { !it.equals(c.descripcion, true) })?.let { add(it) }
        add(
            when (c.estado) {
                EstadoCompromiso.PAGADO -> "Pagado"
                EstadoCompromiso.PARCIAL -> "Resta ${c.saldo.formatear()}"
                else -> "Vence ${c.fechaVencimiento.formatoCorto()}"
            },
        )
    }
    FilaMovimiento(
        icono = if (esPrestamo) Icons.Rounded.Handshake else IconosCategoria.de(c.categoriaIcono),
        color = if (esPrestamo) colores.prestamo else colores.gasto,
        titulo = c.descripcion,
        subtitulo = partes.joinToString(" · "),
        monto = c.monto,
        estado = c.estado,
        modifier = modifier,
        onClick = onClick,
    )
}

/** Fila de un ingreso: los esperados y no recibidos se marcan y no cuentan en balances. */
@Composable
fun FilaIngreso(i: Ingreso, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colores = LControlTheme.colores
    FilaMovimiento(
        icono = IconosCategoria.de(i.categoriaIcono),
        color = colores.ingreso,
        titulo = i.descripcion,
        subtitulo = listOfNotNull((i.origen ?: i.categoria).takeIf { it != i.descripcion }, i.fechaRecepcion.formatoCorto()).joinToString(" · "),
        monto = i.monto,
        colorMonto = if (i.estado == EstadoIngreso.RECIBIDO) colores.ingreso.contenido else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
        onClick = onClick,
        etiqueta = when (i.estado) {
            EstadoIngreso.RECIBIDO -> null
            EstadoIngreso.ESPERADO -> { { EtiquetaColor("Esperado", colores.pendiente) } }
            EstadoIngreso.OMITIDO -> { { EtiquetaColor("No recibido", colores.vencido) } }
        },
    )
}
