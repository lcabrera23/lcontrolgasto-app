package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.repository.CategoriaRepositorioImpl
import com.lcontrol.finanzas.data.repository.GastoRecurrenteRepositorioImpl
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.views.CompromisoDetalleView
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorGastoRecurrente
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoMonto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/** Etapa 8: generación idempotente de compromisos y ediciones que no alteran la historia. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GastosRecurrentesTest {

    private class RelojFijo(var fecha: LocalDate) : Reloj {
        override fun hoy() = fecha
        override fun ahora(): Instant = Instant.parse("${fecha}T12:00:00Z")
    }

    private lateinit var db: LControlDatabase
    private val reloj = RelojFijo(LocalDate.of(2026, 3, 10))
    private lateinit var repo: GastoRecurrenteRepositorioImpl
    private var categoriaId = 0L

    @Before fun crear() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LControlDatabase::class.java).build()
        val categorias = CategoriaRepositorioImpl(db.categoriaDao(), reloj)
        categorias.sembrarSiVacio()
        categoriaId = categorias.observar(TipoCategoria.GASTO).first().first().id
        repo = GastoRecurrenteRepositorioImpl(db, db.gastoRecurrenteDao(), db.compromisoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
    }

    @After fun cerrar() = db.close()

    private fun d(m: Int, dia: Int) = LocalDate.of(2026, m, dia)

    private fun borrador(id: Long = 0, monto: Long = 2_000_00, dia: Int = 20, inicio: LocalDate = d(3, 1), tipo: TipoMonto = TipoMonto.FIJO) =
        BorradorGastoRecurrente(id, "Internet", categoriaId, null, Dinero(monto), tipo, Recurrencia(Frecuencia.MENSUAL, dia, fechaInicio = inicio), null)

    private suspend fun compromisos(): List<CompromisoDetalleView> =
        db.compromisoDao().observarEntre(d(1, 1), LocalDate.of(2030, 1, 1)).first()

    private suspend fun pagarCompleto(c: CompromisoDetalleView) {
        db.pagoDao().insertar(PagoEntity(compromisoId = c.id, fecha = reloj.hoy(), montoCentavos = c.montoCentavos, creadoEn = 0, actualizadoEn = 0))
    }

    @Test fun `genera hasta fin del mes siguiente sin duplicar y recorta el dia 31`() = runBlocking<Unit> {
        repo.guardar(borrador(dia = 31, inicio = d(1, 15)))
        assertEquals(listOf(d(1, 31), d(2, 28), d(3, 31), d(4, 30)), compromisos().map { it.fechaVencimiento })
        assertEquals(0, repo.generarCompromisos())
        assertEquals(0, repo.generarCompromisos())
        assertEquals(4, compromisos().size)
        compromisos().forEach {
            assertEquals(OrigenCompromiso.RECURRENTE, it.origen)
            assertEquals(TipoGasto.FIJO, it.tipoGasto)
        }
    }

    @Test fun `editar cambia solo lo futuro sin pagos y no deja huecos`() = runBlocking<Unit> {
        val id = repo.guardar(borrador(inicio = d(2, 1)))
        // Feb 20 (pasado), Mar 20, Abr 20. Se adelanta el pago de abril.
        pagarCompleto(compromisos().first { it.fechaVencimiento == d(4, 20) })

        repo.guardar(borrador(id = id, monto = 2_500_00, inicio = d(2, 1)))

        val porFecha = compromisos().associate { it.fechaVencimiento to it.montoCentavos }
        assertEquals(mapOf(d(2, 20) to 2_000_00L, d(3, 20) to 2_500_00L, d(4, 20) to 2_000_00L), porFecha)
    }

    @Test fun `pausar quita lo futuro sin pagos y reactivar no genera lo de la pausa`() = runBlocking<Unit> {
        val id = repo.guardar(borrador())
        pagarCompleto(compromisos().first { it.fechaVencimiento == d(4, 20) })

        repo.cambiarEstado(id, EstadoPlantilla.PAUSADO)
        assertEquals(listOf(d(4, 20)), compromisos().map { it.fechaVencimiento })

        reloj.fecha = d(5, 5)
        assertEquals(0, repo.generarCompromisos()) // en pausa no genera
        repo.cambiarEstado(id, EstadoPlantilla.ACTIVO)
        assertEquals(listOf(d(4, 20), d(5, 20), d(6, 20)), compromisos().map { it.fechaVencimiento })
    }

    @Test fun `finalizar deja de generar y conserva lo pagado`() = runBlocking<Unit> {
        val id = repo.guardar(borrador(tipo = TipoMonto.VARIABLE))
        assertEquals(TipoGasto.VARIABLE, compromisos().first().tipoGasto)
        pagarCompleto(compromisos().first { it.fechaVencimiento == d(3, 20) })

        repo.cambiarEstado(id, EstadoPlantilla.FINALIZADO)
        reloj.fecha = d(8, 1)
        repo.generarCompromisos()

        assertEquals(listOf(d(3, 20)), compromisos().map { it.fechaVencimiento })
        assertEquals(d(3, 10), repo.obtener(id)!!.recurrencia.fechaFin)
    }
}
