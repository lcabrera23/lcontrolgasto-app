package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.sumar
import java.time.YearMonth

/** Un grupo del reporte (categoría o beneficiario) con su porcentaje sobre el total. */
data class GrupoReporte(val nombre: String, val icono: String?, val total: Dinero, val pagado: Dinero, val porcentaje: Float)

data class PuntoMensual(val mes: YearMonth, val ingresos: Dinero, val gastos: Dinero)

data class ReporteFinanciero(
    val ingresos: Dinero,
    val gastos: Dinero,
    val pagado: Dinero,
    val gastosPorCategoria: List<GrupoReporte>,
    val gastosPorBeneficiario: List<GrupoReporte>,
    val ingresosPorCategoria: List<GrupoReporte>,
    val serieMensual: List<PuntoMensual>,
) {
    val diferencia: Dinero get() = ingresos - gastos
    val vacio: Boolean get() = !ingresos.esPositivo && !gastos.esPositivo
}

object ArmadorReporte {

    /** Calcula porcentajes (solo visuales) y agrupa el resto en "Otros" si hay más de [maximo] grupos. */
    fun grupos(datos: List<Triple<String, String?, Pair<Dinero, Dinero>>>, maximo: Int = 6): List<GrupoReporte> {
        val total = datos.map { it.third.first }.sumar()
        val ordenados = datos.sortedByDescending { it.third.first }
        val visibles = if (ordenados.size > maximo) ordenados.take(maximo - 1) else ordenados
        val resto = ordenados.drop(visibles.size)
        fun pct(d: Dinero) = if (total.esPositivo) (d.centavos.toDouble() / total.centavos).toFloat() else 0f
        val lista = visibles.map { (nombre, icono, montos) -> GrupoReporte(nombre, icono, montos.first, montos.second, pct(montos.first)) }
        if (resto.isEmpty()) return lista
        val otros = resto.map { it.third.first }.sumar()
        return lista + GrupoReporte("Otros", null, otros, resto.map { it.third.second }.sumar(), pct(otros))
    }

    /** Serie de [desde]..[hasta] rellenando con cero los meses sin movimientos. */
    fun serie(desde: YearMonth, hasta: YearMonth, ingresos: Map<YearMonth, Dinero>, gastos: Map<YearMonth, Dinero>): List<PuntoMensual> =
        generateSequence(desde) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(hasta) }
            .map { PuntoMensual(it, ingresos[it] ?: Dinero.CERO, gastos[it] ?: Dinero.CERO) }
            .toList()
}
