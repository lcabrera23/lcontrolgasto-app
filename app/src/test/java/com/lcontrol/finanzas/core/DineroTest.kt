package com.lcontrol.finanzas.core

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.dinero.sumar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DineroTest {

    @Test fun `suma y resta exactas en centavos`() {
        // 0.1 + 0.2 con Double daría 0.30000000000000004
        assertEquals(Dinero(30), Dinero(10) + Dinero(20))
        assertEquals(Dinero(300_000), Dinero.dePesos(5_000) - Dinero.dePesos(2_000))
        assertEquals(Dinero(600), listOf(Dinero(100), Dinero(200), Dinero(300)).sumar())
    }

    @Test(expected = ArithmeticException::class)
    fun `desbordamiento lanza excepcion en vez de dar un valor erroneo`() {
        Dinero(Long.MAX_VALUE) + Dinero(1)
    }

    @Test fun `noNegativo y minimo`() {
        assertEquals(Dinero.CERO, Dinero(-5).noNegativo())
        assertEquals(Dinero(5), Dinero(5).minimo(Dinero(9)))
    }

    @Test fun `formato RD con miles y dos decimales`() {
        assertEquals("RD$ 0.00", FormatoMoneda.formatear(Dinero.CERO))
        assertEquals("RD$ 0.05", FormatoMoneda.formatear(Dinero(5)))
        assertEquals("RD$ 1,234.56", FormatoMoneda.formatear(Dinero(123_456)))
        assertEquals("RD$ 10,000.00", FormatoMoneda.formatear(Dinero.dePesos(10_000)))
        assertEquals("RD$ 1,000,000.10", FormatoMoneda.formatear(Dinero(100_000_010)))
        assertEquals("-RD$ 3,000.00", FormatoMoneda.formatear(Dinero.dePesos(-3_000)))
        assertEquals("999.99", FormatoMoneda.formatear(Dinero(99_999), conSimbolo = false))
    }

    @Test fun `lectura de importes escritos por el usuario`() {
        assertEquals(Dinero(200_000), FormatoMoneda.leer("2000"))
        assertEquals(Dinero(200_000), FormatoMoneda.leer("2,000"))
        assertEquals(Dinero(123_450), FormatoMoneda.leer("RD$ 1,234.5"))
        assertEquals(Dinero(15_075), FormatoMoneda.leer(" 150.75 "))
        assertEquals(Dinero(500), FormatoMoneda.leer("5."))
        assertEquals(Dinero.CERO, FormatoMoneda.leer("0"))
    }

    @Test fun `lectura rechaza valores invalidos`() {
        assertNull(FormatoMoneda.leer(""))
        assertNull(FormatoMoneda.leer("abc"))
        assertNull(FormatoMoneda.leer("-50"))
        assertNull(FormatoMoneda.leer("10.555"))
        assertNull(FormatoMoneda.leer("1e5"))
        assertNull(FormatoMoneda.leer("1000000000")) // supera RD$ 999,999,999.99
    }
}
