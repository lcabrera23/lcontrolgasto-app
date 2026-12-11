package com.lcontrol.finanzas.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.lcontrol.finanzas.database.converters.Convertidores
import com.lcontrol.finanzas.database.dao.BeneficiarioDao
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.dao.CompromisoDao
import com.lcontrol.finanzas.database.dao.GastoRecurrenteDao
import com.lcontrol.finanzas.database.dao.IngresoDao
import com.lcontrol.finanzas.database.dao.IngresoRecurrenteDao
import com.lcontrol.finanzas.database.dao.PagoDao
import com.lcontrol.finanzas.database.dao.ReporteDao
import com.lcontrol.finanzas.database.dao.RespaldoDao
import com.lcontrol.finanzas.database.dao.PrestamoDao
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.IngresoEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.entities.PrestamoEntity
import com.lcontrol.finanzas.database.views.CompromisoDetalleView

/**
 * Única fuente de verdad de los datos financieros. Archivo en el almacenamiento privado de la app,
 * cifrado con SQLCipher (ver DatabaseModule). Los cambios de esquema requieren migración explícita.
 */
@Database(
    entities = [
        CategoriaEntity::class,
        BeneficiarioEntity::class,
        IngresoRecurrenteEntity::class,
        IngresoEntity::class,
        GastoRecurrenteEntity::class,
        PrestamoEntity::class,
        CompromisoEntity::class,
        PagoEntity::class,
    ],
    views = [CompromisoDetalleView::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Convertidores::class)
abstract class LControlDatabase : RoomDatabase() {
    abstract fun categoriaDao(): CategoriaDao
    abstract fun beneficiarioDao(): BeneficiarioDao
    abstract fun ingresoDao(): IngresoDao
    abstract fun ingresoRecurrenteDao(): IngresoRecurrenteDao
    abstract fun gastoRecurrenteDao(): GastoRecurrenteDao
    abstract fun prestamoDao(): PrestamoDao
    abstract fun compromisoDao(): CompromisoDao
    abstract fun pagoDao(): PagoDao
    abstract fun reporteDao(): ReporteDao
    abstract fun respaldoDao(): RespaldoDao

    companion object {
        const val NOMBRE_ARCHIVO = "lcontrol.db"
    }
}
