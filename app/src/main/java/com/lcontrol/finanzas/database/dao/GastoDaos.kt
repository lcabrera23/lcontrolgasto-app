package com.lcontrol.finanzas.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.entities.PrestamoEntity
import com.lcontrol.finanzas.database.views.CompromisoDetalleView
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import androidx.room.Embedded
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Plantilla de gasto recurrente con los nombres que muestra la lista. */
data class GastoRecurrenteConDetalle(
    @Embedded val plantilla: GastoRecurrenteEntity,
    val categoriaNombre: String,
    val categoriaIcono: String?,
    val beneficiarioNombre: String?,
)

/** Préstamo con nombres y lo abonado (pagos de sus cuotas y abonos no anulados). */
data class PrestamoConDetalle(
    @Embedded val prestamo: PrestamoEntity,
    val beneficiarioNombre: String,
    val categoriaNombre: String,
    val abonadoCentavos: Long,
)

@Dao
interface CompromisoDao {
    @Query(
        """SELECT * FROM v_compromiso_detalle
           WHERE anulado = 0 AND fechaVencimiento BETWEEN :desde AND :hasta
           ORDER BY fechaVencimiento, descripcion""",
    )
    fun observarEntre(desde: LocalDate, hasta: LocalDate): Flow<List<CompromisoDetalleView>>

    /** Compromisos de períodos anteriores con saldo pendiente (arrastre). */
    @Query(
        """SELECT * FROM v_compromiso_detalle
           WHERE anulado = 0 AND fechaVencimiento < :antesDe AND pagadoCentavos < montoCentavos
           ORDER BY fechaVencimiento""",
    )
    fun observarAtrasados(antesDe: LocalDate): Flow<List<CompromisoDetalleView>>

    @Query("SELECT * FROM v_compromiso_detalle WHERE id = :id")
    fun observarDetalle(id: Long): Flow<CompromisoDetalleView?>

    @Query("SELECT * FROM v_compromiso_detalle WHERE prestamoId = :prestamoId AND anulado = 0 ORDER BY fechaVencimiento")
    fun observarPorPrestamo(prestamoId: Long): Flow<List<CompromisoDetalleView>>

    @Query("SELECT * FROM compromiso WHERE id = :id")
    suspend fun obtener(id: Long): CompromisoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(compromiso: CompromisoEntity): Long

    /** Generados por plantilla/préstamo: claveGeneracion única => idempotente aunque se ejecute N veces. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarGenerados(compromisos: List<CompromisoEntity>): List<Long>

    @Update
    suspend fun actualizar(compromiso: CompromisoEntity)

    @Query("DELETE FROM compromiso WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT MAX(fechaVencimiento) FROM compromiso WHERE gastoRecurrenteId = :plantillaId")
    suspend fun ultimaFechaRecurrente(plantillaId: Long): LocalDate?

    @Query("SELECT MAX(fechaVencimiento) FROM compromiso WHERE prestamoId = :prestamoId AND origen = 'CUOTA_PRESTAMO'")
    suspend fun ultimaFechaCuota(prestamoId: Long): LocalDate?

    /** Suma de montos ya programados (cuotas + abonos) de un préstamo, pagados o no. */
    @Query("SELECT COALESCE(SUM(montoCentavos), 0) FROM compromiso WHERE prestamoId = :prestamoId AND anulado = 0")
    suspend fun montoProgramadoPrestamo(prestamoId: Long): Long

    /**
     * Borra los compromisos de una plantilla desde [desde] que no tienen abonos ni fueron anulados:
     * son proyecciones que se vuelven a generar con la configuración nueva. Lo pagado nunca se toca.
     */
    @Query(
        """DELETE FROM compromiso
           WHERE gastoRecurrenteId = :plantillaId AND anulado = 0 AND fechaVencimiento >= :desde
             AND NOT EXISTS(SELECT 1 FROM pago p WHERE p.compromisoId = compromiso.id)""",
    )
    suspend fun eliminarFuturosSinPagos(plantillaId: Long, desde: LocalDate): Int

    /** Cuotas de un préstamo desde [desde] sin pagos: se replanifican al editar, pausar o abonar. */
    @Query(
        """DELETE FROM compromiso
           WHERE prestamoId = :prestamoId AND origen = 'CUOTA_PRESTAMO' AND anulado = 0 AND fechaVencimiento >= :desde
             AND NOT EXISTS(SELECT 1 FROM pago p WHERE p.compromisoId = compromiso.id)""",
    )
    suspend fun eliminarCuotasFuturasSinPagos(prestamoId: Long, desde: LocalDate): Int

    @Query("SELECT claveGeneracion FROM compromiso WHERE prestamoId = :prestamoId AND claveGeneracion IS NOT NULL")
    suspend fun clavesPrestamo(prestamoId: Long): List<String>

    /** Compromisos futuros sin abonos de una plantilla: los únicos que puede alterar una edición. */
    @Query(
        """SELECT c.* FROM compromiso c
           WHERE c.gastoRecurrenteId = :plantillaId AND c.anulado = 0 AND c.fechaVencimiento >= :desde
             AND NOT EXISTS(SELECT 1 FROM pago p WHERE p.compromisoId = c.id)""",
    )
    suspend fun futurosSinPagos(plantillaId: Long, desde: LocalDate): List<CompromisoEntity>
}

@Dao
interface PagoDao {
    @Query("SELECT * FROM pago WHERE compromisoId = :compromisoId ORDER BY fecha DESC, id DESC")
    fun observarPorCompromiso(compromisoId: Long): Flow<List<PagoEntity>>

