package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.CalculadoraPrestamo
import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.Frecuencia
import java.time.LocalDate
import java.time.YearMonth

/** Monto de una categoría en el mes, comparado con el promedio de los 3 meses previos. */
data class MontoCategoria(
    val categoria: String,
    val monto: Dinero,
    /** Promedio mensual de los 3 meses anteriores (null si no hay historial). */
    val promedioPrevio: Dinero?,
    /** % del total del mes (0–100). */
    val porcentajeDelTotal: Int,
) {
    /** Variación % contra el promedio previo; null sin historial. */
    val variacion: Int? get() = promedioPrevio?.let { Porcentajes.variacion(monto, it) }
}

data class MontoMes(val mes: YearMonth, val monto: Dinero)

data class CompromisoResumido(
    val id: Long,
    val descripcion: String,
    val categoria: String,
    val monto: Dinero,
    val saldo: Dinero,
    val vencimiento: LocalDate,
    val estado: EstadoCompromiso,
    val esCuotaPrestamo: Boolean,
)

data class AnalisisIngresos(
    val recibidos: Dinero,
    val esperados: Dinero,
    val omitidos: Dinero,
    val recurrentesRecibidos: Dinero,
    val extraordinariosRecibidos: Dinero,
    val porCategoria: List<MontoCategoria>,
    /** Ingresos recibidos por mes, del más antiguo al mes analizado. */
    val serie: List<MontoMes>,
    /** Recibidos del mes vs promedio de los 3 meses previos. */
    val variacion: Int?,
    /** Categoría con mayor peso en (recibidos + esperados) del mes y su %. */
    val fuentePrincipal: String?,
    val dependenciaFuentePrincipal: Int?,
    /** Coeficiente de variación (%) de los meses previos con ingresos; null si hay menos de 3 meses. */
    val coeficienteVariacion: Int?,
) {
    /** Ingresos con los que se cuenta este mes: recibidos + esperados (los esperados son proyección). */
    val totalPrevisto: Dinero get() = recibidos + esperados
}

data class AnalisisGastos(
    /** Monto de los compromisos que vencen en el mes. */
    val totalMes: Dinero,
    val fijos: Dinero,
    val variables: Dinero,
    val eventuales: Dinero,
    val cuotasPrestamos: Dinero,
    val porCategoria: List<MontoCategoria>,
    val mayores: List<CompromisoResumido>,
    val serie: List<MontoMes>,
    val promedioPrevio: Dinero?,
    val variacion: Int?,
    /** Categorías cuyo gasto del mes supera en más de 20 % su promedio previo. */
    val categoriasEnAumento: List<MontoCategoria>,
)

data class AnalisisCompromisos(
    val resumen: ResumenFinanciero,
    /** Compromisos con saldo que vencen entre hoy y hoy + 7 días. */
    val proximos: List<CompromisoResumido>,
    /** Compromisos vencidos con saldo (del mes y atrasados), del más antiguo al más reciente. */
    val vencidos: List<CompromisoResumido>,
)

data class PrestamoAnalizado(
    val id: Long,
    val descripcion: String,
    val cuota: Dinero,
    val frecuencia: Frecuencia,
    val situacion: CalculadoraPrestamo.Situacion,
    val proximoVencimiento: LocalDate?,
    /** Cuotas del préstamo que vencen en el mes. */
    val cuotasDelMes: Dinero,
)

data class AnalisisPrestamos(
    val activos: List<PrestamoAnalizado>,
    /** Suma de saldos conocidos (solo préstamos con monto inicial). */
    val saldoConocido: Dinero,
    val abonadoTotal: Dinero,
    val cuotasDelMes: Dinero,
    val sinMontoInicial: Int,
)

data class Metricas(
    /** Compromisos del mes ÷ (ingresos recibidos + esperados) del mes. */
    val porcentajeComprometido: Int?,
    /** Compromisos del mes ÷ ingresos recibidos. */
    val porcentajeGastoIngreso: Int?,
    /** PROYECCIÓN: (recibidos + esperados) − compromisos del mes. */
    val margenEstimado: Dinero,
    /** PROYECCIÓN: margen ÷ (recibidos + esperados). */
    val tasaAhorroEstimada: Int?,
    /** Cuotas de préstamos del mes ÷ (recibidos + esperados). */
    val cargaDeuda: Int?,
    /** Saldo vencido ÷ (recibidos + esperados). */
    val porcentajeVencido: Int?,
)

data class AnalisisFinanciero(
    val mes: YearMonth,
    val hoy: LocalDate,
    val ingresos: AnalisisIngresos,
    val gastos: AnalisisGastos,
    val compromisos: AnalisisCompromisos,
    val prestamos: AnalisisPrestamos,
    val metricas: Metricas,
) {
    /** No hay nada registrado en el mes: no se puede evaluar. */
    val sinMovimientos: Boolean
        get() = ingresos.totalPrevisto.esCero && gastos.totalMes.esCero && compromisos.vencidos.isEmpty()

    /** Todas las cifras que el análisis conoce, para verificar respuestas redactadas por la IA. */
    fun montosConocidos(): Set<Long> = buildSet {
        fun a(d: Dinero?) { if (d != null) add(d.centavos) }
        with(ingresos) {
            listOf(recibidos, esperados, omitidos, recurrentesRecibidos, extraordinariosRecibidos, totalPrevisto).forEach(::a)
            porCategoria.forEach { a(it.monto); a(it.promedioPrevio) }
            serie.forEach { a(it.monto) }
        }
        with(gastos) {
            listOf(totalMes, fijos, variables, eventuales, cuotasPrestamos).forEach(::a)
            a(promedioPrevio)
            porCategoria.forEach { a(it.monto); a(it.promedioPrevio) }
            mayores.forEach { a(it.monto); a(it.saldo) }
            serie.forEach { a(it.monto) }
        }
        with(compromisos.resumen) {
            listOf(
                ingresosMes, gastosMes, gastosFijos, totalPagado, abonadoPeriodo, totalPendiente, totalParcial,
                totalVencido, pagosRealizados, balanceReal, compromisosPendientes, balanceDespuesCompromisos,
                disponibleAcumulado,
            ).forEach(::a)
        }
        (compromisos.proximos + compromisos.vencidos).forEach { a(it.monto); a(it.saldo) }
        with(prestamos) {
            listOf(saldoConocido, abonadoTotal, cuotasDelMes).forEach(::a)
            activos.forEach { a(it.cuota); a(it.cuotasDelMes); a(it.situacion.montoInicial); a(it.situacion.saldo); a(it.situacion.abonado) }
        }
        a(metricas.margenEstimado)
    }
}
