package com.lcontrol.finanzas.data.asistente

import android.content.Context
import androidx.room.Room
import com.lcontrol.finanzas.database.ProveedorClaveBaseDatos
import com.lcontrol.finanzas.database.asistente.AsistenteDatabase
import com.lcontrol.finanzas.database.asistente.ConversacionDao
import com.lcontrol.finanzas.domain.asistente.ConversacionRepositorio
import com.lcontrol.finanzas.domain.asistente.PreferenciasAsistente
import com.lcontrol.finanzas.domain.asistente.ServicioAsistenteRemoto
import com.lcontrol.finanzas.domain.repository.LecturaFinancieraRepositorio
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

/** Dependencias de LControl AI. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AsistenteModule {
    @Binds abstract fun lecturaFinanciera(impl: LecturaFinancieraRepositorioImpl): LecturaFinancieraRepositorio
    @Binds abstract fun conversaciones(impl: ConversacionRepositorioImpl): ConversacionRepositorio
    @Binds abstract fun preferencias(impl: PreferenciasAsistenteDataStore): PreferenciasAsistente
    @Binds abstract fun servicioRemoto(impl: ClienteAsistenteRemoto): ServicioAsistenteRemoto
    @Binds abstract fun transporte(impl: TransporteHttpUrlConnection): TransporteHttp
    @Binds abstract fun almacenToken(impl: AlmacenTokenAsistente): AlmacenToken

    companion object {
        @Provides
        @Singleton
        fun baseDatosAsistente(
            @ApplicationContext context: Context,
            proveedorClave: ProveedorClaveBaseDatos,
        ): AsistenteDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, AsistenteDatabase::class.java, AsistenteDatabase.NOMBRE_ARCHIVO)
                .openHelperFactory(SupportOpenHelperFactory(proveedorClave.obtenerClave()))
                .build()
        }

        @Provides fun conversacionDao(db: AsistenteDatabase): ConversacionDao = db.conversacionDao()
    }
}
