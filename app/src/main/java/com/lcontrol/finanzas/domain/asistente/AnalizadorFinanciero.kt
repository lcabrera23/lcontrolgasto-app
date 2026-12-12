package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.sumarDinero
import com.lcontrol.finanzas.core.fecha.enMes
import com.lcontrol.finanzas.domain.calculo.CalculadoraEstado
import com.lcontrol.finanzas.domain.calculo.CalculadoraPrestamo
import com.lcontrol.finanzas.domain.calculo.CalculadoraResumen
import com.lcontrol.finanzas.domain.calculo.CompromisoParaResumen
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoIngreso
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Cálculos financieros deterministas de LControl AI (docs/LCONTROL_AI.md).
 * Función pura: las cifras nunca las calcula el modelo de lenguaje, solo las redacta.
 */
object AnalizadorFinanciero {

    /** Meses previos usados como referencia para variaciones. */
    const val MESES_PROMEDIO = 3

    /** Umbral de aumento de una categoría frente a su promedio. */
    const val UMBRAL_AUMENTO = 20

    private const val MAXIMO_MAYORES = 10
    private const val DIAS_PROXIMOS = 7L

    fun analizar(datos: DatosFinancieros): AnalisisFinanciero {
        val mes = datos.mes
        val hoy = datos.hoy
        val previos = (1..MESES_PROMEDIO).map { mes.minusMonths(it.toLong()) }
        val serieMeses = (6 downTo 0).map { mes.minusMonths(it.toLong()) }

        val compromisosMes = datos.compromisos.filter { it.vencimiento.enMes(mes) }
        val ingresosMes = datos.ingresos.filter { it.fecha.enMes(mes) }

        val ingresos = analizarIngresos(datos, ingresosMes, previos, serieMeses)
        val gastos = analizarGastos(datos, compromisosMes, previos, serieMeses)
        val compromisos = analizarCompromisos(datos, compromisosMes, ingresos)
        val prestamos = analizarPrestamos(datos, compromisosMes)

        val previsto = ingresos.totalPrevisto
        val margen = previsto - gastos.totalMes
        val metricas = Metricas(
            porcentajeComprometido = Porcentajes.de(gastos.totalMes, previsto),
            porcentajeGastoIngreso = Porcentajes.de(gastos.totalMes, ingresos.recibidos),
            margenEstimado = margen,
            tasaAhorroEstimada = Porcentajes.de(margen, previsto),
            cargaDeuda = Porcentajes.de(prestamos.cuotasDelMes, previsto),
            porcentajeVencido = Porcentajes.de(compromisos.resumen.totalVencido, previsto),
        )
        return AnalisisFinanciero(mes, hoy, ingresos, gastos, compromisos, prestamos, metricas)
    }

