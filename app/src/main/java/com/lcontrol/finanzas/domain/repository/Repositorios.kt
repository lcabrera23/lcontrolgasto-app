package com.lcontrol.finanzas.domain.repository

import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ModoTema
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

interface ResumenRepositorio {
    /** Indicadores del mes; se recalculan solos ante cualquier cambio en ingresos, compromisos o pagos. */
    fun observarResumen(mes: YearMonth): Flow<ResumenFinanciero>

    /** Compromisos que vencen en el mes, con su estado calculado. */
    fun observarCompromisos(mes: YearMonth): Flow<List<CompromisoDetalle>>
}

interface PreferenciasRepositorio {
    val modoTema: Flow<ModoTema>
    suspend fun guardarModoTema(modo: ModoTema)
}
