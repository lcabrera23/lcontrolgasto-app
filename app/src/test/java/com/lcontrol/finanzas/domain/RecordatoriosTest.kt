package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.ArmadorRecordatorios
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecordatoriosTest {
    private val hoy = LocalDate.of(2026, 12, 11)

    private fun c(id: Long, desc: String, fecha: LocalDate, monto: Long, pagado: Long = 0, beneficiario: String? = null) = CompromisoDetalle(
        id = id, descripcion = desc, categoriaId = 1, categoria = "Servicios", beneficiarioId = null, beneficiario = beneficiario,
        monto = Dinero(monto), pagado = Dinero(pagado), saldo = Dinero(monto - pagado), cantidadPagos = 0, fechaVencimiento = fecha,
        origen = OrigenCompromiso.UNICO, tipoGasto = TipoGasto.FIJO, estado = EstadoCompromiso.PENDIENTE, prestamoId = null, gastoRecurrenteId = null,
    )

    @Test fun `aviso individual con mañana y monto`() {
        val r = ArmadorRecordatorios.armar(listOf(c(1, "Internet", hoy.plusDays(1), 2_000_00)), hoy, dias = 1)
        assertEquals(1, r.size)
        assertEquals("Mañana vence Internet", r[0].titulo)
        assertEquals("RD$ 2,000.00", r[0].texto)
    }

    @Test fun `parcial indica lo que falta y respeta la anticipación`() {
        val r = ArmadorRecordatorios.armar(
            listOf(c(1, "Luz", hoy, 3_500_00, pagado = 1_000_00), c(2, "Gym", hoy.plusDays(3), 1_500_00)),
            hoy, dias = 1,
        )
        assertEquals(listOf("Hoy vence Luz"), r.map { it.titulo })
        assertEquals("Te falta RD$ 2,500.00 de RD$ 3,500.00", r[0].texto)
    }

    @Test fun `vencidos se agrupan y pagados no avisan`() {
        val r = ArmadorRecordatorios.armar(
            listOf(
                c(1, "Casa", hoy.minusDays(5), 10_000_00),
                c(2, "Préstamo", hoy.minusDays(1), 3_000_00, beneficiario = "Luis"),
                c(3, "Agua", hoy.minusDays(2), 500_00, pagado = 500_00),
            ),
            hoy, dias = 0,
        )
        assertEquals(1, r.size)
        assertEquals("Tienes 2 pagos vencidos", r[0].titulo)
        assertEquals("Total pendiente: RD$ 13,000.00", r[0].texto)
        assertTrue(r[0].detalle.contains("Préstamo · Luis · RD$ 3,000.00"))
    }

    @Test fun `muchos por vencer se resumen`() {
        val lista = (1L..5L).map { c(it, "G$it", hoy.plusDays(it % 3), 100_00) }
        val r = ArmadorRecordatorios.armar(lista, hoy, dias = 3)
        assertEquals(listOf("Tienes 5 pagos por vencer"), r.map { it.titulo })
        assertEquals("Total: RD$ 500.00", r[0].texto)
    }
}
