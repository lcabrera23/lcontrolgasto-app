package com.lcontrol.finanzas.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.domain.model.TipoCategoria
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoriaDao {
    @Query("SELECT * FROM categoria WHERE tipo = :tipo AND (activa = 1 OR :incluirInactivas) ORDER BY nombre")
    fun observarPorTipo(tipo: TipoCategoria, incluirInactivas: Boolean = false): Flow<List<CategoriaEntity>>

    @Query("SELECT * FROM categoria WHERE id = :id")
    suspend fun obtener(id: Long): CategoriaEntity?

    @Query("SELECT COUNT(*) FROM categoria")
    suspend fun contar(): Int

    @Query("SELECT * FROM categoria WHERE tipo = :tipo AND nombre = :nombre COLLATE NOCASE LIMIT 1")
    suspend fun buscarPorNombre(tipo: TipoCategoria, nombre: String): CategoriaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(categoria: CategoriaEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(categorias: List<CategoriaEntity>): List<Long>

    @Update
    suspend fun actualizar(categoria: CategoriaEntity)

    /** true si alguna tabla la referencia: entonces solo se puede desactivar, no borrar. */
    @Query(
        """SELECT EXISTS(SELECT 1 FROM compromiso WHERE categoriaId = :id)
           OR EXISTS(SELECT 1 FROM ingreso WHERE categoriaId = :id)
           OR EXISTS(SELECT 1 FROM gasto_recurrente WHERE categoriaId = :id)
           OR EXISTS(SELECT 1 FROM ingreso_recurrente WHERE categoriaId = :id)
           OR EXISTS(SELECT 1 FROM prestamo WHERE categoriaId = :id)""",
    )
    suspend fun estaEnUso(id: Long): Boolean

    @Query("DELETE FROM categoria WHERE id = :id")
    suspend fun eliminar(id: Long)
}

@Dao
interface BeneficiarioDao {
    @Query("SELECT * FROM beneficiario WHERE (activo = 1 OR :incluirInactivos) ORDER BY nombre")
    fun observarTodos(incluirInactivos: Boolean = false): Flow<List<BeneficiarioEntity>>

    @Query("SELECT * FROM beneficiario WHERE id = :id")
    suspend fun obtener(id: Long): BeneficiarioEntity?

    @Query("SELECT * FROM beneficiario WHERE nombre = :nombre COLLATE NOCASE LIMIT 1")
    suspend fun buscarPorNombre(nombre: String): BeneficiarioEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(beneficiario: BeneficiarioEntity): Long

    @Update
    suspend fun actualizar(beneficiario: BeneficiarioEntity)

    @Query(
        """SELECT EXISTS(SELECT 1 FROM compromiso WHERE beneficiarioId = :id)
           OR EXISTS(SELECT 1 FROM gasto_recurrente WHERE beneficiarioId = :id)
           OR EXISTS(SELECT 1 FROM prestamo WHERE beneficiarioId = :id)""",
    )
    suspend fun estaEnUso(id: Long): Boolean

    @Query("DELETE FROM beneficiario WHERE id = :id")
    suspend fun eliminar(id: Long)
}
