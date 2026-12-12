package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.nombreLargo

enum class Clasificacion(val etiqueta: String) {
    SALUDABLE("Finanzas saludables"),
    ESTABLE("Finanzas estables"),
    NECESITA_MEJORAR("Necesita mejorar"),
    DELICADA("Situación financiera delicada"),
}

/** Un componente del índice: cuántos puntos obtuvo de su máximo y por qué. */
data class IndicadorEvaluado(
    val nombre: String,
    /** Valor mostrado, p. ej. "46 %" o "RD$ 3,500.00". */
    val valor: String,
    val puntos: Int,
    val maximo: Int,
    /** Regla con la que se puntuó (umbral). */
    val criterio: String,
)

data class Evaluacion(
    /** 0–100; null si no hay datos suficientes. */
    val indice: Int?,
    val clasificacion: Clasificacion?,
    val indicadores: List<IndicadorEvaluado>,
    val limitaciones: List<String>,
) {
    val tieneDatos: Boolean get() = indice != null
}

/**
 * Índice ORIENTATIVO 0–100 (no es una evaluación profesional ni una puntuación universal).
 *
 * Componentes (máx.):
 * - Ingresos comprometidos (30): ≤ 50 % → 30; ≥ 100 % → 0; lineal entre ambos.
 * - Capacidad de ahorro estimada (25): ≥ 20 % → 25; ≤ 0 % → 0; lineal.
 * - Pagos vencidos (20): sin vencidos → 20; saldo vencido ≥ 25 % de los ingresos → 0; lineal.
 * - Carga de préstamos (15): cuotas ≤ 15 % de los ingresos → 15; ≥ 40 % → 0; lineal. Sin préstamos → 15.
 * - Tendencia de gastos (10): variación ≤ 0 % vs. promedio de 3 meses → 10; ≥ 30 % → 0; lineal.
 *   Sin historial se excluye y el índice se reescala sobre los puntos posibles.
 *
 * Índice = puntos obtenidos ÷ puntos posibles × 100.
 * Clasificación: ≥ 75 saludables · 55–74 estables · 35–54 necesita mejorar · < 35 delicada.
 * Sin ingresos registrados (recibidos o esperados) en el mes no se calcula.
 */
object EvaluadorFinanciero {

    fun evaluar(a: AnalisisFinanciero): Evaluacion {
        val limitaciones = mutableListOf<String>()
        val m = a.metricas
        if (a.ingresos.totalPrevisto.esCero) {
            limitaciones += "No hay ingresos registrados (recibidos ni esperados) en ${a.mes.nombreLargo()}: sin ellos no se pueden calcular proporciones."
            return Evaluacion(null, null, emptyList(), limitaciones + limitacionesComunes(a))
        }

        val indicadores = mutableListOf<IndicadorEvaluado>()

        val comprometido = m.porcentajeComprometido ?: 0
        indicadores += IndicadorEvaluado(
            "Ingresos comprometidos", "$comprometido %",
            escalaDescendente(comprometido, bueno = 50, malo = 100, maximo = 30), 30,
            "≤ 50 % suma 30 puntos; ≥ 100 % suma 0",
        )

        val ahorro = m.tasaAhorroEstimada ?: 0
        indicadores += IndicadorEvaluado(
            "Capacidad de ahorro estimada", "$ahorro %",
            escalaAscendente(ahorro, malo = 0, bueno = 20, maximo = 25), 25,
            "≥ 20 % de los ingresos suma 25 puntos; ≤ 0 % suma 0 (proyección)",
        )

        val vencido = a.compromisos.resumen.totalVencido
        val pctVencido = m.porcentajeVencido ?: 0
        indicadores += IndicadorEvaluado(
            "Pagos vencidos", "${a.compromisos.resumen.cantidadVencidos} (${vencido.formatear()})",
            if (vencido.esCero) 20 else escalaDescendente(pctVencido, bueno = 0, malo = 25, maximo = 20), 20,
            "Sin vencidos suma 20; saldo vencido ≥ 25 % de los ingresos suma 0",
        )

        val carga = m.cargaDeuda ?: 0
        indicadores += IndicadorEvaluado(
            "Carga de préstamos", "$carga %",
            escalaDescendente(carga, bueno = 15, malo = 40, maximo = 15), 15,
            "Cuotas ≤ 15 % de los ingresos suma 15; ≥ 40 % suma 0",
        )

        val variacion = a.gastos.variacion
        if (variacion != null) {
            indicadores += IndicadorEvaluado(
                "Tendencia de gastos", "${if (variacion > 0) "+" else ""}$variacion %",
                escalaDescendente(variacion, bueno = 0, malo = 30, maximo = 10), 10,
                "Igual o menor que el promedio de 3 meses suma 10; ≥ 30 % más suma 0",
            )
        } else {
            limitaciones += "No hay historial de gastos de meses anteriores: la tendencia no se evaluó."
        }

        val obtenidos = indicadores.sumOf { it.puntos }
        val posibles = indicadores.sumOf { it.maximo }
        val indice = (obtenidos * 100 + posibles / 2) / posibles
        if (a.ingresos.recibidos.esCero) {
            limitaciones += "Los ingresos de este mes aún son esperados, no recibidos: el índice es una proyección."
        }
        return Evaluacion(indice, clasificar(indice), indicadores, limitaciones + limitacionesComunes(a))
    }

    fun clasificar(indice: Int): Clasificacion = when {
        indice >= 75 -> Clasificacion.SALUDABLE
        indice >= 55 -> Clasificacion.ESTABLE
        indice >= 35 -> Clasificacion.NECESITA_MEJORAR
        else -> Clasificacion.DELICADA
    }

    private fun limitacionesComunes(a: AnalisisFinanciero): List<String> = buildList {
        if (a.prestamos.sinMontoInicial > 0) {
            add("${a.prestamos.sinMontoInicial} préstamo(s) sin monto inicial: su saldo pendiente no se conoce.")
        }
        add("Solo se analiza lo registrado en LControl; ahorros, cuentas o deudas no registrados no se consideran.")
    }

    /** Menor es mejor: ≤ bueno → máximo; ≥ malo → 0. */
    internal fun escalaDescendente(valor: Int, bueno: Int, malo: Int, maximo: Int): Int = when {
        valor <= bueno -> maximo
        valor >= malo -> 0
        else -> ((malo - valor) * maximo * 2 + (malo - bueno)) / ((malo - bueno) * 2)
    }

    /** Mayor es mejor: ≥ bueno → máximo; ≤ malo → 0. */
    internal fun escalaAscendente(valor: Int, malo: Int, bueno: Int, maximo: Int): Int = when {
        valor >= bueno -> maximo
        valor <= malo -> 0
        else -> ((valor - malo) * maximo * 2 + (bueno - malo)) / ((bueno - malo) * 2)
    }
}
