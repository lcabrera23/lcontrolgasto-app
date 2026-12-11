package com.lcontrol.finanzas.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.database.entities.ClaveGeneracion
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Prueba el esquema real (sin SQLCipher) en una BD en memoria. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CompromisoDaoTest {

    private lateinit var db: LControlDatabase
    private var categoriaId = 0L

    @Before fun crear() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LControlDatabase::class.java).allowMainThreadQueries().build()
        categoriaId = db.categoriaDao().insertar(CategoriaEntity(nombre = "Servicios", tipo = TipoCategoria.GASTO, creadoEn = 0, actualizadoEn = 0))
    }

    @After fun cerrar() = db.close()

    private fun generado(fecha: LocalDate, monto: Long = 200_000) = CompromisoEntity(
        descripcion = "Internet",
        categoriaId = categoriaId,
        montoCentavos = monto,
        fechaRegistro = fecha,
        fechaVencimiento = fecha,
        origen = OrigenCompromiso.UNICO,
        tipoGasto = TipoGasto.FIJO,
        claveGeneracion = ClaveGeneracion.recurrente(99, fecha),
        creadoEn = 0,
        actualizadoEn = 0,
    )

    @Test fun `generar varias veces no duplica compromisos`() = runTest {
        val dao = db.compromisoDao()
        val fechas = listOf(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 2, 15))
        dao.insertarGenerados(fechas.map { generado(it) })
        dao.insertarGenerados(fechas.map { generado(it) })
        dao.insertarGenerados(listOf(generado(LocalDate.of(2026, 3, 15))))
        val todos = dao.observarEntre(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)).first()
        assertEquals(3, todos.size)
    }

    @Test fun `la vista suma los pagos y detecta atrasados`() = runTest {
        val dao = db.compromisoDao()
        val id = dao.insertar(generado(LocalDate.of(2026, 11, 20), monto = 500_000).copy(claveGeneracion = null))
        db.pagoDao().insertar(PagoEntity(compromisoId = id, fecha = LocalDate.of(2026, 11, 21), montoCentavos = 200_000, creadoEn = 0, actualizadoEn = 0))
        db.pagoDao().insertar(PagoEntity(compromisoId = id, fecha = LocalDate.of(2026, 11, 25), montoCentavos = 100_000, creadoEn = 0, actualizadoEn = 0))

        val detalle = dao.observarDetalle(id).first()!!
        assertEquals(300_000, detalle.pagadoCentavos)
        assertEquals(2, detalle.cantidadPagos)
        assertEquals("Servicios", detalle.categoriaNombre)

        val atrasados = dao.observarAtrasados(LocalDate.of(2026, 12, 1)).first()
        assertEquals(listOf(id), atrasados.map { it.id })
        assertEquals(300_000, db.pagoDao().observarTotalEntre(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)).first())
    }

    @Test fun `no se puede borrar una categoria en uso`() = runTest {
        db.compromisoDao().insertar(generado(LocalDate.of(2026, 1, 1)))
        assertTrue(db.categoriaDao().estaEnUso(categoriaId))
        try {
            db.categoriaDao().eliminar(categoriaId)
            fail("Debió fallar por la clave foránea")
        } catch (_: SQLiteConstraintException) {
        }
    }
}