    private fun analizarIngresos(
        datos: DatosFinancieros,
        delMes: List<IngresoParaAnalisis>,
        previos: List<YearMonth>,
        serieMeses: List<YearMonth>,
    ): AnalisisIngresos {
        fun conEstado(e: EstadoIngreso) = delMes.filter { it.estado == e }
        val recibidos = conEstado(EstadoIngreso.RECIBIDO)
        val esperados = conEstado(EstadoIngreso.ESPERADO)
        val recibidosTodos = datos.ingresos.filter { it.estado == EstadoIngreso.RECIBIDO }

        fun recibidoEn(m: YearMonth) = recibidosTodos.filter { it.fecha.enMes(m) }.sumarDinero { it.monto }
        val serie = serieMeses.map { MontoMes(it, recibidoEn(it)) }

        val totalRecibido = recibidos.sumarDinero { it.monto }
        val previosConDatos = previos.map(::recibidoEn).filter { it.esPositivo }
        val promedioPrevio = Porcentajes.promedio(previosConDatos)

        // Peso por fuente sobre lo previsto del mes (recibidos + esperados).
        val previstos = recibidos + esperados
        val totalPrevisto = previstos.sumarDinero { it.monto }
        val porCategoria = categorias(previstos.map { it.categoria to it.monto }, totalPrevisto) { cat ->
            val v = previos.map { m -> recibidosTodos.filter { it.categoria == cat && it.fecha.enMes(m) }.sumarDinero { it.monto } }
            Porcentajes.promedio(v.filter { it.esPositivo })
        }
        val principal = porCategoria.firstOrNull()

        // Regularidad: meses previos completos (sin el mes analizado) con ingresos recibidos.
        val historial = serie.dropLast(1).map { it.monto }.filter { it.esPositivo }
        val cv = if (historial.size >= 3) coeficienteVariacion(historial) else null

        return AnalisisIngresos(
            recibidos = totalRecibido,
            esperados = esperados.sumarDinero { it.monto },
            omitidos = conEstado(EstadoIngreso.OMITIDO).sumarDinero { it.monto },
            recurrentesRecibidos = recibidos.filter { it.tipo == TipoIngreso.RECURRENTE }.sumarDinero { it.monto },
            extraordinariosRecibidos = recibidos.filter { it.tipo == TipoIngreso.EXTRAORDINARIO }.sumarDinero { it.monto },
            porCategoria = porCategoria,
            serie = serie,
            variacion = promedioPrevio?.let { Porcentajes.variacion(totalRecibido, it) },
            fuentePrincipal = principal?.categoria,
            dependenciaFuentePrincipal = principal?.porcentajeDelTotal,
            coeficienteVariacion = cv,
        )
    }

    private fun analizarGastos(
        datos: DatosFinancieros,
        delMes: List<CompromisoParaAnalisis>,
        previos: List<YearMonth>,
        serieMeses: List<YearMonth>,
    ): AnalisisGastos {
        fun totalEn(m: YearMonth) = datos.compromisos.filter { it.vencimiento.enMes(m) }.sumarDinero { it.monto }
        val total = delMes.sumarDinero { it.monto }
        val previosConDatos = previos.map(::totalEn).filter { it.esPositivo }
        val promedioPrevio = Porcentajes.promedio(previosConDatos)

        val porCategoria = categorias(delMes.map { it.categoria to it.monto }, total) { cat ->
            val v = previos.map { m -> datos.compromisos.filter { it.categoria == cat && it.vencimiento.enMes(m) }.sumarDinero { it.monto } }
            // Para la categoría se promedian los 3 meses (también los que tuvieron 0) solo si hubo historial.
            if (previosConDatos.isEmpty()) null else Porcentajes.promedio(v)
        }

        return AnalisisGastos(
            totalMes = total,
            fijos = delMes.filter { it.tipoGasto == TipoGasto.FIJO }.sumarDinero { it.monto },
            variables = delMes.filter { it.tipoGasto == TipoGasto.VARIABLE }.sumarDinero { it.monto },
            eventuales = delMes.filter { it.tipoGasto == TipoGasto.EVENTUAL }.sumarDinero { it.monto },
            cuotasPrestamos = delMes.filter { it.esDePrestamo }.sumarDinero { it.monto },
            porCategoria = porCategoria,
            mayores = delMes.sortedByDescending { it.monto }.take(MAXIMO_MAYORES).map { resumir(it, datos) },
            serie = serieMeses.map { MontoMes(it, totalEn(it)) },
            promedioPrevio = promedioPrevio,
            variacion = promedioPrevio?.let { Porcentajes.variacion(total, it) },
            categoriasEnAumento = porCategoria.filter { (it.variacion ?: 0) > UMBRAL_AUMENTO && it.promedioPrevio?.esPositivo == true }
                .sortedByDescending { it.monto - (it.promedioPrevio ?: Dinero.CERO) },
        )
    }

