package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.dao.ReporteDao
import com.lcontrol.finanzas.database.dao.TotalGrupo
import com.lcontrol.finanzas.database.dao.TotalMes
import com.lcontrol.finanzas.domain.calculo.ArmadorReporte
import com.lcontrol.finanzas.domain.calculo.ReporteFinanciero
import com.lcontrol.finanzas.domain.repository.ReporteRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import javax.inject.Inject

class ReporteRepositorioImpl @Inject constructor(private val dao: ReporteDao) : ReporteRepositorio {

    override fun observar(desde: YearMonth, hasta: YearMonth): Flow<ReporteFinanciero> {
        val d = desde.primerDia
        val h = hasta.ultimoDia
        val inicioSerie = hasta.minusMonths(11)
        val grupos = combine(
            dao.gastosPorCategoria(d, h),
            dao.gastosPorBeneficiario(d, h),
            dao.ingresosPorCategoria(d, h),
        ) { cat, ben, ing -> Triple(cat, ben, ing) }
        val serie = combine(
            dao.ingresosPorMes(inicioSerie.primerDia, h),
            dao.gastosPorMes(inicioSerie.primerDia, h),
        ) { ing, gas -> ArmadorReporte.serie(inicioSerie, hasta, ing.porMes(), gas.porMes()) }

        return combine(grupos, serie) { (cat, ben, ing), puntos ->
            ReporteFinanciero(
                ingresos = Dinero(ing.sumOf { it.totalCentavos }),
                gastos = Dinero(cat.sumOf { it.totalCentavos }),
                pagado = Dinero(cat.sumOf { it.pagadoCentavos }),
                gastosPorCategoria = ArmadorReporte.grupos(cat.aDatos()),
                gastosPorBeneficiario = ArmadorReporte.grupos(ben.aDatos()),
                ingresosPorCategoria = ArmadorReporte.grupos(ing.aDatos()),
                serieMensual = puntos,
            )
        }
    }
}

private fun List<TotalGrupo>.aDatos() = map { Triple(it.nombre, it.icono, Dinero(it.totalCentavos) to Dinero(it.pagadoCentavos)) }

private fun List<TotalMes>.porMes() = associate { YearMonth.parse(it.mes) to Dinero(it.totalCentavos) }
