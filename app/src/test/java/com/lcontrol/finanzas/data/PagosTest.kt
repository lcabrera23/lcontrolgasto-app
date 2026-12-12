package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.repository.BeneficiarioRepositorioImpl
import com.lcontrol.finanzas.data.repository.CategoriaRepositorioImpl
import com.lcontrol.finanzas.data.repository.GastoRepositorioImpl
import com.lcontrol.finanzas.data.repository.PagoRepositorioImpl
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.domain.model.BorradorGasto
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.ErrorExcedeSaldo
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/** Etapa 9: pagos parciales, regla de sobrepago e historial. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PagosTest {

    private class RelojFijo(var fecha: LocalDate) : Reloj {
        override fun hoy() = fecha
        override fun ahora(): Instant = Instant.parse("${fecha}T12:00:00Z")
    }

    private lateinit var db: LControlDatabase
    private val reloj = RelojFijo(LocalDate.of(2026, 3, 10))
    private lateinit var gastos: GastoRepositorioImpl
    private lateinit var pagos: PagoRepositorioImpl
    private var categoriaId = 0L

    @Before fun crear() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LControlDatabase::class.java).build()
        val categorias = CategoriaRepositorioImpl(db.categoriaDao(), reloj)
        categorias.sembrarSiVacio()
        categoriaId = categorias.observar(TipoCategoria.GASTO).first().first().id
        gastos = GastoRepositorioImpl(db, db.compromisoDao(), db.pagoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
        pagos = PagoRepositorioImpl(db, db.compromisoDao(), db.pagoDao(), reloj)
    }

    @After fun cerrar() = db.close()

    private suspend fun nuevoGasto(monto: Long, tipo: TipoGasto = TipoGasto.FIJO) = gastos.guardar(
        BorradorGasto(
            descripcion = "Casa", categoriaId = categoriaId, beneficiarioId = null, monto = Dinero(monto),
            fechaRegistro = reloj.hoy(), fechaVencimiento = reloj.hoy().plusDays(10), tipoGasto = tipo, observaciones = null,
        ),
    )

    private fun pago(compromisoId: Long, monto: Long, id: Long = 0, fecha: LocalDate = reloj.hoy(), ajustar: Boolean = false) =
        BorradorPago(id, compromisoId, Dinero(monto), fecha, MetodoPago.EFECTIVO, null, ajustar)

    private suspend fun detalle(id: Long) = pagos.observarCompromiso(id).first()!!

    @Test fun `pagos parciales cambian el estado hasta quedar pagado`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        pagos.guardar(pago(id, 4_000_00))
        assertEquals(EstadoCompromiso.PARCIAL, detalle(id).estado)
        assertEquals(Dinero(6_000_00), detalle(id).saldo)
        pagos.guardar(pago(id, 6_000_00))
        assertEquals(EstadoCompromiso.PAGADO, detalle(id).estado)
        assertEquals(2, pagos.observarPagos(id).first().size)
    }

    @Test fun `no se permite pagar de mas en un gasto fijo`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        pagos.guardar(pago(id, 8_000_00))
        try {
            pagos.guardar(pago(id, 3_000_00, ajustar = true))
            fail("Debió rechazar el sobrepago")
        } catch (e: ErrorExcedeSaldo) {
            assertFalse(e.permiteAjuste)
            assertEquals(Dinero(2_000_00), e.saldo)
        }
        assertEquals(Dinero(10_000_00), detalle(id).monto)
        assertEquals(1, pagos.observarPagos(id).first().size)
    }

    @Test fun `gasto variable puede ajustar su monto para que el pago quepa`() = runBlocking<Unit> {
        val id = nuevoGasto(3_500_00, TipoGasto.VARIABLE)
        try {
            pagos.guardar(pago(id, 4_100_00))
            fail("Sin confirmar el ajuste debe rechazarse")
        } catch (e: ErrorExcedeSaldo) {
            assertTrue(e.permiteAjuste)
            assertEquals(Dinero(4_100_00), e.montoAjustado)
        }
        pagos.guardar(pago(id, 4_100_00, ajustar = true))
        assertEquals(Dinero(4_100_00), detalle(id).monto)
        assertEquals(EstadoCompromiso.PAGADO, detalle(id).estado)
    }

    @Test fun `corregir un pago libera su propio monto y valida fecha`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        val pagoId = pagos.guardar(pago(id, 10_000_00))
        // Corregirlo a un monto menor es válido aunque el compromiso esté saldado.
        pagos.guardar(pago(id, 9_000_00, id = pagoId))
        assertEquals(Dinero(1_000_00), detalle(id).saldo)
        try {
            pagos.guardar(pago(id, 500_00, fecha = reloj.hoy().plusDays(1)))
            fail("Debió rechazar la fecha futura")
        } catch (_: ErrorNegocio) {
        }
    }

    @Test fun `un gasto anulado no admite pagos y conserva su historial`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        pagos.guardar(pago(id, 2_000_00))
        gastos.eliminar(id)
        assertTrue(detalle(id).anulado)
        try {
            pagos.guardar(pago(id, 1_000_00))
            fail("Debió rechazar el pago")
        } catch (_: ErrorNegocio) {
        }
        assertEquals(1, pagos.observarPagos(id).first().size)
    }

    @Test fun `pago rapido abona solo lo que falta y se puede deshacer`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        pagos.guardar(pago(id, 4_000_00))
        val rapido = pagos.pagarSaldo(id)
        assertEquals(Dinero(6_000_00), rapido.monto)
        assertEquals(EstadoCompromiso.PAGADO, detalle(id).estado)
        assertEquals(Dinero(10_000_00), detalle(id).pagado)

        pagos.deshacerPagoRapido(rapido)
        assertEquals(EstadoCompromiso.PARCIAL, detalle(id).estado)
        assertEquals(Dinero(6_000_00), detalle(id).saldo)
        assertEquals(1, pagos.observarPagos(id).first().size)
    }

    @Test fun `pago rapido rechaza un gasto ya pagado`() = runBlocking<Unit> {
        val id = nuevoGasto(2_000_00)
        pagos.pagarSaldo(id)
        try {
            pagos.pagarSaldo(id)
            fail("No debe pagar dos veces")
        } catch (_: ErrorNegocio) {
        }
        assertEquals(1, pagos.observarPagos(id).first().size)
    }

    @Test fun `el check se puede marcar y desmarcar`() = runBlocking<Unit> {
        val id = nuevoGasto(3_000_00)
        pagos.pagarSaldo(id)
        assertEquals(EstadoCompromiso.PAGADO, detalle(id).estado)

        val quitado = pagos.quitarUltimoPago(id)
        assertTrue(quitado.desmarcado)
        assertEquals(EstadoCompromiso.PENDIENTE, detalle(id).estado)
        assertEquals(Dinero(3_000_00), detalle(id).saldo)

        pagos.deshacerPagoRapido(quitado)
        assertEquals(EstadoCompromiso.PAGADO, detalle(id).estado)
        assertEquals(1, pagos.observarPagos(id).first().size)
    }

    @Test fun `desmarcar con abonos previos deja pendiente lo del ultimo pago`() = runBlocking<Unit> {
        val id = nuevoGasto(10_000_00)
        pagos.guardar(pago(id, 4_000_00))
        pagos.pagarSaldo(id)
        pagos.quitarUltimoPago(id)
        assertEquals(EstadoCompromiso.PARCIAL, detalle(id).estado)
        assertEquals(Dinero(6_000_00), detalle(id).saldo)
    }
}
