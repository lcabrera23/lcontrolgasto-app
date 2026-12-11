package com.lcontrol.finanzas.database

import android.content.Context
import androidx.room.Room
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun proveerBaseDatos(
        @ApplicationContext context: Context,
        proveedorClave: ProveedorClaveBaseDatos,
    ): LControlDatabase {
        System.loadLibrary("sqlcipher")
        val fabrica = SupportOpenHelperFactory(proveedorClave.obtenerClave())
        return Room.databaseBuilder(context, LControlDatabase::class.java, LControlDatabase.NOMBRE_ARCHIVO)
            .openHelperFactory(fabrica)
            .build()
    }

    @Provides fun categoriaDao(db: LControlDatabase): CategoriaDao = db.categoriaDao()
    @Provides fun beneficiarioDao(db: LControlDatabase): BeneficiarioDao = db.beneficiarioDao()
    @Provides fun ingresoDao(db: LControlDatabase): IngresoDao = db.ingresoDao()
    @Provides fun ingresoRecurrenteDao(db: LControlDatabase): IngresoRecurrenteDao = db.ingresoRecurrenteDao()
    @Provides fun gastoRecurrenteDao(db: LControlDatabase): GastoRecurrenteDao = db.gastoRecurrenteDao()
    @Provides fun prestamoDao(db: LControlDatabase): PrestamoDao = db.prestamoDao()
    @Provides fun compromisoDao(db: LControlDatabase): CompromisoDao = db.compromisoDao()
    @Provides fun pagoDao(db: LControlDatabase): PagoDao = db.pagoDao()
    @Provides fun reporteDao(db: LControlDatabase): ReporteDao = db.reporteDao()
    @Provides fun respaldoDao(db: LControlDatabase): RespaldoDao = db.respaldoDao()
}
