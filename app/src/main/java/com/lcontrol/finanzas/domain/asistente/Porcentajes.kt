package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero

/** Porcentajes enteros redondeados, calculados en centavos (sin Float/Double sobre importes). */
object Porcentajes {

    /** parte ÷ total × 100 redondeado al entero más cercano; null si el total no es positivo. */
    fun de(parte: Dinero, total: Dinero): Int? {
        if (!total.esPositivo) return null
        return dividirRedondeado(Math.multiplyExact(parte.centavos, 100L), total.centavos).toInt()
    }

    /** (actual − base) ÷ base × 100; null si la base no es positiva. */
    fun variacion(actual: Dinero, base: Dinero): Int? = de(actual - base, base)

    /** Promedio de una lista de importes (redondeado al centavo). */
    fun promedio(valores: List<Dinero>): Dinero? {
        if (valores.isEmpty()) return null
        val suma = valores.fold(0L) { acc, d -> Math.addExact(acc, d.centavos) }
        return Dinero(dividirRedondeado(suma, valores.size.toLong()))
    }

    /** Porcentaje [p] de un importe, redondeado al centavo. */
    fun aplicar(importe: Dinero, p: Int): Dinero = Dinero(dividirRedondeado(Math.multiplyExact(importe.centavos, p.toLong()), 100L))

    /** División entera redondeando la mitad lejos de cero. */
    private fun dividirRedondeado(a: Long, b: Long): Long {
        val q = a / b
        val r = a % b
        return if (Math.abs(r) * 2 >= Math.abs(b)) q + (if ((a < 0) xor (b < 0)) -1 else 1) else q
    }
}
