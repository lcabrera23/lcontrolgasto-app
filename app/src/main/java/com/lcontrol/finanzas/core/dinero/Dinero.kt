package com.lcontrol.finanzas.core.dinero

import java.math.BigDecimal

/**
 * Importe monetario exacto en centavos de peso dominicano (DOP).
 * Nunca se usa Float/Double: todas las operaciones son aritmética entera con control de desbordamiento.
 */
@JvmInline
value class Dinero(val centavos: Long) : Comparable<Dinero> {

    operator fun plus(otro: Dinero): Dinero = Dinero(Math.addExact(centavos, otro.centavos))
    operator fun minus(otro: Dinero): Dinero = Dinero(Math.subtractExact(centavos, otro.centavos))
    operator fun unaryMinus(): Dinero = Dinero(Math.negateExact(centavos))
    operator fun times(factor: Int): Dinero = Dinero(Math.multiplyExact(centavos, factor.toLong()))
    override fun compareTo(other: Dinero): Int = centavos.compareTo(other.centavos)

    val esCero: Boolean get() = centavos == 0L
    val esPositivo: Boolean get() = centavos > 0L
    val esNegativo: Boolean get() = centavos < 0L

    fun noNegativo(): Dinero = if (centavos < 0) CERO else this
    fun minimo(otro: Dinero): Dinero = if (this <= otro) this else otro

    /** Valor decimal exacto (solo para presentación o exportación, nunca para cálculos). */
    fun aBigDecimal(): BigDecimal = BigDecimal.valueOf(centavos, 2)

    override fun toString(): String = FormatoMoneda.formatear(this)

    companion object {
        val CERO = Dinero(0)

        /** Límite de validación: RD$ 999,999,999.99 */
        const val MAXIMO_CENTAVOS = 99_999_999_999L

        fun dePesos(pesos: Long): Dinero = Dinero(Math.multiplyExact(pesos, 100L))
    }
}

fun Iterable<Dinero>.sumar(): Dinero = fold(Dinero.CERO) { acc, d -> acc + d }

inline fun <T> Iterable<T>.sumarDinero(selector: (T) -> Dinero): Dinero =
    fold(Dinero.CERO) { acc, e -> acc + selector(e) }
