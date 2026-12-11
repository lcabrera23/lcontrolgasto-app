package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.RelojSistema
import com.lcontrol.finanzas.data.preferences.PreferenciasDataStore
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import com.lcontrol.finanzas.domain.repository.PagoRepositorio
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import com.lcontrol.finanzas.domain.repository.ReporteRepositorio
import com.lcontrol.finanzas.domain.repository.RespaldoRepositorio
import com.lcontrol.finanzas.data.backup.RespaldoRepositorioImpl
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
    @Binds abstract fun categorias(impl: CategoriaRepositorioImpl): CategoriaRepositorio
    @Binds abstract fun beneficiarios(impl: BeneficiarioRepositorioImpl): BeneficiarioRepositorio
    @Binds abstract fun ingresos(impl: IngresoRepositorioImpl): IngresoRepositorio
    @Binds abstract fun gastos(impl: GastoRepositorioImpl): GastoRepositorio
    @Binds abstract fun gastosRecurrentes(impl: GastoRecurrenteRepositorioImpl): GastoRecurrenteRepositorio
    @Binds abstract fun pagos(impl: PagoRepositorioImpl): PagoRepositorio
    @Binds abstract fun prestamos(impl: PrestamoRepositorioImpl): PrestamoRepositorio
    @Binds abstract fun reportes(impl: ReporteRepositorioImpl): ReporteRepositorio
    @Binds abstract fun respaldo(impl: RespaldoRepositorioImpl): RespaldoRepositorio
}
