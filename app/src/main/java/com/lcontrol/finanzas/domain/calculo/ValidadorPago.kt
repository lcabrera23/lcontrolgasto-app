package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.Dinero
import java.time.LocalDate

sealed interface ResultadoValidacionPago {
    data object Valido : ResultadoValidacionPago
    data object MontoInvalido : ResultadoValidacionPago
    data object FechaFutura : ResultadoValidacionPago
    data object CompromisoSaldado : ResultadoValidacionPago

    /**
     * El pago supera el saldo. No se registra: la UI debe ofrecer explícitamente
     * ajustar el monto del compromiso (solo gastos variables) antes de reintentar.
     */
    data class ExcedeSaldo(val saldo: Dinero, val exceso: Dinero) : ResultadoValidacionPago
}

object ValidadorPago {

    fun validar(monto: Dinero, saldo: Dinero, fecha: LocalDate, hoy: LocalDate): ResultadoValidacionPago =
        when {
            !monto.esPositivo || monto.centavos > Dinero.MAXIMO_CENTAVOS -> ResultadoValidacionPago.MontoInvalido
            fecha.isAfter(hoy) -> ResultadoValidacionPago.FechaFutura
            saldo.esCero -> ResultadoValidacionPago.CompromisoSaldado
            monto > saldo -> ResultadoValidacionPago.ExcedeSaldo(saldo, monto - saldo)
            else -> ResultadoValidacionPago.Valido
        }
}
