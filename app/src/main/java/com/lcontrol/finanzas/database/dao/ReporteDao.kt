package com.lcontrol.finanzas.database.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Total de un grupo (categoría o beneficiario) en un período. */
data class TotalGrupo(
    val nombre: String,
    val icono: String?,
    val totalCentavos: Long,
    val pagadoCentavos: Long,
)

/** Total de un mes; [mes] con formato "AAAA-MM". */
data class TotalMes(val mes: String, val totalCentavos: Long)

/** Consultas de solo lectura para reportes. Las fechas se guardan como epochDay. */
@Dao
interface ReporteDao {
    @Query(
        """SELECT categoriaNombre AS nombre, categoriaIcono AS icono,
                  SUM(montoCentavos) AS totalCentavos, SUM(MIN(pagadoCentavos, montoCentavos)) AS pagadoCentavos
           FROM v_compromiso_detalle
           WHERE anulado = 0 AND fechaVencimiento BETWEEN :desde AND :hasta
           GROUP BY categoriaId ORDER BY totalCentavos DESC""",
    )
    fun gastosPorCategoria(desde: LocalDate, hasta: LocalDate): Flow<List<TotalGrupo>>

    @Query(
        """SELECT COALESCE(beneficiarioNombre, 'Sin beneficiario') AS nombre, NULL AS icono,
                  SUM(montoCentavos) AS totalCentavos, SUM(MIN(pagadoCentavos, montoCentavos)) AS pagadoCentavos
           FROM v_compromiso_detalle
           WHERE anulado = 0 AND fechaVencimiento BETWEEN :desde AND :hasta
           GROUP BY beneficiarioId ORDER BY totalCentavos DESC""",
    )
    fun gastosPorBeneficiario(desde: LocalDate, hasta: LocalDate): Flow<List<TotalGrupo>>

    @Query(
        """SELECT c.nombre AS nombre, c.icono AS icono, SUM(i.montoCentavos) AS totalCentavos, SUM(i.montoCentavos) AS pagadoCentavos
           FROM ingreso i INNER JOIN categoria c ON c.id = i.categoriaId
           WHERE i.estado = 'RECIBIDO' AND i.fechaRecepcion BETWEEN :desde AND :hasta
           GROUP BY i.categoriaId ORDER BY totalCentavos DESC""",
    )
    fun ingresosPorCategoria(desde: LocalDate, hasta: LocalDate): Flow<List<TotalGrupo>>

    @Query(
        """SELECT substr(date(fechaVencimiento * 86400, 'unixepoch'), 1, 7) AS mes, SUM(montoCentavos) AS totalCentavos
           FROM compromiso
           WHERE anulado = 0 AND fechaVencimiento BETWEEN :desde AND :hasta
           GROUP BY mes""",
    )
    fun gastosPorMes(desde: LocalDate, hasta: LocalDate): Flow<List<TotalMes>>

    @Query(
        """SELECT substr(date(fechaRecepcion * 86400, 'unixepoch'), 1, 7) AS mes, SUM(montoCentavos) AS totalCentavos
           FROM ingreso
           WHERE estado = 'RECIBIDO' AND fechaRecepcion BETWEEN :desde AND :hasta
           GROUP BY mes""",
    )
    fun ingresosPorMes(desde: LocalDate, hasta: LocalDate): Flow<List<TotalMes>>
}
