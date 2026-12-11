package com.lcontrol.finanzas.core.fecha

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

val LOCALE_DO: Locale = Locale.forLanguageTag("es-DO")

/** Fuente de "hoy" inyectable para que los cálculos sean deterministas en pruebas. */
interface Reloj {
    fun hoy(): LocalDate
    fun ahora(): Instant
}

class RelojSistema @Inject constructor() : Reloj {
    override fun hoy(): LocalDate = LocalDate.now(ZoneId.systemDefault())
    override fun ahora(): Instant = Instant.now()
}

/** Primer y último día del mes. */
val YearMonth.primerDia: LocalDate get() = atDay(1)
val YearMonth.ultimoDia: LocalDate get() = atEndOfMonth()

/** Día del mes recortado a la longitud real (31 -> 30/29/28; considera bisiestos). */
fun YearMonth.diaAjustado(dia: Int): LocalDate = atDay(dia.coerceIn(1, lengthOfMonth()))

/** "diciembre 2026" */
fun YearMonth.nombreLargo(): String =
    "${month.getDisplayName(TextStyle.FULL_STANDALONE, LOCALE_DO).lowercase(LOCALE_DO)} $year"

private val FORMATO_CORTO = DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE_DO)

/** "05/03/2026" */
fun LocalDate.formatoCorto(): String = format(FORMATO_CORTO)

fun LocalDate.enMes(mes: YearMonth): Boolean = YearMonth.from(this) == mes
