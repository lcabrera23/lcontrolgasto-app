package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.fecha.diaAjustado
import com.lcontrol.finanzas.domain.model.Frecuencia
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Configuración de repetición compartida por gastos recurrentes, ingresos recurrentes y préstamos.
 *
 * - MENSUAL:   día [dia1] de cada mes (recortado al último día: 31 -> 28/29 feb).
 * - QUINCENAL: días [dia1] y [dia2] de cada mes (dia2 nulo = último día del mes).
 * - SEMANAL:   cada 7 días a partir de [fechaInicio].
 * - ANUAL:     día [dia1] del mes [mesAnual] (nulo = mes de [fechaInicio]); 29-feb -> 28-feb en años no bisiestos.
 */
data class Recurrencia(
    val frecuencia: Frecuencia,
    val dia1: Int,
    val dia2: Int? = null,
    val mesAnual: Int? = null,
    val fechaInicio: LocalDate,
    val fechaFin: LocalDate? = null,
) {
    init {
        require(dia1 in 1..31) { "dia1 fuera de rango: $dia1" }
        require(dia2 == null || dia2 in 1..31) { "dia2 fuera de rango: $dia2" }
        require(mesAnual == null || mesAnual in 1..12) { "mesAnual fuera de rango: $mesAnual" }
        require(fechaFin == null || !fechaFin.isBefore(fechaInicio)) { "fechaFin anterior a fechaInicio" }
    }
}

object GeneradorFechas {

    /** Fechas de vencimiento de [r] dentro de [desde]..[hasta] (ambos inclusive), ordenadas y sin repetir. */
    fun fechasEntre(r: Recurrencia, desde: LocalDate, hasta: LocalDate): List<LocalDate> {
        val inicio = maxOf(desde, r.fechaInicio)
        val fin = r.fechaFin?.let { minOf(it, hasta) } ?: hasta
        if (inicio.isAfter(fin)) return emptyList()

        val fechas = when (r.frecuencia) {
            Frecuencia.MENSUAL -> porMes(inicio, fin) { listOf(it.diaAjustado(r.dia1)) }
            Frecuencia.QUINCENAL -> porMes(inicio, fin) {
                listOf(it.diaAjustado(r.dia1), it.diaAjustado(r.dia2 ?: 31))
            }
            Frecuencia.SEMANAL -> semanales(r.fechaInicio, inicio, fin)
            Frecuencia.ANUAL -> {
                val mes = r.mesAnual ?: r.fechaInicio.monthValue
                (inicio.year..fin.year).map { YearMonth.of(it, mes).diaAjustado(r.dia1) }
            }
        }
        return fechas.filter { !it.isBefore(inicio) && !it.isAfter(fin) }.distinct().sorted()
    }

    private inline fun porMes(
        inicio: LocalDate,
        fin: LocalDate,
        fechasDelMes: (YearMonth) -> List<LocalDate>,
    ): List<LocalDate> {
        val resultado = mutableListOf<LocalDate>()
        var mes = YearMonth.from(inicio)
        val ultimo = YearMonth.from(fin)
        while (!mes.isAfter(ultimo)) {
            resultado += fechasDelMes(mes)
            mes = mes.plusMonths(1)
        }
        return resultado
    }

    private fun semanales(ancla: LocalDate, inicio: LocalDate, fin: LocalDate): List<LocalDate> {
        val dias = ChronoUnit.DAYS.between(ancla, inicio)
        val semanasHastaInicio = if (dias <= 0) 0 else (dias + 6) / 7
        val resultado = mutableListOf<LocalDate>()
        var fecha = ancla.plusWeeks(semanasHastaInicio)
        while (!fecha.isAfter(fin)) {
            resultado += fecha
            fecha = fecha.plusWeeks(1)
        }
        return resultado
    }
}
