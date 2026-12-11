package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.RelojSistema
import com.lcontrol.finanzas.data.preferences.PreferenciasDataStore
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositorioModule {
    @Binds abstract fun reloj(impl: RelojSistema): Reloj
    @Binds abstract fun preferencias(impl: PreferenciasDataStore): PreferenciasRepositorio
    @Binds abstract fun resumen(impl: ResumenRepositorioImpl): ResumenRepositorio
}
