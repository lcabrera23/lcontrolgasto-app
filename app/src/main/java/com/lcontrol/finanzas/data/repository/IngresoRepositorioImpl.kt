package com.lcontrol.finanzas.data.repository

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.dao.IngresoConCategoria
import com.lcontrol.finanzas.database.dao.IngresoDao
import com.lcontrol.finanzas.database.dao.IngresoRecurrenteDao
import com.lcontrol.finanzas.database.entities.ClaveGeneracion
import com.lcontrol.finanzas.database.entities.IngresoEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.domain.calculo.GeneradorFechas
import com.lcontrol.finanzas.domain.model.BorradorIngreso
import com.lcontrol.finanzas.domain.model.BorradorIngresoRecurrente
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Ingreso
import com.lcontrol.finanzas.domain.model.IngresoRecurrente
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoIngreso
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class IngresoRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val dao: IngresoDao,
    private val recurrenteDao: IngresoRecurrenteDao,
    private val categoriaDao: CategoriaDao,
    private val reloj: Reloj,
) : IngresoRepositorio {

    private fun ahora() = reloj.ahora().toEpochMilli()

    override fun observarDelMes(mes: YearMonth): Flow<List<Ingreso>> =
        dao.observarConCategoriaEntre(mes.primerDia, mes.ultimoDia).map { lista -> lista.map { it.aDominio() } }

    override suspend fun obtener(id: Long): Ingreso? {
        val e = dao.obtener(id) ?: return null
        val cat = categoriaDao.obtener(e.categoriaId)
        return IngresoConCategoria(e, cat?.nombre.orEmpty(), cat?.icono).aDominio()
    }

    private suspend fun validarCategoria(id: Long) {
        val cat = categoriaDao.obtener(id) ?: throw ErrorNegocio("Selecciona una categoría")
        if (cat.tipo != TipoCategoria.INGRESO) throw ErrorNegocio("La categoría no es de ingresos")
    }

    override suspend fun guardar(borrador: BorradorIngreso): Long {
        val descripcion = Validar.texto(borrador.descripcion, "La descripción")
        Validar.monto(borrador.monto)
        validarCategoria(borrador.categoriaId)
        // Recibido con fecha futura: se recibió hoy (no hay ingresos recibidos en el futuro).
        val fechaRecepcion = if (borrador.estado == EstadoIngreso.RECIBIDO) minOf(borrador.fechaRecepcion, reloj.hoy()) else borrador.fechaRecepcion
        val t = ahora()
        if (borrador.id == 0L) {
            return dao.insertar(
                IngresoEntity(
                    descripcion = descripcion,
                    categoriaId = borrador.categoriaId,
                    origen = Validar.opcional(borrador.origen),
                    montoCentavos = borrador.monto.centavos,
                    fechaRecepcion = fechaRecepcion,
                    tipo = borrador.tipo,
                    estado = borrador.estado,
                    observaciones = Validar.opcional(borrador.observaciones),
                    creadoEn = t,
                    actualizadoEn = t,
                ),
            )
        }
        val actual = dao.obtener(borrador.id) ?: throw ErrorNegocio("El ingreso ya no existe")
        dao.actualizar(
            actual.copy(
                descripcion = descripcion,
                categoriaId = borrador.categoriaId,
                origen = Validar.opcional(borrador.origen),
                montoCentavos = borrador.monto.centavos,
                fechaRecepcion = fechaRecepcion,
                // Un ingreso generado por plantilla sigue siendo recurrente
                tipo = if (actual.ingresoRecurrenteId != null) TipoIngreso.RECURRENTE else borrador.tipo,
                estado = borrador.estado,
                observaciones = Validar.opcional(borrador.observaciones),
                actualizadoEn = t,
            ),
        )
        return borrador.id
    }

    override suspend fun confirmarRecibido(id: Long, monto: Dinero, fecha: LocalDate) {
        Validar.monto(monto)
        val actual = dao.obtener(id) ?: throw ErrorNegocio("El ingreso ya no existe")
        // Si la fecha prevista aún no llega, se recibe hoy.
        val recibido = minOf(fecha, reloj.hoy())
        dao.actualizar(actual.copy(montoCentavos = monto.centavos, fechaRecepcion = recibido, estado = EstadoIngreso.RECIBIDO, actualizadoEn = ahora()))
    }

    override suspend fun restaurar(id: Long, estado: EstadoIngreso, monto: Dinero, fecha: LocalDate) {
        val actual = dao.obtener(id) ?: return
        dao.actualizar(actual.copy(montoCentavos = monto.centavos, fechaRecepcion = fecha, estado = estado, actualizadoEn = ahora()))
    }

    override suspend fun eliminar(id: Long) {
        val actual = dao.obtener(id) ?: return
        if (actual.claveGeneracion != null) {
            // Si se borrara, la plantilla lo volvería a generar: se marca como no recibido.
            dao.actualizar(actual.copy(estado = EstadoIngreso.OMITIDO, actualizadoEn = ahora()))
        } else {
            dao.eliminar(id)
        }
    }

    override fun observarRecurrentes(): Flow<List<IngresoRecurrente>> =
        recurrenteDao.observarConCategoria().map { lista -> lista.map { it.aDominio() } }

    override suspend fun obtenerRecurrente(id: Long): IngresoRecurrente? {
        val e = recurrenteDao.obtener(id) ?: return null
        return e.aDominio(categoriaDao.obtener(e.categoriaId)?.nombre.orEmpty())
    }

    override suspend fun guardarRecurrente(borrador: BorradorIngresoRecurrente): Long {
        val descripcion = Validar.texto(borrador.descripcion, "La descripción")
        Validar.monto(borrador.monto)
        validarCategoria(borrador.categoriaId)
        val r = borrador.recurrencia
        val hoy = reloj.hoy()
        val t = ahora()
        val id = db.withTransaction {
            if (borrador.id == 0L) {
                recurrenteDao.insertar(
                    IngresoRecurrenteEntity(
                        descripcion = descripcion, categoriaId = borrador.categoriaId, origen = Validar.opcional(borrador.origen),
                        montoCentavos = borrador.monto.centavos, frecuencia = r.frecuencia, dia1 = r.dia1, dia2 = r.dia2,
                        mesAnual = r.mesAnual, fechaInicio = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                    ),
                )
            } else {
                val actual = recurrenteDao.obtener(borrador.id) ?: throw ErrorNegocio("La plantilla ya no existe")
                recurrenteDao.actualizar(
                    actual.copy(
                        descripcion = descripcion, categoriaId = borrador.categoriaId, origen = Validar.opcional(borrador.origen),
                        montoCentavos = borrador.monto.centavos, frecuencia = r.frecuencia, dia1 = r.dia1, dia2 = r.dia2,
                        mesAnual = r.mesAnual, fechaInicio = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones),
                        // Solo se rehacen las proyecciones desde hoy; lo pasado y lo recibido no se toca.
                        generarDesde = hoy, actualizadoEn = t,
                    ),
                )
                dao.eliminarEsperadosDesde(borrador.id, hoy)
                borrador.id
            }
        }
        generarEsperados()
        return id
    }

    override suspend fun cambiarEstadoRecurrente(id: Long, estado: EstadoPlantilla) {
        val hoy = reloj.hoy()
        db.withTransaction {
            val actual = recurrenteDao.obtener(id) ?: throw ErrorNegocio("La plantilla ya no existe")
            val nuevo = when (estado) {
                EstadoPlantilla.ACTIVO -> actual.copy(estado = estado, generarDesde = hoy)
                EstadoPlantilla.PAUSADO -> actual.copy(estado = estado)
                EstadoPlantilla.FINALIZADO -> actual.copy(
                    estado = estado,
                    fechaFin = maxOf(actual.fechaInicio, minOf(actual.fechaFin ?: hoy, hoy)),
                )
            }
            recurrenteDao.actualizar(nuevo.copy(actualizadoEn = ahora()))
            if (estado != EstadoPlantilla.ACTIVO) dao.eliminarEsperadosDesde(id, hoy)
        }
        if (estado == EstadoPlantilla.ACTIVO) generarEsperados()
    }

    override suspend fun generarEsperados(): Int {
        val hoy = reloj.hoy()
        val horizonte = YearMonth.from(hoy).plusMonths(1).ultimoDia
        var creados = 0
        for (p in recurrenteDao.obtenerPorEstado(EstadoPlantilla.ACTIVO)) {
            val ultima = dao.ultimaFechaGenerada(p.id)
            val desde = desdeGeneracion(p.fechaInicio, p.generarDesde, ultima, hoy)
            val fechas = GeneradorFechas.fechasEntre(p.recurrencia(), desde, horizonte)
            if (fechas.isEmpty()) continue
            val t = ahora()
            val nuevos = fechas.map { f ->
                IngresoEntity(
                    descripcion = p.descripcion, categoriaId = p.categoriaId, origen = p.origen, montoCentavos = p.montoCentavos,
                    fechaRecepcion = f, tipo = TipoIngreso.RECURRENTE, estado = EstadoIngreso.ESPERADO,
                    ingresoRecurrenteId = p.id, claveGeneracion = ClaveGeneracion.ingreso(p.id, f), creadoEn = t, actualizadoEn = t,
                )
            }
            creados += dao.insertarGenerados(nuevos).count { it != -1L }
        }
        return creados
    }
}