    private fun analizarCompromisos(
        datos: DatosFinancieros,
        delMes: List<CompromisoParaAnalisis>,
        ingresos: AnalisisIngresos,
    ): AnalisisCompromisos {
        fun paraResumen(c: CompromisoParaAnalisis) =
            CompromisoParaResumen(c.monto, c.pagado, c.vencimiento, c.origen.esFijo)

        val resumen = CalculadoraResumen.calcular(
            compromisosDelPeriodo = delMes.map(::paraResumen),
            atrasados = datos.atrasados.map(::paraResumen),
            ingresosRecibidosPeriodo = ingresos.recibidos,
            pagosRealizadosPeriodo = datos.pagosRealizadosMes,
            ingresosRecibidosAcumulados = datos.ingresosRecibidosAcumulados,
            pagosRealizadosAcumulados = datos.pagosRealizadosAcumulados,
            hoy = datos.hoy,
        )
        val conSaldo = (delMes + datos.atrasados)
            .map { resumir(it, datos) }
            .filter { it.saldo.esPositivo }
        val limite = datos.hoy.plusDays(DIAS_PROXIMOS)
        return AnalisisCompromisos(
            resumen = resumen,
            proximos = conSaldo.filter { !it.vencimiento.isBefore(datos.hoy) && !it.vencimiento.isAfter(limite) }
                .sortedBy { it.vencimiento },
            vencidos = conSaldo.filter { it.estado == EstadoCompromiso.VENCIDO }.sortedBy { it.vencimiento },
        )
    }

    private fun analizarPrestamos(datos: DatosFinancieros, delMes: List<CompromisoParaAnalisis>): AnalisisPrestamos {
        val activos = datos.prestamos
            .filter { it.estado != EstadoPrestamo.SALDADO }
            .map { p ->
                PrestamoAnalizado(
                    id = p.id,
                    descripcion = p.descripcion,
                    cuota = p.cuota,
                    frecuencia = p.frecuencia,
                    situacion = CalculadoraPrestamo.situacion(p.montoInicial, p.abonado),
                    proximoVencimiento = p.proximoVencimiento,
                    cuotasDelMes = delMes.filter { it.prestamoId == p.id }.sumarDinero { it.monto },
                )
            }
        return AnalisisPrestamos(
            activos = activos,
            saldoConocido = activos.sumarDinero { it.situacion.saldo ?: Dinero.CERO },
            abonadoTotal = activos.sumarDinero { it.situacion.abonado },
            cuotasDelMes = delMes.filter { it.esDePrestamo }.sumarDinero { it.monto },
            sinMontoInicial = activos.count { it.situacion.montoInicial == null },
        )
    }

    private val CompromisoParaAnalisis.esDePrestamo: Boolean
        get() = origen == OrigenCompromiso.CUOTA_PRESTAMO || origen == OrigenCompromiso.ABONO_PRESTAMO

    private fun resumir(c: CompromisoParaAnalisis, datos: DatosFinancieros) = CompromisoResumido(
        id = c.id,
        descripcion = c.descripcion,
        categoria = c.categoria,
        monto = c.monto,
        saldo = CalculadoraEstado.saldo(c.monto, c.pagado),
        vencimiento = c.vencimiento,
        estado = CalculadoraEstado.estado(c.monto, c.pagado, c.vencimiento, datos.hoy),
        esCuotaPrestamo = c.esDePrestamo,
    )

    private inline fun categorias(
        montos: List<Pair<String, Dinero>>,
        total: Dinero,
        promedio: (String) -> Dinero?,
    ): List<MontoCategoria> =
        montos.groupBy({ it.first }, { it.second })
            .map { (cat, lista) ->
                val monto = lista.fold(Dinero.CERO) { a, d -> a + d }
                MontoCategoria(cat, monto, promedio(cat), Porcentajes.de(monto, total) ?: 0)
            }
            .sortedByDescending { it.monto }

    /** Desviación estándar ÷ media × 100 (orientativo: el Double solo se usa para esta razón, no para importes). */
    private fun coeficienteVariacion(valores: List<Dinero>): Int {
        val xs = valores.map { it.centavos.toDouble() }
        val media = xs.average()
        if (media <= 0.0) return 0
        val varianza = xs.sumOf { (it - media) * (it - media) } / xs.size
        return (sqrt(varianza) / media * 100).roundToInt()
    }
}
