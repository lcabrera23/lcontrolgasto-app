package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.CalculadoraResumen
import com.lcontrol.finanzas.domain.calculo.CompromisoParaResumen
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalculadoraResumenTest {

    private val hoy = LocalDate.of(2026, 12, 11)
    private fun p(v: Long) = Dinero.dePesos(v)
    private fun c(monto: Long, pagado: Long, dia: Int, fijo: Boolean = true) =
        CompromisoParaResumen(p(monto), p(pagado), LocalDate.of(2026, 12, dia), fijo)

    @Test fun `indicadores del mes con pagos parciales y vencidos`() {
        val delMes = listOf(
            c(10_000, 10_000, 5),           // Casa: pagado
            c(2_000, 500, 20),              // Internet: parcial (saldo 1,500)
            c(3_500, 0, 10),                // Luz: vencido (saldo 3,500)
            c(5_000, 0, 25),                // Préstamo Juan: pendiente
            c(1_000, 0, 28, fijo = false),  // Gasto eventual: pendiente
        )
        val atrasados = listOf(
            CompromisoParaResumen(p(800), p(300), LocalDate.of(2026, 11, 30), true), // saldo 500
            CompromisoParaResumen(p(700), p(700), LocalDate.of(2026, 11, 15), true), // saldado: se ignora
        )
        val r = CalculadoraResumen.calcular(
            compromisosDelPeriodo = delMes,
            atrasados = atrasados,
            ingresosRecibidosPeriodo = p(76_000),
            pagosRealizadosPeriodo = p(10_800), // 10,000 + 500 + 300 abonado al atrasado este mes
            ingresosRecibidosAcumulados = p(150_000),
            pagosRealizadosAcumulados = p(100_000),
            hoy = hoy,
        )
        assertEquals(p(76_000), r.ingresosMes)
        assertEquals(p(21_500), r.gastosMes)
        assertEquals(p(20_500), r.gastosFijos)
        assertEquals(p(10_000), r.totalPagado)
        assertEquals(p(10_500), r.abonadoPeriodo)
        assertEquals(p(6_000), r.totalPendiente)
        assertEquals(p(1_500), r.totalParcial)
        assertEquals(p(4_000), r.totalVencido) // 3,500 del mes + 500 atrasado
        assertEquals(p(65_200), r.balanceReal)
        assertEquals(p(11_500), r.compromisosPendientes) // 1,500 + 3,500 + 5,000 + 1,000 + 500
        assertEquals(p(53_700), r.balanceDespuesCompromisos)
        assertEquals(p(50_000), r.disponibleAcumulado)
        assertEquals(5, r.cantidadPendientes)
        assertEquals(2, r.cantidadVencidos)
    }

    @Test fun `ingresos esperados no entran en balances y un sobrepago no genera saldo negativo`() {
        val r = CalculadoraResumen.calcular(
            compromisosDelPeriodo = listOf(c(1_000, 1_200, 15)),
            atrasados = emptyList(),
            ingresosRecibidosPeriodo = Dinero.CERO,
            pagosRealizadosPeriodo = p(1_200),
            ingresosRecibidosAcumulados = Dinero.CERO,
            pagosRealizadosAcumulados = p(1_200),
            hoy = hoy,
        )
        assertEquals(Dinero.CERO, r.compromisosPendientes)
        assertEquals(p(1_000), r.abonadoPeriodo)
        assertEquals(p(-1_200), r.balanceReal)
    }

    @Test fun `mes sin movimientos`() {
        val r = CalculadoraResumen.calcular(emptyList(), emptyList(), Dinero.CERO, Dinero.CERO, Dinero.CERO, Dinero.CERO, hoy)
        assertEquals(Dinero.CERO, r.balanceDespuesCompromisos)
        assertEquals(0, r.cantidadPendientes)
    }
}
