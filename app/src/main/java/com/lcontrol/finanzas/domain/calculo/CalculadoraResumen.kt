package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.sumarDinero
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import java.time.LocalDate

/** Datos mínimos de un compromiso para calcular indicadores. */
data class CompromisoParaResumen(
    val monto: Dinero,
    val pagado: Dinero,
    val vencimiento: LocalDate,
    val esFijo: Boolean,
)

data class ResumenFinanciero(
    /** Ingresos RECIBIDOS con fecha en el período. */
    val ingresosMes: Dinero,
    /** Monto total de compromisos que vencen en el período. */
    val gastosMes: Dinero,
    val gastosFijos: Dinero,
    /** Monto de compromisos del período ya saldados. */
    val totalPagado: Dinero,
    /** Lo abonado a los compromisos del período (incluye abonos parciales), sin exceder su monto. */
    val abonadoPeriodo: Dinero,
    /** Saldo de compromisos del período sin abonos y no vencidos. */
    val totalPendiente: Dinero,
    /** Saldo de compromisos del período con abonos y no vencidos. */
    val totalParcial: Dinero,
    /** Saldo vencido: del período y atrasados de meses anteriores. */
    val totalVencido: Dinero,
    /** Pagos efectivamente realizados dentro del período (base caja). */
    val pagosRealizados: Dinero,
    /** Ingresos recibidos − pagos realizados en el período. */
    val balanceReal: Dinero,
    /** Saldo pendiente del período + atrasados. */
    val compromisosPendientes: Dinero,
    /** Balance real − compromisos pendientes. */
    val balanceDespuesCompromisos: Dinero,
    /** Ingresos recibidos − pagos, acumulado hasta la fecha de corte. */
    val disponibleAcumulado: Dinero,
    val cantidadPendientes: Int,
    val cantidadVencidos: Int,
)

/**
 * Indicadores del dashboard (docs/ARQUITECTURA.md §9). Función pura: Room aporta los datos como Flow
 * y este cálculo se repite automáticamente cada vez que cambia un ingreso, compromiso o pago.
 */
object CalculadoraResumen {

    fun calcular(
        compromisosDelPeriodo: List<CompromisoParaResumen>,
        atrasados: List<CompromisoParaResumen>,
        ingresosRecibidosPeriodo: Dinero,
        pagosRealizadosPeriodo: Dinero,
        ingresosRecibidosAcumulados: Dinero,
        pagosRealizadosAcumulados: Dinero,
        hoy: LocalDate,
    ): ResumenFinanciero {
        fun estadoDe(c: CompromisoParaResumen) = CalculadoraEstado.estado(c.monto, c.pagado, c.vencimiento, hoy)
        fun saldoDe(c: CompromisoParaResumen) = CalculadoraEstado.saldo(c.monto, c.pagado)

        val porEstado = compromisosDelPeriodo.groupBy(::estadoDe)
        fun lista(e: EstadoCompromiso) = porEstado[e].orEmpty()

        val atrasadosConSaldo = atrasados.filter { saldoDe(it).esPositivo }
        val saldoAtrasados = atrasadosConSaldo.sumarDinero(::saldoDe)

        val pendientesPeriodo = compromisosDelPeriodo.sumarDinero(::saldoDe)
        val compromisosPendientes = pendientesPeriodo + saldoAtrasados
        val balanceReal = ingresosRecibidosPeriodo - pagosRealizadosPeriodo

        return ResumenFinanciero(
            ingresosMes = ingresosRecibidosPeriodo,
            gastosMes = compromisosDelPeriodo.sumarDinero { it.monto },
            gastosFijos = compromisosDelPeriodo.filter { it.esFijo }.sumarDinero { it.monto },
            totalPagado = lista(EstadoCompromiso.PAGADO).sumarDinero { it.monto },
            abonadoPeriodo = compromisosDelPeriodo.sumarDinero { it.pagado.minimo(it.monto) },
            totalPendiente = lista(EstadoCompromiso.PENDIENTE).sumarDinero(::saldoDe),
            totalParcial = lista(EstadoCompromiso.PARCIAL).sumarDinero(::saldoDe),
            totalVencido = lista(EstadoCompromiso.VENCIDO).sumarDinero(::saldoDe) + saldoAtrasados,
            pagosRealizados = pagosRealizadosPeriodo,
            balanceReal = balanceReal,
            compromisosPendientes = compromisosPendientes,
            balanceDespuesCompromisos = balanceReal - compromisosPendientes,
            disponibleAcumulado = ingresosRecibidosAcumulados - pagosRealizadosAcumulados,
            cantidadPendientes = compromisosDelPeriodo.count { saldoDe(it).esPositivo } + atrasadosConSaldo.size,
            cantidadVencidos = lista(EstadoCompromiso.VENCIDO).size + atrasadosConSaldo.size,
        )
    }
}
