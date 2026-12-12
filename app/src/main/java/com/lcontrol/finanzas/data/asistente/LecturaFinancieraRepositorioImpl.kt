package com.lcontrol.finanzas.data.asistente

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.views.CompromisoDetalleView
import com.lcontrol.finanzas.domain.asistente.CompromisoParaAnalisis
import com.lcontrol.finanzas.domain.asistente.DatosFinancieros
import com.lcontrol.finanzas.domain.asistente.IngresoParaAnalisis
import com.lcontrol.finanzas.domain.asistente.PrestamoParaAnalisis
import com.lcontrol.finanzas.domain.repository.LecturaFinancieraRepositorio
import kotlinx.coroutines.flow.first
import java.time.YearMonth
import javax.inject.Inject

/**
 * Lee con las consultas existentes (sin escribir nada) dentro de una transacción de lectura,
 * para que todas las cifras correspondan al mismo instante.
 * Descarta a propósito beneficiarios, teléfonos y observaciones.
 */
class LecturaFinancieraRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val reloj: Reloj,
) : LecturaFinancieraRepositorio {

    override suspend fun leer(mes: YearMonth): DatosFinancieros = db.withTransaction {
        val hoy = reloj.hoy()
        val desde = mes.minusMonths(MESES_HISTORIAL).primerDia
        val hasta = mes.ultimoDia

        val ingresos = db.ingresoDao().observarConCategoriaEntre(desde, hasta).first().map {
            IngresoParaAnalisis(
                descripcion = it.ingreso.descripcion,
                categoria = it.categoriaNombre,
                monto = Dinero(it.ingreso.montoCentavos),
                fecha = it.ingreso.fechaRecepcion,
                tipo = it.ingreso.tipo,
                estado = it.ingreso.estado,
            )
        }
        val compromisoDao = db.compromisoDao()
        val compromisos = compromisoDao.observarEntre(desde, hasta).first().map { it.paraAnalisis() }
        val atrasados = compromisoDao.observarAtrasados(mes.primerDia).first().map { it.paraAnalisis() }

        val prestamos = db.prestamoDao().observarConDetalle().first().map { d ->
            val p = d.prestamo
            val proxima = compromisoDao.observarPorPrestamo(p.id).first()
                .firstOrNull { it.pagadoCentavos < it.montoCentavos }
            PrestamoParaAnalisis(
                id = p.id,
                descripcion = p.descripcion,
                cuota = Dinero(p.cuotaCentavos),
                frecuencia = p.frecuencia,
                montoInicial = p.montoInicialCentavos?.let(::Dinero),
                abonado = Dinero(d.abonadoCentavos),
                estado = p.estado,
                proximoVencimiento = proxima?.fechaVencimiento,
            )
        }
        val pagoDao = db.pagoDao()
        val ingresoDao = db.ingresoDao()
        DatosFinancieros(
            mes = mes,
            hoy = hoy,
            ingresos = ingresos,
            compromisos = compromisos,
            atrasados = atrasados,
            prestamos = prestamos,
            pagosRealizadosMes = Dinero(pagoDao.observarTotalEntre(mes.primerDia, hasta).first()),
            ingresosRecibidosAcumulados = Dinero(ingresoDao.observarRecibidosHasta(hasta).first()),
            pagosRealizadosAcumulados = Dinero(pagoDao.observarTotalHasta(hasta).first()),
        )
    }

    private fun CompromisoDetalleView.paraAnalisis() = CompromisoParaAnalisis(
        id = id,
        descripcion = descripcion,
        categoria = categoriaNombre,
        monto = Dinero(montoCentavos),
        pagado = Dinero(pagadoCentavos),
        vencimiento = fechaVencimiento,
        origen = origen,
        tipoGasto = tipoGasto,
        prestamoId = prestamoId,
    )

    companion object {
        /** Meses previos al analizado que se leen para promedios y series. */
        const val MESES_HISTORIAL = 6L
    }
}
