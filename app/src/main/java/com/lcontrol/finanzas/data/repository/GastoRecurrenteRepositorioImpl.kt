package com.lcontrol.finanzas.data.repository

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.BeneficiarioDao
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.GastoRecurrenteConDetalle
import com.lcontrol.finanzas.database.dao.GastoRecurrenteDao
import com.lcontrol.finanzas.database.entities.ClaveGeneracion
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.domain.calculo.GeneradorFechas
import com.lcontrol.finanzas.domain.model.BorradorGastoRecurrente
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.GastoRecurrente
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoMonto
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import javax.inject.Inject

class GastoRecurrenteRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val dao: GastoRecurrenteDao,
    private val compromisoDao: CompromisoDao,
    private val categoriaDao: CategoriaDao,
    private val beneficiarioDao: BeneficiarioDao,
    private val reloj: Reloj,
) : GastoRecurrenteRepositorio {

    private fun ahora() = reloj.ahora().toEpochMilli()

    override fun observar(): Flow<List<GastoRecurrente>> = dao.observarConDetalle().map { l -> l.map { it.aDominio() } }

    override suspend fun obtener(id: Long): GastoRecurrente? {
        val e = dao.obtener(id) ?: return null
        val cat = categoriaDao.obtener(e.categoriaId)
        val ben = e.beneficiarioId?.let { beneficiarioDao.obtener(it) }
        return GastoRecurrenteConDetalle(e, cat?.nombre.orEmpty(), cat?.icono, ben?.nombre).aDominio()
    }

    override suspend fun guardar(borrador: BorradorGastoRecurrente): Long {
        val nombre = Validar.texto(borrador.nombre, "El nombre")
        Validar.monto(borrador.monto)
        val cat = categoriaDao.obtener(borrador.categoriaId) ?: throw ErrorNegocio("Selecciona una categoría")
        if (cat.tipo != TipoCategoria.GASTO) throw ErrorNegocio("La categoría no es de gastos")
        borrador.beneficiarioId?.let { beneficiarioDao.obtener(it) ?: throw ErrorNegocio("El beneficiario ya no existe") }
        val r = borrador.recurrencia
        val hoy = reloj.hoy()
        val t = ahora()
        val id = db.withTransaction {
            if (borrador.id == 0L) {
                dao.insertar(
                    GastoRecurrenteEntity(
                        nombre = nombre, categoriaId = borrador.categoriaId, beneficiarioId = borrador.beneficiarioId,
                        montoEsperadoCentavos = borrador.monto.centavos, tipoMonto = borrador.tipoMonto, frecuencia = r.frecuencia,
                        dia1 = r.dia1, dia2 = r.dia2, mesAnual = r.mesAnual, fechaInicio = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                    ),
                )
            } else {
                val actual = dao.obtener(borrador.id) ?: throw ErrorNegocio("El gasto fijo ya no existe")
                if (actual.estado == EstadoPlantilla.FINALIZADO) throw ErrorNegocio("Un gasto fijo finalizado no se puede editar")
                dao.actualizar(
                    actual.copy(
                        nombre = nombre, categoriaId = borrador.categoriaId, beneficiarioId = borrador.beneficiarioId,
                        montoEsperadoCentavos = borrador.monto.centavos, tipoMonto = borrador.tipoMonto, frecuencia = r.frecuencia,
                        dia1 = r.dia1, dia2 = r.dia2, mesAnual = r.mesAnual, fechaInicio = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones),
                        // Solo se rehacen las proyecciones desde hoy sin abonos; lo pasado y lo pagado no cambia.
                        generarDesde = hoy, actualizadoEn = t,
                    ),
                )
                compromisoDao.eliminarFuturosSinPagos(borrador.id, hoy)
                borrador.id
            }
        }
        generarCompromisos()
        return id
    }

    override suspend fun cambiarEstado(id: Long, estado: EstadoPlantilla) {
        val hoy = reloj.hoy()
        db.withTransaction {
            val actual = dao.obtener(id) ?: throw ErrorNegocio("El gasto fijo ya no existe")
            val nuevo = when (estado) {
                EstadoPlantilla.ACTIVO -> actual.copy(estado = estado, generarDesde = hoy)
                EstadoPlantilla.PAUSADO -> actual.copy(estado = estado)
                EstadoPlantilla.FINALIZADO -> actual.copy(
                    estado = estado,
                    fechaFin = maxOf(actual.fechaInicio, minOf(actual.fechaFin ?: hoy, hoy)),
                )
            }
            dao.actualizar(nuevo.copy(actualizadoEn = ahora()))
            if (estado != EstadoPlantilla.ACTIVO) compromisoDao.eliminarFuturosSinPagos(id, hoy)
        }
        if (estado == EstadoPlantilla.ACTIVO) generarCompromisos()
    }

    override suspend fun generarCompromisos(): Int {
        val hoy = reloj.hoy()
        val horizonte = YearMonth.from(hoy).plusMonths(1).ultimoDia
        var creados = 0
        for (p in dao.obtenerPorEstado(EstadoPlantilla.ACTIVO)) {
            val desde = desdeGeneracion(p.fechaInicio, p.generarDesde, compromisoDao.ultimaFechaRecurrente(p.id), hoy)
            val fechas = GeneradorFechas.fechasEntre(p.recurrencia(), desde, horizonte)
            if (fechas.isEmpty()) continue
            val t = ahora()
            val nuevos = fechas.map { f ->
                CompromisoEntity(
                    descripcion = p.nombre, categoriaId = p.categoriaId, beneficiarioId = p.beneficiarioId,
                    montoCentavos = p.montoEsperadoCentavos, fechaRegistro = minOf(f, hoy), fechaVencimiento = f,
                    origen = OrigenCompromiso.RECURRENTE,
                    tipoGasto = if (p.tipoMonto == TipoMonto.VARIABLE) TipoGasto.VARIABLE else TipoGasto.FIJO,
                    gastoRecurrenteId = p.id, claveGeneracion = ClaveGeneracion.recurrente(p.id, f), creadoEn = t, actualizadoEn = t,
                )
            }
            creados += compromisoDao.insertarGenerados(nuevos).count { it != -1L }
        }
        return creados
    }
}
