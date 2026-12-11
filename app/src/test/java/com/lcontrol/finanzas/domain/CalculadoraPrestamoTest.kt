package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.CalculadoraPrestamo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculadoraPrestamoTest {

    private fun p(v: Long) = Dinero.dePesos(v)

    @Test fun `ultima cuota se recorta al saldo restante`() {
        // Deuda 12,000 con cuota 5,000 -> 5,000 / 5,000 / 2,000 y luego nada
        assertEquals(listOf(p(5_000), p(5_000), p(2_000)), CalculadoraPrestamo.montosCuotas(p(5_000), p(12_000), Dinero.CERO, 5))
    }

    @Test fun `considera lo ya programado`() {
        assertEquals(listOf(p(2_000)), CalculadoraPrestamo.montosCuotas(p(5_000), p(12_000), p(10_000), 3))
        assertTrue(CalculadoraPrestamo.montosCuotas(p(5_000), p(12_000), p(12_000), 3).isEmpty())
    }

    @Test fun `sin monto inicial genera cuotas completas`() {
        assertEquals(List(3) { p(1_500) }, CalculadoraPrestamo.montosCuotas(p(1_500), null, p(99_000), 3))
    }

    @Test fun `situacion abonado y saldo`() {
        val s = CalculadoraPrestamo.situacion(p(8_000), p(3_200))
        assertEquals(p(4_800), s.saldo)
        assertEquals(0.4f, s.progreso!!, 0.0001f)
        assertFalse(s.saldado)
        assertTrue(CalculadoraPrestamo.situacion(p(8_000), p(8_000)).saldado)
        assertNull(CalculadoraPrestamo.situacion(null, p(100)).saldo)
    }
}
