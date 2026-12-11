package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import java.time.LocalDate

/**
 * Reglas (docs/ARQUITECTURA.md §9):
 * - saldo <= 0                 -> PAGADO
 * - hoy > fechaVencimiento     -> VENCIDO (aunque tenga abonos)
 * - pagado > 0                 -> PARCIAL
 * - en otro caso               -> PENDIENTE
 */
object CalculadoraEstado {

    fun saldo(monto: Dinero, pagado: Dinero): Dinero = (monto - pagado).noNegativo()

    fun estado(monto: Dinero, pagado: Dinero, vencimiento: LocalDate, hoy: LocalDate): EstadoCompromiso =
        when {
            saldo(monto, pagado).esCero -> EstadoCompromiso.PAGADO
            hoy.isAfter(vencimiento) -> EstadoCompromiso.VENCIDO
            pagado.esPositivo -> EstadoCompromiso.PARCIAL
            else -> EstadoCompromiso.PENDIENTE
        }
}
