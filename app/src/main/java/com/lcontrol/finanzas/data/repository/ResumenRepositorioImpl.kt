package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.IngresoDao
import com.lcontrol.finanzas.database.dao.PagoDao
import com.lcontrol.finanzas.database.views.CompromisoDetalleView
import com.lcontrol.finanzas.domain.calculo.CalculadoraEstado
import com.lcontrol.finanzas.domain.calculo.CalculadoraResumen
import com.lcontrol.finanzas.domain.calculo.CompromisoParaResumen
import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class ResumenRepositorioImpl @Inject constructor(
    private val compromisoDao: CompromisoDao,
    private val ingresoDao: IngresoDao,
    private val pagoDao: PagoDao,
    private val reloj: Reloj,
) : ResumenRepositorio {

    override fun observarResumen(mes: YearMonth): Flow<ResumenFinanciero> {
        val desde = mes.primerDia
        val hasta = mes.ultimoDia
        val compromisos = combine(
            compromisoDao.observarEntre(desde, hasta),
            compromisoDao.observarAtrasados(desde),
        ) { periodo, atrasados -> periodo to atrasados }
        val montos = combine(
            ingresoDao.observarRecibidosEntre(desde, hasta),
            pagoDao.observarTotalEntre(desde, hasta),
            ingresoDao.observarRecibidosHasta(hasta),
            pagoDao.observarTotalHasta(hasta),
        ) { ingPeriodo, pagPeriodo, ingAcum, pagAcum -> listOf(ingPeriodo, pagPeriodo, ingAcum, pagAcum) }

        return combine(compromisos, montos) { (periodo, atrasados), m ->
            CalculadoraResumen.calcular(
                compromisosDelPeriodo = periodo.map { it.paraResumen() },
                atrasados = atrasados.map { it.paraResumen() },
                ingresosRecibidosPeriodo = Dinero(m[0]),
                pagosRealizadosPeriodo = Dinero(m[1]),
                ingresosRecibidosAcumulados = Dinero(m[2]),
                pagosRealizadosAcumulados = Dinero(m[3]),
                hoy = reloj.hoy(),
            )
        }
    }

    override fun observarPorVencer(desde: LocalDate, hasta: LocalDate): Flow<List<CompromisoDetalle>> =
        compromisoDao.observarEntre(desde, hasta).map { lista ->
            val hoy = reloj.hoy()
            lista.map { it.aDominio(hoy) }.filter { it.saldo.esPositivo }
        }

    override fun observarAtrasados(mes: YearMonth): Flow<List<CompromisoDetalle>> =
        compromisoDao.observarAtrasados(mes.primerDia).map { lista ->
            val hoy = reloj.hoy()
            lista.map { it.aDominio(hoy) }
        }

    override fun observarCompromisos(mes: YearMonth): Flow<List<CompromisoDetalle>> =
        compromisoDao.observarEntre(mes.primerDia, mes.ultimoDia).map { lista ->
            val hoy = reloj.hoy()
            lista.map { it.aDominio(hoy) }
        }
}

private fun CompromisoDetalleView.paraResumen() = CompromisoParaResumen(
    monto = Dinero(montoCentavos),
    pagado = Dinero(pagadoCentavos),
    vencimiento = fechaVencimiento,
    esFijo = origen.esFijo,
)

internal fun CompromisoDetalleView.aDominio(hoy: LocalDate): CompromisoDetalle {
    val monto = Dinero(montoCentavos)
    val pagado = Dinero(pagadoCentavos)
    return CompromisoDetalle(
        id = id,
        descripcion = descripcion,
        categoriaId = categoriaId,
        categoria = categoriaNombre,
        categoriaIcono = categoriaIcono,
        beneficiarioId = beneficiarioId,
        beneficiario = beneficiarioNombre,
        monto = monto,
        pagado = pagado,
        saldo = CalculadoraEstado.saldo(monto, pagado),
        cantidadPagos = cantidadPagos,
        fechaVencimiento = fechaVencimiento,
        origen = origen,
        tipoGasto = tipoGasto,
        estado = CalculadoraEstado.estado(monto, pagado, fechaVencimiento, hoy),
        prestamoId = prestamoId,
        gastoRecurrenteId = gastoRecurrenteId,
        observaciones = observaciones,
        anulado = anulado,
    )
}
