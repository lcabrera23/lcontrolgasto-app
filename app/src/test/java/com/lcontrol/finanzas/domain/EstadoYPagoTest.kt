package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.CalculadoraEstado
import com.lcontrol.finanzas.domain.calculo.ResultadoValidacionPago
import com.lcontrol.finanzas.domain.calculo.ValidadorPago
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EstadoYPagoTest {

    private val hoy = LocalDate.of(2026, 12, 11)
    private fun p(v: Long) = Dinero.dePesos(v)

    @Test fun `ejemplo prestamo Juan con abonos parciales`() {
        val vence = LocalDate.of(2026, 12, 20)
        assertEquals(EstadoCompromiso.PENDIENTE, CalculadoraEstado.estado(p(5_000), p(0), vence, hoy))
        assertEquals(EstadoCompromiso.PARCIAL, CalculadoraEstado.estado(p(5_000), p(2_000), vence, hoy))
        assertEquals(p(3_000), CalculadoraEstado.saldo(p(5_000), p(2_000)))
        assertEquals(EstadoCompromiso.PAGADO, CalculadoraEstado.estado(p(5_000), p(5_000), vence, hoy))
    }

    @Test fun `vencido cuando pasa la fecha con saldo, con o sin abonos`() {
        val ayer = hoy.minusDays(1)
        assertEquals(EstadoCompromiso.VENCIDO, CalculadoraEstado.estado(p(2_000), p(0), ayer, hoy))
        assertEquals(EstadoCompromiso.VENCIDO, CalculadoraEstado.estado(p(2_000), p(500), ayer, hoy))
        assertEquals(EstadoCompromiso.PAGADO, CalculadoraEstado.estado(p(2_000), p(2_000), ayer, hoy))
    }

    @Test fun `vence hoy aun no esta vencido`() {
        assertEquals(EstadoCompromiso.PENDIENTE, CalculadoraEstado.estado(p(1_000), p(0), hoy, hoy))
    }

    @Test fun `validacion de pagos`() {
        assertEquals(ResultadoValidacionPago.Valido, ValidadorPago.validar(p(3_000), p(3_000), hoy, hoy))
        assertEquals(ResultadoValidacionPago.MontoInvalido, ValidadorPago.validar(Dinero.CERO, p(3_000), hoy, hoy))
        assertEquals(ResultadoValidacionPago.FechaFutura, ValidadorPago.validar(p(10), p(3_000), hoy.plusDays(1), hoy))
        assertEquals(ResultadoValidacionPago.CompromisoSaldado, ValidadorPago.validar(p(10), Dinero.CERO, hoy, hoy))
        assertEquals(
            ResultadoValidacionPago.ExcedeSaldo(saldo = p(3_000), exceso = p(500)),
            ValidadorPago.validar(p(3_500), p(3_000), hoy, hoy),
        )
    }
}
