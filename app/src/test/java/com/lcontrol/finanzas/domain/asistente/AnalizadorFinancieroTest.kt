package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.asistente.EscenarioFinanciero.p
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalizadorFinancieroTest {

    private val a = EscenarioFinanciero.analisis()

    @Test fun `diferencia ingresos recibidos de esperados`() {
        assertEquals(p(60_000), a.ingresos.recibidos)
        assertEquals(p(16_000), a.ingresos.esperados)
        assertEquals(p(76_000), a.ingresos.totalPrevisto)
        assertEquals(p(60_000), a.ingresos.recurrentesRecibidos)
        assertEquals(Dinero.CERO, a.ingresos.extraordinariosRecibidos)
        // El balance solo usa lo recibido.
        assertEquals(p(60_000), a.compromisos.resumen.ingresosMes)
    }

    @Test fun `gastos del mes por tipo y variacion contra el promedio de tres meses`() {
        assertEquals(p(40_000), a.gastos.totalMes)
        assertEquals(p(28_000), a.gastos.fijos)
        assertEquals(p(12_000), a.gastos.variables)
        assertEquals(p(5_000), a.gastos.cuotasPrestamos)
        assertEquals(p(36_000), a.gastos.promedioPrevio)
        assertEquals(11, a.gastos.variacion) // 4,000 / 36,000
        assertEquals("Vivienda", a.gastos.porCategoria.first().categoria)
        assertEquals(p(20_000), a.gastos.mayores.first().monto)
    }

    @Test fun `detecta categorias en aumento`() {
        val enAumento = a.gastos.categoriasEnAumento
        assertEquals(listOf("Alimentación"), enAumento.map { it.categoria })
        assertEquals(50, enAumento.first().variacion)
        assertEquals(p(8_000), enAumento.first().promedioPrevio)
    }

    @Test fun `compromisos pagados pendientes y vencidos`() {
        val r = a.compromisos.resumen
        assertEquals(p(20_000), r.pagosRealizados)
        assertEquals(p(3_000), r.totalVencido)
        assertEquals(p(20_000), r.compromisosPendientes) // 12,000 + 3,000 + 5,000
        assertEquals(p(40_000), r.balanceReal)
        assertEquals(p(20_000), r.balanceDespuesCompromisos)
        assertEquals(listOf("Luz"), a.compromisos.vencidos.map { it.descripcion })
        assertEquals(EstadoCompromiso.VENCIDO, a.compromisos.vencidos.first().estado)
        assertEquals(listOf("Supermercado"), a.compromisos.proximos.map { it.descripcion })
    }

    @Test fun `prestamos no confunden saldo con cuota`() {
        val pr = a.prestamos
        assertEquals(p(45_000), pr.saldoConocido)
        assertEquals(p(15_000), pr.abonadoTotal)
        assertEquals(p(5_000), pr.cuotasDelMes)
        assertEquals(0, pr.sinMontoInicial)
    }

    @Test fun `metricas en porcentaje`() {
        val m = a.metricas
        assertEquals(53, m.porcentajeComprometido) // 40,000 / 76,000
        assertEquals(67, m.porcentajeGastoIngreso) // 40,000 / 60,000
        assertEquals(p(36_000), m.margenEstimado)
        assertEquals(47, m.tasaAhorroEstimada)
        assertEquals(7, m.cargaDeuda)
        assertEquals(4, m.porcentajeVencido)
    }

    @Test fun `ingresos dependencia y regularidad`() {
        assertEquals("Salario", a.ingresos.fuentePrincipal)
        assertEquals(79, a.ingresos.dependenciaFuentePrincipal)
        assertEquals(0, a.ingresos.coeficienteVariacion)
        assertEquals(0, a.ingresos.variacion)
    }

    @Test fun `sin historial no hay variaciones ni promedios`() {
        val sin = EscenarioFinanciero.analisis(EscenarioFinanciero.datos(conHistorial = false))
        assertNull(sin.gastos.variacion)
        assertNull(sin.ingresos.coeficienteVariacion)
        assertTrue(sin.gastos.categoriasEnAumento.isEmpty())
    }

    @Test fun `sin movimientos`() {
        val vacio = EscenarioFinanciero.analisis(
            EscenarioFinanciero.datos(extraEsperado = false, compromisosDic = emptyList(), ingresosDic = 0),
        )
        assertTrue(vacio.sinMovimientos)
        assertNull(vacio.metricas.porcentajeComprometido)
        assertFalse(a.sinMovimientos)
    }

    @Test fun `montos conocidos incluyen las cifras clave`() {
        val k = a.montosConocidos()
        listOf(60_000L, 16_000, 76_000, 40_000, 36_000, 45_000, 20_000, 3_000).forEach {
            assertTrue("falta $it", p(it).centavos in k)
        }
    }
}