    @Query("SELECT COALESCE(SUM(montoCentavos), 0) FROM pago WHERE compromisoId = :compromisoId")
    suspend fun totalPagado(compromisoId: Long): Long

    // Los pagos de un compromiso anulado se conservan en el historial pero no cuentan en balances.
    @Query(
        """SELECT COALESCE(SUM(p.montoCentavos), 0) FROM pago p
           INNER JOIN compromiso c ON c.id = p.compromisoId
           WHERE c.anulado = 0 AND p.fecha BETWEEN :desde AND :hasta""",
    )
    fun observarTotalEntre(desde: LocalDate, hasta: LocalDate): Flow<Long>

    @Query(
        """SELECT COALESCE(SUM(p.montoCentavos), 0) FROM pago p
           INNER JOIN compromiso c ON c.id = p.compromisoId
           WHERE c.anulado = 0 AND p.fecha <= :hasta""",
    )
    fun observarTotalHasta(hasta: LocalDate): Flow<Long>

    @Query(
        """SELECT COALESCE(SUM(p.montoCentavos), 0) FROM pago p
           INNER JOIN compromiso c ON c.id = p.compromisoId
           WHERE c.prestamoId = :prestamoId AND c.anulado = 0""",
    )
    fun observarAbonadoPrestamo(prestamoId: Long): Flow<Long>

    @Query(
        """SELECT COALESCE(SUM(p.montoCentavos), 0) FROM pago p
           INNER JOIN compromiso c ON c.id = p.compromisoId
           WHERE c.prestamoId = :prestamoId AND c.anulado = 0""",
    )
    suspend fun totalAbonadoPrestamo(prestamoId: Long): Long

    @Query("SELECT * FROM pago WHERE id = :id")
    suspend fun obtener(id: Long): PagoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(pago: PagoEntity): Long

    @Update
    suspend fun actualizar(pago: PagoEntity)

    @Query("SELECT * FROM pago WHERE compromisoId = :compromisoId ORDER BY fecha DESC, id DESC LIMIT 1")
    suspend fun ultimo(compromisoId: Long): PagoEntity?

    /** Solo para el check de pagado (desmarcar o deshacer un pago rápido); el resto del historial no se borra. */
    @Query("DELETE FROM pago WHERE id = :id AND compromisoId = :compromisoId")
    suspend fun eliminar(id: Long, compromisoId: Long): Int

    @Query("DELETE FROM pago WHERE id = :id")
    suspend fun eliminar(id: Long)
}

@Dao
interface GastoRecurrenteDao {
    @Query("SELECT * FROM gasto_recurrente ORDER BY estado, nombre")
    fun observarTodos(): Flow<List<GastoRecurrenteEntity>>

    @Query(
        """SELECT g.*, c.nombre AS categoriaNombre, c.icono AS categoriaIcono, b.nombre AS beneficiarioNombre
           FROM gasto_recurrente g
           INNER JOIN categoria c ON c.id = g.categoriaId
           LEFT JOIN beneficiario b ON b.id = g.beneficiarioId
           ORDER BY CASE g.estado WHEN 'ACTIVO' THEN 0 WHEN 'PAUSADO' THEN 1 ELSE 2 END, g.nombre""",
    )
    fun observarConDetalle(): Flow<List<GastoRecurrenteConDetalle>>

    @Query("SELECT * FROM gasto_recurrente WHERE estado = :estado")
    suspend fun obtenerPorEstado(estado: EstadoPlantilla = EstadoPlantilla.ACTIVO): List<GastoRecurrenteEntity>

    @Query("SELECT * FROM gasto_recurrente WHERE id = :id")
    suspend fun obtener(id: Long): GastoRecurrenteEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(plantilla: GastoRecurrenteEntity): Long

    @Update
    suspend fun actualizar(plantilla: GastoRecurrenteEntity)
}

@Dao
interface PrestamoDao {
    @Query(
        """SELECT p.*, b.nombre AS beneficiarioNombre, c.nombre AS categoriaNombre,
                  COALESCE((SELECT SUM(pg.montoCentavos) FROM pago pg
                            INNER JOIN compromiso co ON co.id = pg.compromisoId
                            WHERE co.prestamoId = p.id AND co.anulado = 0), 0) AS abonadoCentavos
           FROM prestamo p
           INNER JOIN beneficiario b ON b.id = p.beneficiarioId
           INNER JOIN categoria c ON c.id = p.categoriaId
           WHERE (:id IS NULL OR p.id = :id)
           ORDER BY CASE p.estado WHEN 'ACTIVO' THEN 0 WHEN 'PAUSADO' THEN 1 ELSE 2 END, b.nombre""",
    )
    fun observarConDetalle(id: Long? = null): Flow<List<PrestamoConDetalle>>

    @Query("SELECT * FROM prestamo ORDER BY estado, descripcion")
    fun observarTodos(): Flow<List<PrestamoEntity>>

    @Query("SELECT * FROM prestamo WHERE estado = :estado")
    suspend fun obtenerPorEstado(estado: EstadoPrestamo = EstadoPrestamo.ACTIVO): List<PrestamoEntity>

    @Query("SELECT * FROM prestamo WHERE id = :id")
    suspend fun obtener(id: Long): PrestamoEntity?

    @Query("SELECT * FROM prestamo WHERE id = :id")
    fun observar(id: Long): Flow<PrestamoEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(prestamo: PrestamoEntity): Long

    @Update
    suspend fun actualizar(prestamo: PrestamoEntity)
}
