package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.repository.BeneficiarioRepositorioImpl
import com.lcontrol.finanzas.data.repository.CategoriaRepositorioImpl
import com.lcontrol.finanzas.data.repository.GastoRecurrenteRepositorioImpl
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.domain.model.TipoMonto
import com.lcontrol.finanzas.domain.usecase.ELEMENTOS_WEB
import com.lcontrol.finanzas.domain.usecase.ImportarCompromisosWebUseCase
import com.lcontrol.finanzas.domain.usecase.SeleccionWeb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ImportarWebTest {
    private val reloj = object : Reloj {
        override fun hoy() = LocalDate.of(2026, 12, 11)
        override fun ahora(): Instant = Instant.parse("2026-12-11T12:00:00Z")
    }
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LControlDatabase::class.java).build()

    @After fun cerrar() = db.close()

    @Test fun `crea gastos fijos con su categoría y beneficiario sin duplicar personas`() = runBlocking<Unit> {
        val beneficiarios = BeneficiarioRepositorioImpl(db.beneficiarioDao(), reloj)
        beneficiarios.guardar(0, "luis", null, null, true)
        val gastos = GastoRecurrenteRepositorioImpl(db, db.gastoRecurrenteDao(), db.compromisoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
        val usar = ImportarCompromisosWebUseCase(CategoriaRepositorioImpl(db.categoriaDao(), reloj), beneficiarios, gastos, reloj)

        fun el(n: String) = ELEMENTOS_WEB.first { it.nombre == n }
        usar(
            listOf(
                SeleccionWeb(el("Luz"), Dinero(3_500_00), 5, variable = true),
                SeleccionWeb(el("Luis"), Dinero(3_000_00), 15, variable = false),
                SeleccionWeb(el("Gym"), Dinero(1_200_00), 31, variable = false),
            ),
        )
        val creados = gastos.observar().first().associateBy { it.nombre }
        assertEquals("Luz", creados.getValue("Luz").categoria)
        assertEquals(TipoMonto.VARIABLE, creados.getValue("Luz").tipoMonto)
        assertEquals("Préstamos", creados.getValue("Luis").categoria)
        assertEquals("Gimnasio", creados.getValue("Gym").categoria)
        // "Luis" ya existía (en minúsculas): se reutiliza.
        assertEquals(1, beneficiarios.observar(true).first().size)
        // Desde hoy (11/12): Gym 31/12 y Luis 15/12 este mes; Luz recién el 05/01.
        val diciembre = db.compromisoDao().observarEntre(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).first().map { it.descripcion }.toSet()
        assertEquals(setOf("Luis", "Gym"), diciembre)
    }
}
