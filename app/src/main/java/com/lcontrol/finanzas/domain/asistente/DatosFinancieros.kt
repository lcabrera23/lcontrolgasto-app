package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoIngreso
import java.time.LocalDate
import java.time.YearMonth

/*
 * Datos de entrada de LControl AI, leídos frescos de Room en cada consulta (solo lectura).
 * Por diseño NO incluyen beneficiarios, teléfonos ni observaciones: lo que no entra aquí
 * no puede terminar en el análisis ni en el resumen que se envía al asistente.
 */

data class IngresoParaAnalisis(
    val descripcion: String,
    val categoria: String,
    val monto: Dinero,
    val fecha: LocalDate,
    val tipo: TipoIngreso,
    val estado: EstadoIngreso,
)

data class CompromisoParaAnalisis(
    val id: Long,
    val descripcion: String,
    val categoria: String,
    val monto: Dinero,
    val pagado: Dinero,
    val vencimiento: LocalDate,
    val origen: OrigenCompromiso,
    val tipoGasto: TipoGasto,
    val prestamoId: Long? = null,
)

data class PrestamoParaAnalisis(
    val id: Long,
    val descripcion: String,
    val cuota: Dinero,
    val frecuencia: Frecuencia,
    val montoInicial: Dinero?,
    val abonado: Dinero,
    val estado: EstadoPrestamo,
    /** Próxima cuota con saldo, si existe. */
    val proximoVencimiento: LocalDate?,
)

data class DatosFinancieros(
    /** Mes analizado. */
    val mes: YearMonth,
    val hoy: LocalDate,
    /** Ingresos desde [mes] − 6 meses hasta el final de [mes]. */
    val ingresos: List<IngresoParaAnalisis>,
    /** Compromisos no anulados que vencen desde [mes] − 6 meses hasta el final de [mes]. */
    val compromisos: List<CompromisoParaAnalisis>,
    /** Compromisos de meses anteriores a [mes] que aún tienen saldo. */
    val atrasados: List<CompromisoParaAnalisis>,
    val prestamos: List<PrestamoParaAnalisis>,
    /** Pagos con fecha dentro de [mes] (base caja). */
    val pagosRealizadosMes: Dinero,
    val ingresosRecibidosAcumulados: Dinero,
    val pagosRealizadosAcumulados: Dinero,
)
