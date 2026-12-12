package com.lcontrol.finanzas.data.repository

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.PagoDao
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.domain.calculo.ResultadoValidacionPago
import com.lcontrol.finanzas.domain.calculo.ValidadorPago
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ErrorExcedeSaldo
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.Pago
import com.lcontrol.finanzas.domain.model.PagoRapido
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PagoRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val compromisoDao: CompromisoDao,
    private val pagoDao: PagoDao,
    private val reloj: Reloj,
) : PagoRepositorio {

    override fun observarCompromiso(id: Long): Flow<CompromisoDetalle?> =
        compromisoDao.observarDetalle(id).map { it?.aDominio(reloj.hoy()) }

    override fun observarPagos(compromisoId: Long): Flow<List<Pago>> =
        pagoDao.observarPorCompromiso(compromisoId).map { l -> l.map { it.aDominio() } }

    override suspend fun obtener(id: Long): Pago? = pagoDao.obtener(id)?.aDominio()

    override suspend fun guardar(borrador: BorradorPago): Long = db.withTransaction {
        val c = compromisoDao.obtener(borrador.compromisoId) ?: throw ErrorNegocio("El gasto ya no existe")
        if (c.anulado) throw ErrorNegocio("Este gasto está anulado: no admite pagos")
        val previo = if (borrador.id != 0L) {
            pagoDao.obtener(borrador.id)?.takeIf { it.compromisoId == c.id } ?: throw ErrorNegocio("El pago ya no existe")
        } else {
            null
        }
        // Al corregir un pago, su monto anterior vuelve a estar disponible.
        val pagadoOtros = pagoDao.totalPagado(c.id) - (previo?.montoCentavos ?: 0)
        val saldo = Dinero(maxOf(0, c.montoCentavos - pagadoOtros))
        val t = reloj.ahora().toEpochMilli()

        when (ValidadorPago.validar(borrador.monto, saldo, borrador.fecha, reloj.hoy())) {
            ResultadoValidacionPago.Valido -> Unit
            ResultadoValidacionPago.MontoInvalido -> throw ErrorNegocio("Indica un monto mayor que cero")
            ResultadoValidacionPago.FechaFutura -> throw ErrorNegocio("La fecha del pago no puede ser futura")
            ResultadoValidacionPago.CompromisoSaldado, is ResultadoValidacionPago.ExcedeSaldo -> {
                val permiteAjuste = c.tipoGasto == TipoGasto.VARIABLE
                val montoAjustado = Dinero(pagadoOtros + borrador.monto.centavos)
                if (!(permiteAjuste && borrador.ajustarMonto)) throw ErrorExcedeSaldo(saldo, montoAjustado, permiteAjuste)
                // Gasto variable (p. ej. la luz llegó más alta): se ajusta solo este período.
                compromisoDao.actualizar(c.copy(montoCentavos = montoAjustado.centavos, actualizadoEn = t))
            }
        }

        val observaciones = Validar.opcional(borrador.observaciones)
        if (previo == null) {
            pagoDao.insertar(
                PagoEntity(
                    compromisoId = c.id, fecha = borrador.fecha, montoCentavos = borrador.monto.centavos,
                    metodo = borrador.metodo, observaciones = observaciones, creadoEn = t, actualizadoEn = t,
                ),
            )
        } else {
            pagoDao.actualizar(
                previo.copy(
                    fecha = borrador.fecha, montoCentavos = borrador.monto.centavos, metodo = borrador.metodo,
                    observaciones = observaciones, actualizadoEn = t,
                ),
            )
            previo.id
        }
    }

    override suspend fun pagarSaldo(compromisoId: Long): PagoRapido = db.withTransaction {
        val c = compromisoDao.obtener(compromisoId) ?: throw ErrorNegocio("El gasto ya no existe")
        val saldo = Dinero(maxOf(0, c.montoCentavos - pagoDao.totalPagado(c.id)))
        if (!saldo.esPositivo) throw ErrorNegocio("Este gasto ya está pagado")
        val id = guardar(BorradorPago(0, c.id, saldo, reloj.hoy(), null, OBSERVACION_PAGO_RAPIDO))
        PagoRapido(id, c.id, c.descripcion, saldo)
    }

    override suspend fun quitarUltimoPago(compromisoId: Long): PagoRapido = db.withTransaction {
        val c = compromisoDao.obtener(compromisoId) ?: throw ErrorNegocio("El gasto ya no existe")
        if (c.anulado) throw ErrorNegocio("Este gasto está anulado: no admite cambios en sus pagos")
        val ultimo = pagoDao.ultimo(c.id) ?: throw ErrorNegocio("Este gasto no tiene pagos")
        pagoDao.eliminar(ultimo.id, c.id)
        PagoRapido(
            ultimo.id, c.id, c.descripcion, Dinero(ultimo.montoCentavos),
            desmarcado = true, fecha = ultimo.fecha, metodo = ultimo.metodo, observaciones = ultimo.observaciones,
        )
    }

    override suspend fun deshacerPagoRapido(pago: PagoRapido) {
        if (pago.desmarcado) {
            guardar(BorradorPago(0, pago.compromisoId, pago.monto, pago.fecha ?: reloj.hoy(), pago.metodo, pago.observaciones))
        } else {
            pagoDao.eliminar(pago.pagoId, pago.compromisoId)
        }
    }

    private companion object {
        const val OBSERVACION_PAGO_RAPIDO = "Pago rápido"
    }
}

private fun PagoEntity.aDominio() = Pago(id, compromisoId, fecha, Dinero(montoCentavos), metodo, observaciones)
