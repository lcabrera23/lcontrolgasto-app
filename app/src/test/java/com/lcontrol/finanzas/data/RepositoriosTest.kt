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
import com.lcontrol.finanzas.data.repository.IngresoRepositorioImpl
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorGasto
import com.lcontrol.finanzas.domain.model.BorradorIngreso
import com.lcontrol.finanzas.domain.model.BorradorIngresoRecurrente
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoIngreso
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Repositorios contra el esquema real en memoria (sin SQLCipher). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RepositoriosTest {

    private class RelojFijo(var fecha: LocalDate) : Reloj {
        override fun hoy() = fecha
        override fun ahora(): Instant = Instant.parse("${fecha}T12:00:00Z")
    }

    private lateinit var db: LControlDatabase
    private val reloj = RelojFijo(LocalDate.of(2026, 3, 10))
    private lateinit var categorias: CategoriaRepositorioImpl
    private lateinit var beneficiarios: BeneficiarioRepositorioImpl
    private lateinit var ingresos: IngresoRepositorioImpl
    private lateinit var gastos: GastoRepositorioImpl

    @Before fun crear() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LControlDatabase::class.java).build()
        categorias = CategoriaRepositorioImpl(db.categoriaDao(), reloj)
        beneficiarios = BeneficiarioRepositorioImpl(db.beneficiarioDao(), reloj)
        ingresos = IngresoRepositorioImpl(db, db.ingresoDao(), db.ingresoRecurrenteDao(), db.categoriaDao(), reloj)
        gastos = GastoRepositorioImpl(db, db.compromisoDao(), db.pagoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
    }

    @After fun cerrar() = db.close()

    private suspend fun categoria(tipo: TipoCategoria) = categorias.observar(tipo).first().first().id

    private fun gasto(categoriaId: Long, monto: Long, pagadoAhora: Boolean = false, beneficiarioId: Long? = null) = BorradorGasto(
        descripcion = "Luz", categoriaId = categoriaId, beneficiarioId = beneficiarioId, monto = Dinero(monto),
        fechaRegistro = reloj.hoy(), fechaVencimiento = reloj.hoy().plusDays(5), tipoGasto = TipoGasto.VARIABLE,
        observaciones = null, pagadoAhora = pagadoAhora, metodoPago = MetodoPago.EFECTIVO,
    )

    @Test fun `la semilla de categorias se crea una sola vez`() = runBlocking<Unit> {
        categorias.sembrarSiVacio()
        val primera = categorias.observar(TipoCategoria.GASTO).first().size
        categorias.sembrarSiVacio()
        assertEquals(primera, categorias.observar(TipoCategoria.GASTO).first().size)
        assertTrue(categorias.observar(TipoCategoria.INGRESO).first().isNotEmpty())
    }

    @Test fun `no se permiten categorias duplicadas sin importar mayusculas`() = runBlocking<Unit> {
        categorias.guardar(0, "Luz", TipoCategoria.GASTO, null, true)
        try {
            categorias.guardar(0, "  luz ", TipoCategoria.GASTO, null, true)
            fail("Debió rechazar el duplicado")
        } catch (_: ErrorNegocio) {
        }
        // El mismo nombre sí puede existir en el otro tipo
        categorias.guardar(0, "Luz", TipoCategoria.INGRESO, null, true)
    }

    @Test fun `categoria y beneficiario en uso solo se desactivan`() = runBlocking<Unit> {
        val cat = categorias.guardar(0, "Préstamos", TipoCategoria.GASTO, null, true)
        val ben = beneficiarios.guardar(0, "Juan", null, null, true)
        gastos.guardar(gasto(cat, 500_000, beneficiarioId = ben))
        assertEquals(ResultadoEliminacion.DESACTIVADO, categorias.eliminar(cat))
        assertEquals(ResultadoEliminacion.DESACTIVADO, beneficiarios.eliminar(ben))
        assertEquals(false, categorias.obtener(cat)!!.activa)
        val libre = categorias.guardar(0, "Sin uso", TipoCategoria.GASTO, null, true)
        assertEquals(ResultadoEliminacion.ELIMINADO, categorias.eliminar(libre))
    }

    @Test fun `pagado ahora crea compromiso y pago en la misma operacion`() = runBlocking<Unit> {
        val cat = categorias.guardar(0, "Luz", TipoCategoria.GASTO, null, true)
        val id = gastos.guardar(gasto(cat, 350_000, pagadoAhora = true))
        val detalle = gastos.observarDelMes(YearMonth.of(2026, 3)).first().single { it.id == id }
        assertEquals(EstadoCompromiso.PAGADO, detalle.estado)
        assertEquals(Dinero(350_000), detalle.pagado)
        assertEquals(1, detalle.cantidadPagos)
    }

    @Test fun `no se puede bajar el monto por debajo de lo pagado y con pagos se anula`() = runBlocking<Unit> {
        val cat = categorias.guardar(0, "Luz", TipoCategoria.GASTO, null, true)
        val id = gastos.guardar(gasto(cat, 350_000, pagadoAhora = true))
        try {
            gastos.guardar(gastos.obtenerBorrador(id)!!.copy(monto = Dinero(100_000)))
            fail("Debió rechazar un monto menor a lo pagado")
        } catch (_: ErrorNegocio) {
        }
        assertEquals(ResultadoEliminacion.DESACTIVADO, gastos.eliminar(id))
        assertTrue(gastos.observarDelMes(YearMonth.of(2026, 3)).first().none { it.id == id })
        assertEquals(350_000L, db.pagoDao().totalPagado(id))
        // El pago queda en el historial pero ya no resta del balance
        assertEquals(0L, db.pagoDao().observarTotalEntre(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)).first())
        assertEquals(0L, db.pagoDao().observarTotalHasta(LocalDate.of(2026, 3, 31)).first())
        // Sin pagos sí se elimina
        val otro = gastos.guardar(gasto(cat, 100_000))
        assertEquals(ResultadoEliminacion.ELIMINADO, gastos.eliminar(otro))
    }

    @Test fun `ingresos recurrentes se generan sin duplicar y respetan la pausa`() = runBlocking<Unit> {
        val cat = categoria(TipoCategoria.INGRESO.also { categorias.sembrarSiVacio() })
        val plantilla = ingresos.guardarRecurrente(
            BorradorIngresoRecurrente(
                descripcion = "Sueldo", categoriaId = cat, origen = "Empresa", monto = Dinero(4_500_000),
                recurrencia = Recurrencia(Frecuencia.QUINCENAL, 15, null, null, LocalDate.of(2026, 3, 1)), observaciones = null,
            ),
        )
        // Horizonte: fin del mes siguiente → 15 y 31 de marzo, 15 y 30 de abril
        assertEquals(4, ingresos.observarDelMes(YearMonth.of(2026, 3)).first().size + ingresos.observarDelMes(YearMonth.of(2026, 4)).first().size)
        assertEquals(0, ingresos.generarEsperados())
        assertEquals(0, ingresos.generarEsperados())

        val marzo = ingresos.observarDelMes(YearMonth.of(2026, 3)).first()
        assertTrue(marzo.all { it.estado == EstadoIngreso.ESPERADO && it.tipo == TipoIngreso.RECURRENTE })

        // Pausa: se borran solo las proyecciones futuras; al reactivar no se genera lo del período en pausa
        reloj.fecha = LocalDate.of(2026, 3, 20)
        ingresos.cambiarEstadoRecurrente(plantilla, EstadoPlantilla.PAUSADO)
        assertEquals(1, ingresos.observarDelMes(YearMonth.of(2026, 3)).first().size)
        reloj.fecha = LocalDate.of(2026, 4, 20)
        ingresos.cambiarEstadoRecurrente(plantilla, EstadoPlantilla.ACTIVO)
        assertEquals(listOf(LocalDate.of(2026, 4, 30)), ingresos.observarDelMes(YearMonth.of(2026, 4)).first().map { it.fechaRecepcion })
    }

    @Test fun `confirmar recibido y eliminar un generado lo marca como no recibido`() = runBlocking<Unit> {
        categorias.sembrarSiVacio()
        val cat = categoria(TipoCategoria.INGRESO)
        ingresos.guardarRecurrente(
            BorradorIngresoRecurrente(
                descripcion = "Sueldo", categoriaId = cat, origen = null, monto = Dinero(4_500_000),
                recurrencia = Recurrencia(Frecuencia.MENSUAL, 5, null, null, LocalDate.of(2026, 3, 1)), observaciones = null,
            ),
        )
        val marzo = ingresos.observarDelMes(YearMonth.of(2026, 3)).first().single()
        ingresos.confirmarRecibido(marzo.id, Dinero(4_600_000), LocalDate.of(2026, 3, 6))
        assertEquals(4_600_000L, db.ingresoDao().observarRecibidosEntre(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)).first())

        val abril = ingresos.observarDelMes(YearMonth.of(2026, 4)).first().single()
        ingresos.eliminar(abril.id)
        assertEquals(EstadoIngreso.OMITIDO, ingresos.obtener(abril.id)!!.estado)
        assertEquals(0, ingresos.generarEsperados())

        // Un ingreso recibido con fecha futura queda recibido hoy
        val hoy = LocalDate.of(2026, 3, 10)
        val bono = ingresos.guardar(BorradorIngreso(0, "Bono", cat, null, Dinero(100), LocalDate.of(2026, 3, 20), TipoIngreso.EXTRAORDINARIO, EstadoIngreso.RECIBIDO, null))
        assertEquals(hoy, ingresos.obtener(bono)!!.fechaRecepcion)

        // Confirmar (✓) un esperado futuro lo pasa a recibido con fecha de hoy; deshacer lo deja como estaba
        val futuro = LocalDate.of(2026, 3, 25)
        val extra = ingresos.guardar(BorradorIngreso(0, "Extra", cat, null, Dinero(500), futuro, TipoIngreso.EXTRAORDINARIO, EstadoIngreso.ESPERADO, null))
        ingresos.confirmarRecibido(extra, Dinero(500), futuro)
        ingresos.obtener(extra)!!.let { assertEquals(EstadoIngreso.RECIBIDO, it.estado); assertEquals(hoy, it.fechaRecepcion) }
        ingresos.restaurar(extra, EstadoIngreso.ESPERADO, Dinero(500), futuro)
        ingresos.obtener(extra)!!.let { assertEquals(EstadoIngreso.ESPERADO, it.estado); assertEquals(futuro, it.fechaRecepcion) }
    }
}
