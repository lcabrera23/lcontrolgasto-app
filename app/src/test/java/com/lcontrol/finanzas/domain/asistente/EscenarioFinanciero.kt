package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoIngreso
import java.time.LocalDate
import java.time.YearMonth

/**
 * Escenario fijo (hoy 11/12/2026):
 * - Sueldo recibido RD$ 60,000 cada mes (sep–dic) + RD$ 16,000 extra esperado el 20/12.
 * - Meses previos: alquiler 20,000 + comida 8,000 + luz 3,000 + cuota 5,000 = 36,000, todo pagado.
 * - Diciembre: alquiler 20,000 pagado; comida 12,000 pendiente (15/12); luz 3,000 vencida (08/12); cuota 5,000 (25/12).
 * - Préstamo cooperativa: 60,000 iniciales, 15,000 abonados.
 */
object EscenarioFinanciero {
    val hoy: LocalDate = LocalDate.of(2026, 12, 11)
    val mes: YearMonth = YearMonth.of(2026, 12)

    fun p(v: Long) = Dinero.dePesos(v)

    private var siguienteId = 100L
    private fun c(
        desc: String, cat: String, monto: Long, pagado: Long, fecha: LocalDate,
        origen: OrigenCompromiso = OrigenCompromiso.RECURRENTE, tipo: TipoGasto = TipoGasto.FIJO, prestamo: Long? = null, id: Long? = null,
    ) = CompromisoParaAnalisis(id ?: siguienteId++, desc, cat, p(monto), p(pagado), fecha, origen, tipo, prestamo)

    fun datos(
        extraEsperado: Boolean = true,
        compromisosDic: List<CompromisoParaAnalisis>? = null,
        atrasados: List<CompromisoParaAnalisis> = emptyList(),
        conHistorial: Boolean = true,
        ingresosDic: Long = 60_000,
    ): DatosFinancieros {
        val previos = if (conHistorial) listOf(9, 10, 11) else emptyList()
        val ingresos = buildList {
            previos.forEach { m -> add(IngresoParaAnalisis("Sueldo", "Salario", p(60_000), LocalDate.of(2026, m, 1), TipoIngreso.RECURRENTE, EstadoIngreso.RECIBIDO)) }
            if (ingresosDic > 0) add(IngresoParaAnalisis("Sueldo", "Salario", p(ingresosDic), LocalDate.of(2026, 12, 1), TipoIngreso.RECURRENTE, EstadoIngreso.RECIBIDO))
            if (extraEsperado) add(IngresoParaAnalisis("Proyecto", "Extra", p(16_000), LocalDate.of(2026, 12, 20), TipoIngreso.EXTRAORDINARIO, EstadoIngreso.ESPERADO))
        }
        val compromisos = buildList {
            previos.forEach { m ->
                add(c("Alquiler", "Vivienda", 20_000, 20_000, LocalDate.of(2026, m, 5)))
                add(c("Supermercado", "Alimentación", 8_000, 8_000, LocalDate.of(2026, m, 15), OrigenCompromiso.UNICO, TipoGasto.VARIABLE))
                add(c("Luz", "Servicios", 3_000, 3_000, LocalDate.of(2026, m, 8)))
                add(c("Cuota cooperativa", "Préstamos", 5_000, 5_000, LocalDate.of(2026, m, 25), OrigenCompromiso.CUOTA_PRESTAMO, prestamo = 1))
            }
            addAll(
                compromisosDic ?: listOf(
                    c("Alquiler", "Vivienda", 20_000, 20_000, LocalDate.of(2026, 12, 5), id = 1),
                    c("Supermercado", "Alimentación", 12_000, 0, LocalDate.of(2026, 12, 15), OrigenCompromiso.UNICO, TipoGasto.VARIABLE, id = 2),
                    c("Luz", "Servicios", 3_000, 0, LocalDate.of(2026, 12, 8), id = 3),
                    c("Cuota cooperativa", "Préstamos", 5_000, 0, LocalDate.of(2026, 12, 25), OrigenCompromiso.CUOTA_PRESTAMO, prestamo = 1, id = 4),
                ),
            )
        }
        val pagadoDic = compromisos.filter { it.vencimiento.monthValue == 12 }.fold(Dinero.CERO) { a, x -> a + x.pagado }
        return DatosFinancieros(
            mes = mes,
            hoy = hoy,
            ingresos = ingresos,
            compromisos = compromisos,
            atrasados = atrasados,
            prestamos = listOf(
                PrestamoParaAnalisis(1, "Cooperativa", p(5_000), Frecuencia.MENSUAL, p(60_000), p(15_000), EstadoPrestamo.ACTIVO, LocalDate.of(2026, 12, 25)),
            ),
            pagosRealizadosMes = pagadoDic,
            ingresosRecibidosAcumulados = p(60_000L * previos.size + ingresosDic),
            pagosRealizadosAcumulados = p(36_000L * previos.size) + pagadoDic,
        )
    }

    fun analisis(datos: DatosFinancieros = datos()) = AnalizadorFinanciero.analizar(datos)
}
