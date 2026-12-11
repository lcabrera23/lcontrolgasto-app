package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.ArmadorReporte
import org.junit.Assert.assertEquals
import org.junit.Test

class ArmadorReporteTest {
    private fun g(n: String, c: Long) = Triple(n, null as String?, Dinero(c) to Dinero.CERO)

    @Test fun `agrupa el resto en Otros conservando el total`() {
        val datos = (1..8).map { g("C$it", it * 100L) }
        val r = ArmadorReporte.grupos(datos, maximo = 4)
        assertEquals(listOf("C8", "C7", "C6", "Otros"), r.map { it.nombre })
        assertEquals(Dinero(3600), r.fold(Dinero.CERO) { a, x -> a + x.total })
        assertEquals(1f, r.sumOf { it.porcentaje.toDouble() }.toFloat(), 0.0001f)
    }

    @Test fun `sin datos no hay grupos`() {
        assertEquals(emptyList<Any>(), ArmadorReporte.grupos(emptyList()))
    }
}
