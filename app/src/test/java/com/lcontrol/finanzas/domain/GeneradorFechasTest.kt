package com.lcontrol.finanzas.domain

import com.lcontrol.finanzas.domain.calculo.GeneradorFechas
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.Frecuencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GeneradorFechasTest {

    private fun d(s: String) = LocalDate.parse(s)

    @Test fun `mensual dia 31 se ajusta a fin de mes incluyendo bisiesto`() {
        val r = Recurrencia(Frecuencia.MENSUAL, dia1 = 31, fechaInicio = d("2028-01-01"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2028-01-01"), d("2028-04-30"))
        assertEquals(listOf(d("2028-01-31"), d("2028-02-29"), d("2028-03-31"), d("2028-04-30")), fechas)
    }

    @Test fun `mensual en anio no bisiesto febrero termina el 28`() {
        val r = Recurrencia(Frecuencia.MENSUAL, dia1 = 30, fechaInicio = d("2027-01-01"))
        assertEquals(listOf(d("2027-02-28")), GeneradorFechas.fechasEntre(r, d("2027-02-01"), d("2027-02-28")))
    }

    @Test fun `respeta fecha de inicio y fin`() {
        val r = Recurrencia(Frecuencia.MENSUAL, dia1 = 5, fechaInicio = d("2026-03-10"), fechaFin = d("2026-06-05"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2026-01-01"), d("2026-12-31"))
        assertEquals(listOf(d("2026-04-05"), d("2026-05-05"), d("2026-06-05")), fechas)
    }

    @Test fun `quincenal 15 y ultimo dia`() {
        val r = Recurrencia(Frecuencia.QUINCENAL, dia1 = 15, dia2 = null, fechaInicio = d("2026-01-01"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2026-02-01"), d("2026-03-31"))
        assertEquals(listOf(d("2026-02-15"), d("2026-02-28"), d("2026-03-15"), d("2026-03-31")), fechas)
    }

    @Test fun `quincenal sin duplicar cuando ambos dias caen en fin de mes`() {
        val r = Recurrencia(Frecuencia.QUINCENAL, dia1 = 30, dia2 = 31, fechaInicio = d("2026-01-01"))
        assertEquals(listOf(d("2026-02-28")), GeneradorFechas.fechasEntre(r, d("2026-02-01"), d("2026-02-28")))
    }

    @Test fun `semanal anclado a fecha de inicio`() {
        val r = Recurrencia(Frecuencia.SEMANAL, dia1 = 1, fechaInicio = d("2026-12-01"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2026-12-10"), d("2026-12-31"))
        assertEquals(listOf(d("2026-12-15"), d("2026-12-22"), d("2026-12-29")), fechas)
    }

    @Test fun `semanal cruza cambio de anio`() {
        val r = Recurrencia(Frecuencia.SEMANAL, dia1 = 1, fechaInicio = d("2026-12-28"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2026-12-28"), d("2027-01-11"))
        assertEquals(listOf(d("2026-12-28"), d("2027-01-04"), d("2027-01-11")), fechas)
    }

    @Test fun `anual 29 de febrero en anios no bisiestos pasa al 28`() {
        val r = Recurrencia(Frecuencia.ANUAL, dia1 = 29, mesAnual = 2, fechaInicio = d("2028-01-01"))
        val fechas = GeneradorFechas.fechasEntre(r, d("2028-01-01"), d("2030-12-31"))
        assertEquals(listOf(d("2028-02-29"), d("2029-02-28"), d("2030-02-28")), fechas)
    }

    @Test fun `rango vacio si termina antes de empezar`() {
        val r = Recurrencia(Frecuencia.MENSUAL, dia1 = 1, fechaInicio = d("2027-01-01"))
        assertTrue(GeneradorFechas.fechasEntre(r, d("2026-01-01"), d("2026-12-31")).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `fecha fin anterior a inicio es invalida`() {
        Recurrencia(Frecuencia.MENSUAL, dia1 = 1, fechaInicio = d("2026-05-01"), fechaFin = d("2026-04-01"))
    }
}
