package com.lcontrol.finanzas.database.views

import androidx.room.DatabaseView
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import java.time.LocalDate

/** Compromiso con su total pagado, categoría y beneficiario: base de listas, dashboard y reportes. */
@DatabaseView(
    viewName = "v_compromiso_detalle",
    value = """
        SELECT c.id, c.uuid, c.descripcion, c.categoriaId, cat.nombre AS categoriaNombre, cat.icono AS categoriaIcono,
               c.beneficiarioId, b.nombre AS beneficiarioNombre, c.montoCentavos,
               COALESCE((SELECT SUM(p.montoCentavos) FROM pago p WHERE p.compromisoId = c.id), 0) AS pagadoCentavos,
               (SELECT COUNT(*) FROM pago p WHERE p.compromisoId = c.id) AS cantidadPagos,
               c.fechaRegistro, c.fechaVencimiento, c.origen, c.tipoGasto,
               c.gastoRecurrenteId, c.prestamoId, c.observaciones, c.anulado
        FROM compromiso c
        INNER JOIN categoria cat ON cat.id = c.categoriaId
        LEFT JOIN beneficiario b ON b.id = c.beneficiarioId
    """,
)
data class CompromisoDetalleView(
    val id: Long,
    val uuid: String,
    val descripcion: String,
    val categoriaId: Long,
    val categoriaNombre: String,
    val categoriaIcono: String?,
    val beneficiarioId: Long?,
    val beneficiarioNombre: String?,
    val montoCentavos: Long,
    val pagadoCentavos: Long,
    val cantidadPagos: Int,
    val fechaRegistro: LocalDate,
    val fechaVencimiento: LocalDate,
    val origen: OrigenCompromiso,
    val tipoGasto: TipoGasto,
    val gastoRecurrenteId: Long?,
    val prestamoId: Long?,
    val observaciones: String?,
    val anulado: Boolean,
)
