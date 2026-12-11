package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.backup.RespaldoRepositorioImpl
import com.lcontrol.finanzas.data.repository.BeneficiarioRepositorioImpl
import com.lcontrol.finanzas.data.repository.CategoriaRepositorioImpl
import com.lcontrol.finanzas.data.repository.PagoRepositorioImpl
import com.lcontrol.finanzas.data.repository.PrestamoRepositorioImpl
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.BorradorPrestamo
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.TipoCategoria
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate

/** Etapa 14: respaldo cifrado (ida y vuelta, contraseña, manipulación) y CSV. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RespaldoTest {

    private class RelojFijo(val fecha: LocalDate) : Reloj {
        override fun hoy() = fecha
        override fun ahora(): Instant = Instant.parse("${fecha}T12:00:00Z")
    }

    private val reloj = RelojFijo(LocalDate.of(2026, 3, 10))
    private lateinit var db: LControlDatabase
    private lateinit var respaldo: RespaldoRepositorioImpl
    private lateinit var beneficiarios: BeneficiarioRepositorioImpl

    @Before fun crear() = runBlocking<Unit> {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LControlDatabase::class.java).build()
        val categorias = CategoriaRepositorioImpl(db.categoriaDao(), reloj)
        categorias.sembrarSiVacio()
        val cat = categorias.observar(TipoCategoria.GASTO).first().first { it.nombre == "Préstamos" }.id
        beneficiarios = BeneficiarioRepositorioImpl(db.beneficiarioDao(), reloj)
        val luis = beneficiarios.guardar(0, "Luis, \"el primo\"", null, null, true)
        val prestamos = PrestamoRepositorioImpl(db, db.prestamoDao(), db.compromisoDao(), db.pagoDao(), db.categoriaDao(), db.beneficiarioDao(), reloj)
        val id = prestamos.guardar(
            BorradorPrestamo(
                descripcion = "Préstamo", beneficiarioId = luis, categoriaId = cat, montoInicial = Dinero(10_000_00),
                fechaPrestamo = LocalDate.of(2026, 3, 1), cuota = Dinero(3_000_00),
                recurrencia = Recurrencia(Frecuencia.MENSUAL, 10, fechaInicio = LocalDate.of(2026, 3, 10)), observaciones = null,
            ),
        )
        val cuota = prestamos.observarCuotas(id).first().first()
        PagoRepositorioImpl(db, db.compromisoDao(), db.pagoDao(), reloj)
            .guardar(BorradorPago(0, cuota.id, Dinero(1_000_00), reloj.hoy(), MetodoPago.TRANSFERENCIA, "=1+1"))
        respaldo = RespaldoRepositorioImpl(db, db.respaldoDao(), reloj, iteraciones = 10_000)
    }

    @After fun cerrar() = db.close()

    private suspend fun foto() = with(db.respaldoDao()) {
        listOf(categorias(), beneficiarios(), ingresos(), gastosRecurrentes(), prestamos(), compromisos(), pagos())
    }

    private suspend fun exportar(clave: String = "clave-segura") =
        ByteArrayOutputStream().also { respaldo.exportar(it, clave.toCharArray()) }.toByteArray()

    @Test fun `ida y vuelta restaura exactamente los mismos datos`() = runBlocking<Unit> {
        val antes = foto()
        val archivo = exportar()
        beneficiarios.guardar(0, "Nuevo después del respaldo", null, null, true)

        val leido = respaldo.leer(ByteArrayInputStream(archivo), "clave-segura".toCharArray())
        assertEquals(1, leido.resumen.prestamos)
        assertEquals(1, leido.resumen.pagos)
        assertEquals(2, leido.resumen.gastos)
        respaldo.restaurar(leido)
        assertEquals(antes, foto())
    }

    @Test fun `contraseña incorrecta o archivo alterado no restauran nada`() = runBlocking<Unit> {
        val archivo = exportar()
        try {
            respaldo.leer(ByteArrayInputStream(archivo), "otra".toCharArray()); fail()
        } catch (e: ErrorNegocio) {
            assertEquals("Contraseña incorrecta o archivo dañado", e.message)
        }
        val alterado = archivo.copyOf().also { it[it.size - 20] = (it[it.size - 20] + 1).toByte() }
        try {
            respaldo.leer(ByteArrayInputStream(alterado), "clave-segura".toCharArray()); fail()
        } catch (e: ErrorNegocio) {
            assertEquals("Contraseña incorrecta o archivo dañado", e.message)
        }
        try {
            respaldo.leer(ByteArrayInputStream("hola".toByteArray()), "x".toCharArray()); fail()
        } catch (e: ErrorNegocio) {
            assertTrue(e.message!!.contains("no es un respaldo"))
        }
    }

    @Test fun `el archivo no contiene texto legible`() = runBlocking<Unit> {
        val texto = exportar().decodeToString()
        assertTrue(!texto.contains("Luis") && !texto.contains("Préstamo"))
    }

    @Test fun `csv con BOM, comillas y sin fórmulas`() = runBlocking<Unit> {
        val salida = ByteArrayOutputStream()
        val filas = respaldo.exportarCsv(salida)
        val texto = salida.toByteArray().decodeToString()
        assertEquals(3, filas) // 2 cuotas + 1 pago
        assertTrue(texto.startsWith("﻿Tipo,Fecha,Vencimiento"))
        assertTrue(texto.contains("\"Luis, \"\"el primo\"\"\""))
        assertTrue(texto.contains("Gasto,2026-03-10,2026-03-10,Préstamo,Préstamos,"))
        assertTrue(texto.contains(",3000.00,1000.00,2000.00,"))
        assertTrue(texto.contains(",Transferencia,'=1+1"))
    }
}
