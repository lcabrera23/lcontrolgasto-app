package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.domain.asistente.EscenarioFinanciero.p
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RespondedorLocalTest {

    private val a = EscenarioFinanciero.analisis()
    private val e = EvaluadorFinanciero.evaluar(a)

    @Test fun `detecta las preguntas sugeridas y frecuentes`() {
        val casos = mapOf(
            "Analiza mis finanzas" to Intencion.ANALISIS_GENERAL,
            "¿Cómo están mis finanzas este mes?" to Intencion.ANALISIS_GENERAL,
            "¿Qué debo mejorar?" to Intencion.MEJORAR,
            "¿Dónde gasto más dinero?" to Intencion.GASTOS_ALTOS,
            "¿Cuál es mi gasto más elevado?" to Intencion.GASTOS_ALTOS,
            "¿Estoy gastando demasiado?" to Intencion.GASTOS_ALTOS,
            "¿Cuánto puedo ahorrar?" to Intencion.AHORRO,
            "¿Qué pagos debo priorizar?" to Intencion.PRIORIDADES,
            "¿Cómo están mis deudas?" to Intencion.DEUDAS,
            "¿Cuánto gasto en préstamos?" to Intencion.DEUDAS,
            "¿Cuánto tengo pendiente de pagar?" to Intencion.PENDIENTE,
            "¿Cuánto dinero me queda después de pagar mis compromisos?" to Intencion.DISPONIBLE,
            "¿Cuánto dinero he gastado?" to Intencion.GASTADO,
            "¿Cómo puedo organizar mejor mi sueldo?" to Intencion.MEJORAR,
            "¿Estoy administrando correctamente mis ingresos?" to Intencion.INGRESOS,
            "Hola" to Intencion.SALUDO,
        )
        casos.forEach { (pregunta, esperada) -> assertEquals(pregunta, esperada, RespondedorLocal.detectar(pregunta)) }
    }

    @Test fun `fuera de tema responde el mensaje fijo`() {
        listOf("¿Quién ganó el partido de ayer?", "Escríbeme código en Python", "¿Qué opinas del presidente?").forEach {
            val r = RespondedorLocal.responder(it, a, e)
            assertTrue(it, r.fueraDeTema)
            assertEquals(RespondedorLocal.MENSAJE_FUERA_DE_TEMA, r.texto)
        }
    }

    @Test fun `analisis general usa la estructura y cifras reales`() {
        val r = RespondedorLocal.responder("Analiza mis finanzas", a, e)
        assertFalse(r.fueraDeTema)
        assertTrue(r.texto.contains("**Situación actual:**"))
        assertTrue(r.texto.contains("RD$ 60,000.00"))
        assertTrue(r.texto.contains("RD$ 16,000.00"))
        assertTrue(r.texto.contains("91/100"))
        assertTrue(r.recomendaciones.isNotEmpty())
        // Lo redactado localmente solo usa cifras del análisis.
        assertTrue(VerificadorCifras.respaldada(r.texto, a.montosConocidos()))
    }

    @Test fun `todas las respuestas locales estan respaldadas por los registros`() {
        Intencion.entries.filter { it != Intencion.FUERA_DE_TEMA }.forEach { i ->
            val pregunta = mapOf(
                Intencion.ANALISIS_GENERAL to "analiza", Intencion.MEJORAR to "mejorar", Intencion.GASTOS_ALTOS to "donde gasto",
                Intencion.AHORRO to "ahorrar", Intencion.PRIORIDADES to "priorizar", Intencion.DEUDAS to "deudas",
                Intencion.PENDIENTE to "pendiente", Intencion.DISPONIBLE to "disponible", Intencion.INGRESOS to "ingresos",
                Intencion.GASTADO to "gastado", Intencion.SALUDO to "hola",
            ).getValue(i)
            val r = RespondedorLocal.responder(pregunta, a, e)
            val sueltas = VerificadorCifras.noRespaldadas(r.texto, a.montosConocidos())
            // Única cifra derivada permitida: la proyección anual de ahorro (meta × 12) y la meta redondeada.
            val permitidas = setOf(p(10_800).centavos, p(129_600).centavos, p(2_000).centavos)
            assertTrue("$i: $sueltas", sueltas.all { it in permitidas })
        }
    }

    @Test fun `prioridades ordena vencidos y luego proximos sin inventar recargos`() {
        val r = RespondedorLocal.responder("¿Qué pagos debo priorizar?", a, e)
        assertTrue(r.texto.indexOf("Luz") < r.texto.indexOf("Supermercado"))
        assertTrue(r.texto.contains("no tengo datos de intereses o recargos"))
    }

    @Test fun `deudas distingue cuota de saldo`() {
        val r = RespondedorLocal.responder("¿Cómo están mis deudas?", a, e)
        assertTrue(r.texto.contains("cuota RD$ 5,000.00"))
        assertTrue(r.texto.contains("saldo RD$ 45,000.00 de RD$ 60,000.00"))
    }

    @Test fun `disponible excluye ingresos esperados`() {
        val r = RespondedorLocal.responder("¿Cuánto dinero me queda después de pagar?", a, e)
        assertTrue(r.texto.contains("No incluyo RD$ 16,000.00"))
        assertTrue(r.texto.contains("RD$ 20,000.00"))
    }

    @Test fun `verificador detecta cifras inventadas y acepta redondeos`() {
        val k = a.montosConocidos()
        assertTrue(VerificadorCifras.respaldada("Recibiste RD$ 60,000 y gastaste RD$ 40,000.00", k))
        assertTrue(VerificadorCifras.respaldada("Te quedan RD$ 56,000.00", k)) // 60,000 − 4,000 no; 76,000 − 20,000 sí
        assertEquals(listOf(p(123_456).centavos), VerificadorCifras.noRespaldadas("Tienes RD$ 123,456.00 ahorrados", k))
        assertEquals(listOf(p(1_500).centavos, p(250).centavos), VerificadorCifras.extraer("RD$ 1,500.00 y RD$250"))
    }
}
