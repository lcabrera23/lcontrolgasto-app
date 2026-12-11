package com.lcontrol.finanzas.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.IngresoEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.entities.PrestamoEntity
import com.lcontrol.finanzas.database.views.CompromisoDetalleView

/** Lectura y reemplazo completo de todas las tablas, solo para respaldo y restauración. */
@Dao
interface RespaldoDao {
    @Query("SELECT * FROM categoria ORDER BY id") suspend fun categorias(): List<CategoriaEntity>
    @Query("SELECT * FROM beneficiario ORDER BY id") suspend fun beneficiarios(): List<BeneficiarioEntity>
    @Query("SELECT * FROM ingreso_recurrente ORDER BY id") suspend fun ingresosRecurrentes(): List<IngresoRecurrenteEntity>
    @Query("SELECT * FROM ingreso ORDER BY id") suspend fun ingresos(): List<IngresoEntity>
    @Query("SELECT * FROM gasto_recurrente ORDER BY id") suspend fun gastosRecurrentes(): List<GastoRecurrenteEntity>
    @Query("SELECT * FROM prestamo ORDER BY id") suspend fun prestamos(): List<PrestamoEntity>
    @Query("SELECT * FROM compromiso ORDER BY id") suspend fun compromisos(): List<CompromisoEntity>
    @Query("SELECT * FROM pago ORDER BY id") suspend fun pagos(): List<PagoEntity>
    @Query("SELECT * FROM v_compromiso_detalle ORDER BY id") suspend fun compromisosDetalle(): List<CompromisoDetalleView>

    // Borrado en orden inverso a las dependencias (las FK son RESTRICT).
    @Query("DELETE FROM pago") suspend fun borrarPagos()
    @Query("DELETE FROM compromiso") suspend fun borrarCompromisos()
    @Query("DELETE FROM ingreso") suspend fun borrarIngresos()
    @Query("DELETE FROM prestamo") suspend fun borrarPrestamos()
    @Query("DELETE FROM gasto_recurrente") suspend fun borrarGastosRecurrentes()
    @Query("DELETE FROM ingreso_recurrente") suspend fun borrarIngresosRecurrentes()
    @Query("DELETE FROM beneficiario") suspend fun borrarBeneficiarios()
    @Query("DELETE FROM categoria") suspend fun borrarCategorias()

    @Insert suspend fun insertarCategorias(l: List<CategoriaEntity>)
    @Insert suspend fun insertarBeneficiarios(l: List<BeneficiarioEntity>)
    @Insert suspend fun insertarIngresosRecurrentes(l: List<IngresoRecurrenteEntity>)
    @Insert suspend fun insertarIngresos(l: List<IngresoEntity>)
    @Insert suspend fun insertarGastosRecurrentes(l: List<GastoRecurrenteEntity>)
    @Insert suspend fun insertarPrestamos(l: List<PrestamoEntity>)
    @Insert suspend fun insertarCompromisos(l: List<CompromisoEntity>)
    @Insert suspend fun insertarPagos(l: List<PagoEntity>)
}
