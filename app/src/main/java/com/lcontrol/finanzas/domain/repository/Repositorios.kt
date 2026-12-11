package com.lcontrol.finanzas.domain.repository

import com.lcontrol.finanzas.domain.calculo.ResumenFinanciero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.ConfigRecordatorios
import com.lcontrol.finanzas.domain.model.ConfigSeguridad
import com.lcontrol.finanzas.domain.model.DatosPin
import com.lcontrol.finanzas.domain.model.ModoTema
import kotlinx.coroutines.flow.Flow
import com.lcontrol.finanzas.domain.calculo.ReporteFinanciero
import java.time.LocalDate
import java.time.YearMonth

interface ResumenRepositorio {
    /** Indicadores del mes; se recalculan solos ante cualquier cambio en ingresos, compromisos o pagos. */
    fun observarResumen(mes: YearMonth): Flow<ResumenFinanciero>

    /** Compromisos que vencen en el mes, con su estado calculado. */
    fun observarCompromisos(mes: YearMonth): Flow<List<CompromisoDetalle>>

    /** Compromisos con saldo que vencen entre [desde] y [hasta] (próximos vencimientos). */
    fun observarPorVencer(desde: LocalDate, hasta: LocalDate): Flow<List<CompromisoDetalle>>

    /** Compromisos de meses anteriores a [mes] que aún tienen saldo. */
    fun observarAtrasados(mes: YearMonth): Flow<List<CompromisoDetalle>>
}

interface ReporteRepositorio {
    /** Reporte de [desde]..[hasta] (mes o año) con la serie de 12 meses que termina en [hasta]. */
    fun observar(desde: YearMonth, hasta: YearMonth): Flow<ReporteFinanciero>
}

interface PreferenciasRepositorio {
    val modoTema: Flow<ModoTema>
    suspend fun guardarModoTema(modo: ModoTema)

    val recordatorios: Flow<ConfigRecordatorios>
    suspend fun guardarRecordatorios(config: ConfigRecordatorios)

    /** Último día en que se mostraron avisos, para no repetirlos el mismo día. */
    suspend fun ultimoAviso(): LocalDate?
    suspend fun guardarUltimoAviso(fecha: LocalDate)

    /** Fecha del último respaldo creado, para recordar hacer uno si pasan más de 30 días. */
    val ultimoRespaldo: Flow<LocalDate?>
    suspend fun guardarUltimoRespaldo(fecha: LocalDate)

    val seguridad: Flow<ConfigSeguridad>
    suspend fun guardarSeguridad(config: ConfigSeguridad)
    suspend fun pin(): DatosPin?
    /** null quita el PIN (y con él la huella). */
    suspend fun guardarPin(datos: DatosPin?)

    /** null mientras carga; false la primera vez que se abre la app. */
    val asistenteVisto: Flow<Boolean>
    suspend fun marcarAsistenteVisto()

    /** Momento (epoch ms) de la última búsqueda de actualización, para buscar como mucho una vez al día. */
    suspend fun ultimaVerificacion(): Long?
    suspend fun guardarUltimaVerificacion(millis: Long)
}
