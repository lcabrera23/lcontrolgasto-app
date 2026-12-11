package com.lcontrol.finanzas.core.dinero

import java.math.BigDecimal

/**
 * Formato y lectura de importes en pesos dominicanos (RD$).
 * Se implementa sin NumberFormat para que el resultado sea idéntico en cualquier dispositivo/idioma.
 */
object FormatoMoneda {

    const val SIMBOLO = "RD$"

    /** 123456 centavos -> "RD$ 1,234.56"; negativos -> "-RD$ 1,234.56". */
    fun formatear(dinero: Dinero, conSimbolo: Boolean = true): String {
        val negativo = dinero.centavos < 0
        // Long.MIN_VALUE no puede negarse; queda fuera del rango válido de la app.
        val abs = if (negativo) -dinero.centavos else dinero.centavos
        val pesos = abs / 100
        val cent = abs % 100
        val cuerpo = "${agrupar(pesos)}.${cent.toString().padStart(2, '0')}"
        val texto = if (conSimbolo) "$SIMBOLO $cuerpo" else cuerpo
        return if (negativo) "-$texto" else texto
    }

    /** Texto para un campo de edición: "1234.50" (sin separador de miles). */
    fun aTextoEditable(dinero: Dinero): String = dinero.aBigDecimal().toPlainString()

    private fun agrupar(valor: Long): String {
        val s = valor.toString()
        val sb = StringBuilder()
        s.forEachIndexed { i, c ->
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(c)
        }
        return sb.toString()
    }

    private val PATRON = Regex("""^\d+(\.\d{1,2})?$""")

    /**
     * Interpreta lo que escribe el usuario: "1,234.5", "RD$ 2000", "150.75".
     * Devuelve null si no es un importe válido no negativo con máximo 2 decimales y dentro del límite.
     */
    fun leer(texto: String): Dinero? {
        val limpio = texto.trim()
            .removePrefix(SIMBOLO)
            .replace(",", "")
            .replace(" ", "")
            .let { if (it.endsWith(".")) it.dropLast(1) else it }
        if (limpio.isEmpty() || !PATRON.matches(limpio)) return null
        val centavos = try {
            BigDecimal(limpio).movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            return null
        }
        if (centavos > Dinero.MAXIMO_CENTAVOS) return null
        return Dinero(centavos)
    }
}

fun Dinero.formatear(conSimbolo: Boolean = true): String = FormatoMoneda.formatear(this, conSimbolo)
