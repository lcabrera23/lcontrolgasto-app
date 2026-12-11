package com.lcontrol.finanzas.data.repository

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.BeneficiarioDao
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.PagoDao
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.domain.model.BorradorGasto
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.repository.GastoRepositorio
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import javax.inject.Inject

class GastoRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val compromisoDao: CompromisoDao,
    private val pagoDao: PagoDao,
    private val categoriaDao: CategoriaDao,
    private val beneficiarioDao: BeneficiarioDao,
    private val reloj: Reloj,
) : GastoRepositorio {

    override fun observarDelMes(mes: YearMonth): Flow<List<CompromisoDetalle>> =
        compromisoDao.observarEntre(mes.primerDia, mes.ultimoDia).map { lista ->
            val hoy = reloj.hoy()
            lista.map { it.aDominio(hoy) }
        }

    override suspend fun obtenerBorrador(id: Long): BorradorGasto? {
        val c = compromisoDao.obtener(id) ?: return null
        return BorradorGasto(
            id = c.id, descripcion = c.descripcion, categoriaId = c.categoriaId, beneficiarioId = c.beneficiarioId,
            monto = Dinero(c.montoCentavos), fechaRegistro = c.fechaRegistro, fechaVencimiento = c.fechaVencimiento,
            tipoGasto = c.tipoGasto, observaciones = c.observaciones,
        )
    }

    override suspend fun guardar(borrador: BorradorGasto): Long {
        val descripcion = Validar.texto(borrador.descripcion, "La descripción")
        Validar.monto(borrador.monto)
        val cat = categoriaDao.obtener(borrador.categoriaId) ?: throw ErrorNegocio("Selecciona una categoría")
        if (cat.tipo != TipoCategoria.GASTO) throw ErrorNegocio("La categoría no es de gastos")
        borrador.beneficiarioId?.let { beneficiarioDao.obtener(it) ?: throw ErrorNegocio("El beneficiario ya no existe") }
        val hoy = reloj.hoy()
        val t = reloj.ahora().toEpochMilli()

        return db.withTransaction {
            if (borrador.id == 0L) {
                val id = compromisoDao.insertar(
                    CompromisoEntity(
                        descripcion = descripcion, categoriaId = borrador.categoriaId, beneficiarioId = borrador.beneficiarioId,
                        montoCentavos = borrador.monto.centavos, fechaRegistro = borrador.fechaRegistro,
                        fechaVencimiento = borrador.fechaVencimiento, origen = OrigenCompromiso.UNICO, tipoGasto = borrador.tipoGasto,
                        observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                    ),
                )
                if (borrador.pagadoAhora) {
                    pagoDao.insertar(
                        PagoEntity(
                            compromisoId = id, fecha = minOf(borrador.fechaRegistro, hoy), montoCentavos = borrador.monto.centavos,
                            metodo = borrador.metodoPago, observaciones = "Pagado al registrar", creadoEn = t, actualizadoEn = t,
                        ),
                    )
                }
                id
            } else {
                val actual = compromisoDao.obtener(borrador.id) ?: throw ErrorNegocio("El gasto ya no existe")
                val pagado = Dinero(pagoDao.totalPagado(borrador.id))
                if (borrador.monto < pagado) {
                    throw ErrorNegocio("El monto no puede ser menor a lo ya pagado (${pagado.formatear()})")
                }
                // Se conservan origen, plantilla, préstamo y clave: solo cambia este período.
                compromisoDao.actualizar(
                    actual.copy(
                        descripcion = descripcion, categoriaId = borrador.categoriaId, beneficiarioId = borrador.beneficiarioId,
                        montoCentavos = borrador.monto.centavos, fechaRegistro = borrador.fechaRegistro,
                        fechaVencimiento = borrador.fechaVencimiento, tipoGasto = borrador.tipoGasto,
                        observaciones = Validar.opcional(borrador.observaciones), actualizadoEn = t,
                    ),
                )
                borrador.id
            }
        }
    }

    override suspend fun eliminar(id: Long): ResultadoEliminacion = db.withTransaction {
        val actual = compromisoDao.obtener(id) ?: return@withTransaction ResultadoEliminacion.ELIMINADO
        val tienePagos = pagoDao.totalPagado(id) > 0
        // Con pagos o generado por plantilla/préstamo se anula: el historial queda y no se regenera.
        if (tienePagos || actual.claveGeneracion != null) {
            compromisoDao.actualizar(actual.copy(anulado = true, actualizadoEn = reloj.ahora().toEpochMilli()))
            ResultadoEliminacion.DESACTIVADO
        } else {
            compromisoDao.eliminar(id)
            ResultadoEliminacion.ELIMINADO
        }
    }
}
