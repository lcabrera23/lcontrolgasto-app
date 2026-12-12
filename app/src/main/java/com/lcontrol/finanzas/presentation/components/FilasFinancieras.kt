package com.lcontrol.finanzas.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

/**
 * Fila de un compromiso (gasto) con su estado calculado. La usan Inicio y Movimientos.
 * Mientras no esté pagado se muestra lo que falta. Con [onAlternarPagado] aparece el check:
 * vacío = pendiente (al tocarlo se paga todo), relleno = pagado (al tocarlo vuelve a pendiente).
 */
@Composable
fun FilaCompromiso(
    c: CompromisoDetalle,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onAlternarPagado: (() -> Unit)? = null,
) {
    val colores = LControlTheme.colores
    val esPrestamo = c.origen == OrigenCompromiso.CUOTA_PRESTAMO || c.origen == OrigenCompromiso.ABONO_PRESTAMO
    val partes = buildList {
        // Si la descripción ya es el beneficiario (valor por defecto) se muestra la categoría.
        (c.beneficiario?.takeIf { !it.equals(c.descripcion, true) } ?: c.categoria.takeIf { !it.equals(c.descripcion, true) })?.let { add(it) }
        when {
            c.estado == EstadoCompromiso.PAGADO -> add("Pagado")
            c.pagado.esPositivo -> add("Abonado ${c.pagado.formatear()} de ${c.monto.formatear()}")
            else -> add("Vence ${c.fechaVencimiento.formatoCorto()}")
        }
    }
    val pagado = c.estado == EstadoCompromiso.PAGADO
    val conCheck = onAlternarPagado != null && !c.anulado && (pagado || c.saldo.esPositivo)
    FilaMovimiento(
        icono = if (esPrestamo) Icons.Rounded.Handshake else IconosCategoria.de(c.categoriaIcono),
        color = if (esPrestamo) colores.prestamo else colores.gasto,
        titulo = c.descripcion,
        subtitulo = partes.joinToString(" · "),
        monto = if (c.estado == EstadoCompromiso.PAGADO) c.monto else c.saldo,
        estado = c.estado,
        modifier = modifier,
        onClick = onClick,
        accion = if (conCheck) {
            {
                IconButton(onClick = onAlternarPagado!!) {
                    Icon(
                        if (pagado) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                        contentDescription = if (pagado) "Desmarcar ${c.descripcion}: vuelve a pendiente" else "Marcar ${c.descripcion} como pagado (${c.saldo.formatear()})",
                        tint = colores.pagado.contenido,
                    )
                }
            }
        } else {
            null
        },
    )
}

/** Fila de un ingreso: los esperados y no recibidos se marcan y no cuentan en balances. */
@Composable
fun FilaIngreso(i: Ingreso, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onAlternarRecibido: (() -> Unit)? = null) {
    val recibido = i.estado == EstadoIngreso.RECIBIDO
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
        accion = onAlternarRecibido?.let { alternar ->
            {
                IconButton(onClick = alternar) {
                    Icon(
                        if (recibido) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                        contentDescription = if (recibido) "Desmarcar ${i.descripcion}: vuelve a esperado" else "Marcar ${i.descripcion} como recibido",
                        tint = colores.ingreso.contenido,
                    )
                }
            }
        },
    )
}
