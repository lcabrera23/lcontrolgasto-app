package com.lcontrol.finanzas.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lcontrol.finanzas.database.entities.IngresoEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface IngresoDao {
    @Query("SELECT * FROM ingreso WHERE fechaRecepcion BETWEEN :desde AND :hasta ORDER BY fechaRecepcion DESC, id DESC")
    fun observarEntre(desde: LocalDate, hasta: LocalDate): Flow<List<IngresoEntity>>

    @Query("SELECT * FROM ingreso WHERE id = :id")
    suspend fun obtener(id: Long): IngresoEntity?

    /** Solo ingresos efectivamente RECIBIDOS cuentan en balances. */
    @Query("SELECT COALESCE(SUM(montoCentavos), 0) FROM ingreso WHERE estado = 'RECIBIDO' AND fechaRecepcion BETWEEN :desde AND :hasta")
    fun observarRecibidosEntre(desde: LocalDate, hasta: LocalDate): Flow<Long>

    @Query("SELECT COALESCE(SUM(montoCentavos), 0) FROM ingreso WHERE estado = 'RECIBIDO' AND fechaRecepcion <= :hasta")
    fun observarRecibidosHasta(hasta: LocalDate): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(ingreso: IngresoEntity): Long

    /** Generados por plantilla: el índice único de claveGeneracion evita duplicados. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarGenerados(ingresos: List<IngresoEntity>): List<Long>

    @Update
    suspend fun actualizar(ingreso: IngresoEntity)

    @Query("DELETE FROM ingreso WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT MAX(fechaRecepcion) FROM ingreso WHERE ingresoRecurrenteId = :plantillaId")
    suspend fun ultimaFechaGenerada(plantillaId: Long): LocalDate?
}

@Dao
interface IngresoRecurrenteDao {
    @Query("SELECT * FROM ingreso_recurrente ORDER BY estado, descripcion")
    fun observarTodos(): Flow<List<IngresoRecurrenteEntity>>

    @Query("SELECT * FROM ingreso_recurrente WHERE estado = :estado")
    suspend fun obtenerPorEstado(estado: EstadoPlantilla = EstadoPlantilla.ACTIVO): List<IngresoRecurrenteEntity>

    @Query("SELECT * FROM ingreso_recurrente WHERE id = :id")
    suspend fun obtener(id: Long): IngresoRecurrenteEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(plantilla: IngresoRecurrenteEntity): Long

    @Update
    suspend fun actualizar(plantilla: IngresoRecurrenteEntity)
}
