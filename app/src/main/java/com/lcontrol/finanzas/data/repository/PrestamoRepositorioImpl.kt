package com.lcontrol.finanzas.data.repository

import androidx.room.withTransaction
import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.ultimoDia
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.BeneficiarioDao
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.PagoDao
import com.lcontrol.finanzas.database.dao.PrestamoConDetalle
import com.lcontrol.finanzas.database.dao.PrestamoDao
import com.lcontrol.finanzas.database.entities.ClaveGeneracion
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.entities.PrestamoEntity
import com.lcontrol.finanzas.domain.calculo.CalculadoraPrestamo
import com.lcontrol.finanzas.domain.calculo.GeneradorFechas
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorAbono
import com.lcontrol.finanzas.domain.model.BorradorPrestamo
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.Prestamo
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import javax.inject.Inject

class PrestamoRepositorioImpl @Inject constructor(
    private val db: LControlDatabase,
    private val dao: PrestamoDao,
    private val compromisoDao: CompromisoDao,
    private val pagoDao: PagoDao,
    private val categoriaDao: CategoriaDao,
    private val beneficiarioDao: BeneficiarioDao,
    private val reloj: Reloj,
) : PrestamoRepositorio {

    private fun ahora() = reloj.ahora().toEpochMilli()

    override fun observar(): Flow<List<Prestamo>> = dao.observarConDetalle().map { l -> l.map { it.aDominio() } }

    override fun observarUno(id: Long): Flow<Prestamo?> = dao.observarConDetalle(id).map { it.firstOrNull()?.aDominio() }

    override fun observarCuotas(id: Long): Flow<List<CompromisoDetalle>> =
        compromisoDao.observarPorPrestamo(id).map { l -> val hoy = reloj.hoy(); l.map { it.aDominio(hoy) } }

    override suspend fun obtener(id: Long): Prestamo? {
        val p = dao.obtener(id) ?: return null
        val ben = beneficiarioDao.obtener(p.beneficiarioId)
        val cat = categoriaDao.obtener(p.categoriaId)
        val abonado = pagoDao.totalAbonadoPrestamo(id)
        return PrestamoConDetalle(p, ben?.nombre.orEmpty(), cat?.nombre.orEmpty(), abonado).aDominio()
    }

    override suspend fun guardar(borrador: BorradorPrestamo): Long {
        val descripcion = Validar.texto(borrador.descripcion, "La descripción")
        Validar.monto(borrador.cuota)
        borrador.montoInicial?.let { Validar.monto(it) }
        if (borrador.montoInicial != null && borrador.cuota > borrador.montoInicial) {
            throw ErrorNegocio("La cuota no puede ser mayor que el monto total")
        }
        beneficiarioDao.obtener(borrador.beneficiarioId) ?: throw ErrorNegocio("Selecciona a quién le debes")
        val cat = categoriaDao.obtener(borrador.categoriaId) ?: throw ErrorNegocio("Selecciona una categoría")
        if (cat.tipo != TipoCategoria.GASTO) throw ErrorNegocio("La categoría no es de gastos")
        if (borrador.recurrencia.fechaInicio.isBefore(borrador.fechaPrestamo)) {
            throw ErrorNegocio("La primera cuota no puede ser anterior a la fecha del préstamo")
        }
        val r = borrador.recurrencia
        val hoy = reloj.hoy()
        val t = ahora()
        val id = db.withTransaction {
            if (borrador.id == 0L) {
                dao.insertar(
                    PrestamoEntity(
                        beneficiarioId = borrador.beneficiarioId, categoriaId = borrador.categoriaId, descripcion = descripcion,
                        montoInicialCentavos = borrador.montoInicial?.centavos, fechaPrestamo = borrador.fechaPrestamo,
                        cuotaCentavos = borrador.cuota.centavos, frecuencia = r.frecuencia, dia1 = r.dia1, dia2 = r.dia2,
                        fechaPrimerVencimiento = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                    ),
                )
            } else {
                val actual = dao.obtener(borrador.id) ?: throw ErrorNegocio("El préstamo ya no existe")
                dao.actualizar(
                    actual.copy(
                        beneficiarioId = borrador.beneficiarioId, categoriaId = borrador.categoriaId, descripcion = descripcion,
                        montoInicialCentavos = borrador.montoInicial?.centavos, fechaPrestamo = borrador.fechaPrestamo,
                        cuotaCentavos = borrador.cuota.centavos, frecuencia = r.frecuencia, dia1 = r.dia1, dia2 = r.dia2,
                        fechaPrimerVencimiento = r.fechaInicio, fechaFin = r.fechaFin,
                        observaciones = Validar.opcional(borrador.observaciones),
                        // Las cuotas pasadas o con pagos se conservan; el resto se vuelve a planificar desde hoy.
                        generarDesde = hoy, actualizadoEn = t,
                    ),
                )
                compromisoDao.eliminarCuotasFuturasSinPagos(borrador.id, hoy)
                borrador.id
            }
        }
        generarCuotas()
        return id
    }

    override suspend fun cambiarEstado(id: Long, estado: EstadoPrestamo) {
        require(estado != EstadoPrestamo.SALDADO) { "SALDADO se calcula, no se asigna" }
        val hoy = reloj.hoy()
        db.withTransaction {
            val actual = dao.obtener(id) ?: throw ErrorNegocio("El préstamo ya no existe")
            dao.actualizar(
                actual.copy(estado = estado, generarDesde = if (estado == EstadoPrestamo.ACTIVO) hoy else actual.generarDesde, actualizadoEn = ahora()),
            )
            if (estado == EstadoPrestamo.PAUSADO) compromisoDao.eliminarCuotasFuturasSinPagos(id, hoy)
        }
        if (estado == EstadoPrestamo.ACTIVO) generarCuotas()
    }

    override suspend fun registrarAbono(borrador: BorradorAbono): Long {
        Validar.monto(borrador.monto)
        val hoy = reloj.hoy()
        if (borrador.fecha.isAfter(hoy)) throw ErrorNegocio("La fecha del abono no puede ser futura")
        val id = db.withTransaction {
            val p = dao.obtener(borrador.prestamoId) ?: throw ErrorNegocio("El préstamo ya no existe")
            p.montoInicialCentavos?.let { total ->
                val saldo = Dinero(maxOf(0, total - pagoDao.totalAbonadoPrestamo(p.id)))
                if (saldo.esCero) throw ErrorNegocio("Este préstamo ya está saldado")
                if (borrador.monto > saldo) throw ErrorNegocio("El abono supera lo que debes (${saldo.formatear()})")
            }
            val t = ahora()
            val compromisoId = compromisoDao.insertar(
                CompromisoEntity(
                    descripcion = "Abono · ${p.descripcion}", categoriaId = p.categoriaId, beneficiarioId = p.beneficiarioId,
                    montoCentavos = borrador.monto.centavos, fechaRegistro = borrador.fecha, fechaVencimiento = borrador.fecha,
                    origen = OrigenCompromiso.ABONO_PRESTAMO, tipoGasto = TipoGasto.EVENTUAL, prestamoId = p.id,
                    observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                ),
            )
            pagoDao.insertar(
                PagoEntity(
                    compromisoId = compromisoId, fecha = borrador.fecha, montoCentavos = borrador.monto.centavos,
                    metodo = borrador.metodo, observaciones = Validar.opcional(borrador.observaciones), creadoEn = t, actualizadoEn = t,
                ),
            )
            // Lo que queda por deber bajó: se recortan las cuotas futuras aún sin pagar.
            compromisoDao.eliminarCuotasFuturasSinPagos(p.id, hoy)
            compromisoId
        }
        generarCuotas()
        return id
    }

    override suspend fun generarCuotas(): Int {
        val hoy = reloj.hoy()
        val horizonte = YearMonth.from(hoy).plusMonths(1).ultimoDia
        var creadas = 0
        for (p in dao.obtenerPorEstado(EstadoPrestamo.ACTIVO)) {
            val desde = desdeGeneracion(p.fechaPrimerVencimiento, p.generarDesde, compromisoDao.ultimaFechaCuota(p.id), hoy)
            val existentes = compromisoDao.clavesPrestamo(p.id).toSet()
            val fechas = GeneradorFechas.fechasEntre(p.recurrencia(), desde, horizonte)
                .filter { ClaveGeneracion.cuotaPrestamo(p.id, it) !in existentes }
            if (fechas.isEmpty()) continue
            // La última cuota se recorta al saldo; si ya está todo programado no se generan más.
            val montos = CalculadoraPrestamo.montosCuotas(
                cuota = Dinero(p.cuotaCentavos),
                montoInicial = p.montoInicialCentavos?.let(::Dinero),
                yaProgramado = Dinero(compromisoDao.montoProgramadoPrestamo(p.id)),
                cantidad = fechas.size,
            )
            val t = ahora()
            val nuevas = fechas.zip(montos).map { (f, monto) ->
                CompromisoEntity(
                    descripcion = p.descripcion, categoriaId = p.categoriaId, beneficiarioId = p.beneficiarioId,
                    montoCentavos = monto.centavos, fechaRegistro = minOf(f, hoy), fechaVencimiento = f,
                    origen = OrigenCompromiso.CUOTA_PRESTAMO, tipoGasto = TipoGasto.FIJO, prestamoId = p.id,
                    claveGeneracion = ClaveGeneracion.cuotaPrestamo(p.id, f), creadoEn = t, actualizadoEn = t,
                )
            }
            creadas += compromisoDao.insertarGenerados(nuevas).count { it != -1L }
        }
        return creadas
    }
}

internal fun PrestamoEntity.recurrencia() = Recurrencia(frecuencia, dia1, dia2, null, fechaPrimerVencimiento, fechaFin)

internal fun PrestamoConDetalle.aDominio(): Prestamo {
    val total = prestamo.montoInicialCentavos?.let(::Dinero)
    return Prestamo(
        id = prestamo.id,
        descripcion = prestamo.descripcion,
        beneficiarioId = prestamo.beneficiarioId,
        beneficiario = beneficiarioNombre,
        categoriaId = prestamo.categoriaId,
        categoria = categoriaNombre,
        montoInicial = total,
        fechaPrestamo = prestamo.fechaPrestamo,
        cuota = Dinero(prestamo.cuotaCentavos),
        recurrencia = prestamo.recurrencia(),
        estado = prestamo.estado,
        observaciones = prestamo.observaciones,
        situacion = CalculadoraPrestamo.situacion(total, Dinero(abonadoCentavos)),
    )
}
