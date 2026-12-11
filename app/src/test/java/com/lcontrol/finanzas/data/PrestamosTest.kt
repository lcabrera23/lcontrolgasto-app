package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.sumar
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.repository.BeneficiarioRepositorioImpl
import com.lcontrol.finanzas.data.repository.CategoriaRepositorioImpl
import com.lcontrol.finanzas.data.repository.PagoRepositorioImpl
import com.lcontrol.finanzas.data.repository.PrestamoRepositorioImpl
import com.lcontrol.finanzas.data.repository.ResumenRepositorioImpl
import com.lcontrol.finanzas.data.repository.ReporteRepositorioImpl
import java.time.YearMonth
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorAbono
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.BorradorPrestamo
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/** Etapa 10: cuotas generadas, última recortada, abonos y sin doble conteo. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PrestamosTest {

    private class RelojFijo(var fecha: LocalDate) : Reloj {
        override fun hoy() = fecha
        override fun ahora(): Instant = Instant.parse("${fecha}T12:00:00Z")
    }

    private lateinit var db: LControlDatabase
    private val reloj = RelojFijo(LocalDate.of(2026, 3, 10))
    private lateinit var prestamos: PrestamoRepositorioImpl
    private lateinit var pagos: PagoRepositorioImpl
    private var categoriaId = 0L
    private var luisId = 0L

    @Before fun crear() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LControlDatabase::class.java).build()
        val categorias = CategoriaRepositorioImpl(db.categoriaDao(), reloj)
        categorias.sembrarSiVacio()
        categoriaId = categorias.observar(TipoCategoria.GASTO).first().first { it.nombre == "Préstamos" }.id
        luisId = BeneficiarioRepositorioImpl(db.beneficiarioDao(), reloj).guardar(0, "Luis", null, null, true)
        prestamos = PrestamoRepositorioImpl(db, db.prestamoDao(), db.compromisoDao(), db.pagoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
        pagos = PagoRepositorioImpl(db, db.compromisoDao(), db.pagoDao(), reloj)
    }

    @After fun cerrar() = db.close()

    private fun d(m: Int, dia: Int) = LocalDate.of(2026, m, dia)

    private suspend fun nuevo(total: Long? = 10_000_00, cuota: Long = 3_000_00) = prestamos.guardar(
        BorradorPrestamo(
            descripcion = "Préstamo Luis", beneficiarioId = luisId, categoriaId = categoriaId, montoInicial = total?.let(::Dinero),
            fechaPrestamo = d(3, 1), cuota = Dinero(cuota), recurrencia = Recurrencia(Frecuencia.MENSUAL, 15, fechaInicio = d(3, 15)), observaciones = null,
        ),
    )

    private suspend fun cuotas(id: Long) = prestamos.observarCuotas(id).first()

    private suspend fun pagar(compromisoId: Long, monto: Dinero) =
        pagos.guardar(BorradorPago(compromisoId = compromisoId, monto = monto, fecha = reloj.hoy(), metodo = MetodoPago.EFECTIVO, observaciones = null))

    @Test fun `genera cuotas sin duplicar y recorta la ultima al total`() = runBlocking<Unit> {
        val id = nuevo()
        assertEquals(listOf(d(3, 15) to Dinero(3_000_00), d(4, 15) to Dinero(3_000_00)), cuotas(id).map { it.fechaVencimiento to it.monto })
        assertEquals(0, prestamos.generarCuotas())

        reloj.fecha = d(7, 1)
        prestamos.generarCuotas()
        val montos = cuotas(id).map { it.monto }
        assertEquals(listOf(Dinero(3_000_00), Dinero(3_000_00), Dinero(3_000_00), Dinero(1_000_00)), montos)
        // Sin doble conteo: las cuotas suman exactamente la deuda y no se generan más.
        assertEquals(Dinero(10_000_00), montos.sumar())
        reloj.fecha = d(9, 1)
        assertEquals(0, prestamos.generarCuotas())
    }

    @Test fun `abono extraordinario reduce el saldo y recorta las cuotas futuras`() = runBlocking<Unit> {
        val id = nuevo()
        pagar(cuotas(id).first { it.fechaVencimiento == d(3, 15) }.id, Dinero(3_000_00))

        try {
            prestamos.registrarAbono(BorradorAbono(id, Dinero(7_500_00), reloj.hoy(), MetodoPago.EFECTIVO, null))
            fail("Debió rechazar un abono mayor a lo que se debe")
        } catch (_: ErrorNegocio) {
        }
        prestamos.registrarAbono(BorradorAbono(id, Dinero(5_000_00), reloj.hoy(), MetodoPago.EFECTIVO, null))

        val p = prestamos.observarUno(id).first()!!
        assertEquals(Dinero(8_000_00), p.situacion.abonado)
        assertEquals(Dinero(2_000_00), p.situacion.saldo)
        val pendientes = cuotas(id).filter { it.origen == OrigenCompromiso.CUOTA_PRESTAMO && !it.saldo.esCero }
        assertEquals(listOf(d(4, 15) to Dinero(2_000_00)), pendientes.map { it.fechaVencimiento to it.monto })
    }

    @Test fun `al pagar todo queda saldado y pausar quita cuotas futuras sin pagos`() = runBlocking<Unit> {
        val id = nuevo(total = 6_000_00)
        prestamos.cambiarEstado(id, EstadoPrestamo.PAUSADO)
        // Hoy es 10/03: la cuota del 15/03 también es futura y sin pagos.
        assertEquals(emptyList<LocalDate>(), cuotas(id).map { it.fechaVencimiento })

        prestamos.cambiarEstado(id, EstadoPrestamo.ACTIVO)
        assertEquals(listOf(d(3, 15), d(4, 15)), cuotas(id).map { it.fechaVencimiento })
        cuotas(id).forEach { pagar(it.id, it.monto) }
        val p = prestamos.observarUno(id).first()!!
        assertEquals(EstadoPrestamo.SALDADO, p.estadoVisible)
    }

    @Test fun `sin monto total genera la cuota indefinidamente`() = runBlocking<Unit> {
        val id = nuevo(total = null, cuota = 1_500_00)
        reloj.fecha = d(12, 1)
        prestamos.generarCuotas()
        assertEquals(11, cuotas(id).size) // marzo 2026 a enero 2027
        assertEquals(null, prestamos.observarUno(id).first()!!.situacion.saldo)
    }

    @Test fun `el resumen del mes cuenta la cuota y no la deuda completa`() = runBlocking<Unit> {
        val id = nuevo()
        val resumen = ResumenRepositorioImpl(db.compromisoDao(), db.ingresoDao(), db.pagoDao(), reloj)
        assertEquals(Dinero(3_000_00), resumen.observarResumen(YearMonth.of(2026, 3)).first().gastosMes)

        prestamos.registrarAbono(BorradorAbono(id, Dinero(1_000_00), reloj.hoy(), MetodoPago.EFECTIVO, null))
        val marzo = resumen.observarResumen(YearMonth.of(2026, 3)).first()
        // El abono es un pago real del mes; la cuota sigue siendo 3,000.
        assertEquals(Dinero(4_000_00), marzo.gastosMes)
        assertEquals(Dinero(1_000_00), marzo.abonadoPeriodo)
    }

    @Test fun `reporte anual agrupa por mes, categoría y beneficiario`() = runBlocking<Unit> {
        val id = nuevo()
        val marzo = prestamos.observarCuotas(id).first().first { it.fechaVencimiento == d(3, 15) }
        pagos.guardar(BorradorPago(0, marzo.id, Dinero(3_000_00), d(3, 10), MetodoPago.EFECTIVO, null))

        val r = ReporteRepositorioImpl(db.reporteDao()).observar(YearMonth.of(2026, 1), YearMonth.of(2026, 12)).first()
        assertEquals(Dinero(6_000_00), r.gastos)
        assertEquals(Dinero(3_000_00), r.pagado)
        assertEquals(listOf("Préstamos"), r.gastosPorCategoria.map { it.nombre })
        assertEquals(1f, r.gastosPorCategoria.single().porcentaje)
        assertEquals(listOf("Luis"), r.gastosPorBeneficiario.map { it.nombre })
        assertEquals(12, r.serieMensual.size)
        assertEquals(Dinero(3_000_00), r.serieMensual.first { it.mes == YearMonth.of(2026, 3) }.gastos)
        assertEquals(Dinero(3_000_00), r.serieMensual.first { it.mes == YearMonth.of(2026, 4) }.gastos)
        assertEquals(Dinero.CERO, r.serieMensual.first { it.mes == YearMonth.of(2026, 5) }.gastos)
    }
}
