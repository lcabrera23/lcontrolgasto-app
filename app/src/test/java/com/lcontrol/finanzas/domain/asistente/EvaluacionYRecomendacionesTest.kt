package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.asistente.EscenarioFinanciero.p
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluacionYRecomendacionesTest {

    private val a = EscenarioFinanciero.analisis()

    @Test fun `indice orientativo con su desglose`() {
        val e = EvaluadorFinanciero.evaluar(a)
        // 28 (53 % comprometido) + 25 (ahorro 47 %) + 17 (vencido 4 %) + 15 (carga 7 %) + 6 (tendencia +11 %)
        assertEquals(listOf(28, 25, 17, 15, 6), e.indicadores.map { it.puntos })
        assertEquals(91, e.indice)
        assertEquals(Clasificacion.SALUDABLE, e.clasificacion)
        assertTrue(e.limitaciones.any { it.contains("Solo se analiza lo registrado") })
    }

    @Test fun `sin ingresos no clasifica`() {
        val sin = EscenarioFinanciero.analisis(EscenarioFinanciero.datos(extraEsperado = false, ingresosDic = 0))
        val e = EvaluadorFinanciero.evaluar(sin)
        assertNull(e.indice)
        assertNull(e.clasificacion)
        assertFalse(e.tieneDatos)
        assertTrue(e.limitaciones.first().contains("No hay ingresos registrados"))
    }

    @Test fun `sin historial reescala sobre los puntos posibles`() {
        val e = EvaluadorFinanciero.evaluar(EscenarioFinanciero.analisis(EscenarioFinanciero.datos(conHistorial = false)))
        assertEquals(4, e.indicadores.size)
        assertEquals((85 * 100 + 45) / 90, e.indice) // 28+25+17+15 de 90
        assertTrue(e.limitaciones.any { it.contains("tendencia no se evaluó") })
    }

    @Test fun `escalas lineales y umbrales de clasificacion`() {
        assertEquals(30, EvaluadorFinanciero.escalaDescendente(50, 50, 100, 30))
        assertEquals(0, EvaluadorFinanciero.escalaDescendente(100, 50, 100, 30))
        assertEquals(15, EvaluadorFinanciero.escalaDescendente(75, 50, 100, 30))
        assertEquals(13, EvaluadorFinanciero.escalaAscendente(10, 0, 20, 25))
        assertEquals(Clasificacion.SALUDABLE, EvaluadorFinanciero.clasificar(75))
        assertEquals(Clasificacion.ESTABLE, EvaluadorFinanciero.clasificar(74))
        assertEquals(Clasificacion.NECESITA_MEJORAR, EvaluadorFinanciero.clasificar(35))
        assertEquals(Clasificacion.DELICADA, EvaluadorFinanciero.clasificar(34))
    }

    @Test fun `recomendaciones con cifras reales y en orden de prioridad`() {
        val recs = GeneradorRecomendaciones.generar(a)
        assertEquals(
            listOf(
                "Ponte al día con los pagos vencidos",
                "Reserva dinero para lo que vence esta semana",
                "Tus compromisos consumen gran parte de tus ingresos",
                "Aumentó el gasto en Alimentación",
                "Puedes empezar a ahorrar",
            ),
            recs.map { it.titulo },
        )
        assertTrue(recs[0].situacion.contains("RD$ 3,000.00"))
        assertTrue(recs[2].resultadoEstimado!!.contains("RD$ 2,000.00")) // 40,000 − 50 % de 76,000
        assertTrue(recs[3].resultadoEstimado!!.contains("RD$ 4,000.00"))
        val ahorro = recs.last()
        assertTrue(ahorro.accion.contains("RD$ 10,800.00")) // 30 % de 36,000
        assertTrue(ahorro.situacion.contains("proyección"))
    }

    @Test fun `margen negativo prioriza no gastar`() {
        val datos = EscenarioFinanciero.datos(extraEsperado = false, ingresosDic = 30_000)
        val recs = GeneradorRecomendaciones.generar(EscenarioFinanciero.analisis(datos))
        val r = recs.first { it.titulo.contains("superan") }
        assertEquals(1, r.prioridad)
        assertTrue(r.situacion.contains("RD$ 10,000.00"))
        assertFalse(recs.any { it.titulo == "Puedes empezar a ahorrar" })
    }

    @Test fun `porcentajes redondean y evitan division por cero`() {
        assertEquals(53, Porcentajes.de(p(40_000), p(76_000)))
        assertNull(Porcentajes.de(p(1), Dinero.CERO))
        assertEquals(-50, Porcentajes.variacion(p(50), p(100)))
        assertEquals(Dinero(3_333), Porcentajes.promedio(listOf(Dinero(5_000), Dinero(5_000), Dinero(0))))
    }
}
