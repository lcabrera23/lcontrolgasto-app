package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.Dinero

/**
 * Un préstamo es una deuda global; lo que entra en el dashboard son solo sus cuotas (compromisos),
 * así la deuda nunca se cuenta dos veces.
 */
object CalculadoraPrestamo {

    data class Situacion(
        val montoInicial: Dinero?,
        val abonado: Dinero,
        /** null si el préstamo no tiene monto inicial definido. */
        val saldo: Dinero?,
        /** 0..1, null si no hay monto inicial. */
        val progreso: Float?,
        val saldado: Boolean,
    )

    fun situacion(montoInicial: Dinero?, abonado: Dinero): Situacion {
        if (montoInicial == null || !montoInicial.esPositivo) {
            return Situacion(null, abonado, null, null, saldado = false)
        }
        val saldo = (montoInicial - abonado).noNegativo()
        // Progreso solo para la barra visual: el cálculo exacto se hace en centavos.
        val progreso = (abonado.minimo(montoInicial).centavos.toDouble() / montoInicial.centavos).toFloat()
        return Situacion(montoInicial, abonado, saldo, progreso, saldado = saldo.esCero)
    }

    /**
     * Montos de las próximas [cantidad] cuotas.
     * [yaProgramado] = suma de montos de cuotas/abonos ya creados para el préstamo (pagados o no).
     * La última cuota se recorta para no exceder el monto inicial; si ya está todo programado, no genera más.
     */
    fun montosCuotas(cuota: Dinero, montoInicial: Dinero?, yaProgramado: Dinero, cantidad: Int): List<Dinero> {
        require(cuota.esPositivo) { "La cuota debe ser mayor que cero" }
        if (montoInicial == null || !montoInicial.esPositivo) return List(cantidad) { cuota }
        val resultado = mutableListOf<Dinero>()
        var restante = (montoInicial - yaProgramado).noNegativo()
        repeat(cantidad) {
            if (restante.esCero) return resultado
            val monto = cuota.minimo(restante)
            resultado += monto
            restante -= monto
        }
        return resultado
    }
}
