package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.core.fecha.nombreLargo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * Resumen estructurado que recibe el asistente remoto. Solo agregados, métricas ya calculadas
 * y los mayores gastos (concepto + categoría). Nunca beneficiarios, teléfonos ni observaciones.
 */

@Serializable data class CtxMonto(val nombre: String, val monto: String, val porcentaje: Int? = null, val promedio3Meses: String? = null, val variacion: Int? = null)
@Serializable data class CtxMes(val mes: String, val monto: String)
@Serializable data class CtxCompromiso(val concepto: String, val categoria: String, val monto: String, val saldo: String, val vence: String, val estado: String)

@Serializable data class CtxIngresos(
    val recibidos: String,
    val esperados: String,
    val noRecibidos: String,
    val recurrentesRecibidos: String,
    val extraordinariosRecibidos: String,
    val porCategoria: List<CtxMonto>,
    val recibidosPorMes: List<CtxMes>,
    val variacionVsPromedio3Meses: Int?,
    val regularidadCoefVariacion: Int?,
)

@Serializable data class CtxGastos(
    val compromisosDelMes: String,
    val fijos: String,
    val variables: String,
    val eventuales: String,
    val cuotasPrestamos: String,
    val promedio3MesesPrevios: String?,
    val variacionVsPromedio: Int?,
    val porCategoria: List<CtxMonto>,
    val categoriasEnAumento: List<String>,
    val mayores: List<CtxCompromiso>,
    val porMes: List<CtxMes>,
)

@Serializable data class CtxCompromisos(
    val pagosRealizadosEnElMes: String,
    val pagadoTotalmente: String,
    val pendienteSinAbonos: String,
    val pendienteConAbonos: String,
    val vencido: String,
    val totalPorPagar: String,
    val cantidadPorPagar: Int,
    val cantidadVencidos: Int,
    val balanceReal: String,
    val balanceDespuesDeCompromisos: String,
    val disponibleAcumulado: String,
    val proximos7Dias: List<CtxCompromiso>,
    val vencidos: List<CtxCompromiso>,
)

@Serializable data class CtxPrestamo(val nombre: String, val cuota: String, val frecuencia: String, val montoInicial: String?, val abonado: String, val saldo: String?, val proximaCuota: String?, val cuotasEsteMes: String)

@Serializable data class CtxPrestamos(val activos: List<CtxPrestamo>, val saldoConocido: String, val abonadoTotal: String, val cuotasDelMes: String, val sinMontoInicial: Int)

@Serializable data class CtxMetricas(
    val porcentajeIngresosComprometidos: Int?,
    val porcentajeGastoSobreRecibido: Int?,
    val margenEstimadoProyeccion: String,
    val tasaAhorroEstimadaProyeccion: Int?,
    val porcentajeCargaPrestamos: Int?,
    val porcentajeVencidoSobreIngresos: Int?,
)

@Serializable data class CtxEvaluacion(val indiceOrientativo: Int?, val clasificacion: String?, val indicadores: List<String>, val limitaciones: List<String>)

@Serializable
data class ContextoFinanciero(
    val moneda: String = "Peso dominicano (RD$)",
    val hoy: String,
    val mesAnalizado: String,
    val ingresos: CtxIngresos,
    val gastos: CtxGastos,
    val compromisos: CtxCompromisos,
    val prestamos: CtxPrestamos,
    val metricas: CtxMetricas,
    val evaluacion: CtxEvaluacion,
    val recomendacionesCalculadas: List<Recomendacion>,
    val definiciones: List<String> = DEFINICIONES,
) {
    fun aJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        val JSON = Json { encodeDefaults = true; explicitNulls = false }

        val DEFINICIONES = listOf(
            "recibidos: ingresos confirmados; esperados: ingresos que aún no llegan (no son dinero disponible).",
            "compromisosDelMes: gastos que vencen en el mes, pagados o no; pagosRealizadosEnElMes: dinero que ya salió.",
            "balanceReal = recibidos − pagos realizados del mes; balanceDespuesDeCompromisos = balanceReal − totalPorPagar.",
            "margenEstimadoProyeccion = (recibidos + esperados) − compromisosDelMes: es una proyección.",
            "En préstamos, cuota es el pago periódico y saldo es lo que aún se debe; saldo null = sin monto inicial registrado.",
            "Porcentajes enteros (0–100). variacion = % frente al promedio de los 3 meses previos.",
        )
    }
}

/** Arma el resumen para el asistente a partir del análisis determinista. */
object ConstructorContexto {

    const val MAXIMO_TEXTO = 60
    private const val MAXIMO_LISTA = 10

    fun construir(a: AnalisisFinanciero, e: Evaluacion, recomendaciones: List<Recomendacion>): ContextoFinanciero {
        fun m(d: Dinero) = d.formatear()
        fun compromiso(c: CompromisoResumido) = CtxCompromiso(
            concepto = limpiar(c.descripcion), categoria = limpiar(c.categoria), monto = m(c.monto), saldo = m(c.saldo),
            vence = c.vencimiento.formatoCorto(), estado = c.estado.etiqueta,
        )
        fun categoria(c: MontoCategoria) = CtxMonto(limpiar(c.categoria), m(c.monto), c.porcentajeDelTotal, c.promedioPrevio?.let(::m), c.variacion)
        val r = a.compromisos.resumen
        return ContextoFinanciero(
            hoy = a.hoy.formatoCorto(),
            mesAnalizado = a.mes.nombreLargo(),
            ingresos = with(a.ingresos) {
                CtxIngresos(
                    m(recibidos), m(esperados), m(omitidos), m(recurrentesRecibidos), m(extraordinariosRecibidos),
                    porCategoria.take(MAXIMO_LISTA).map(::categoria),
                    serie.map { CtxMes(it.mes.toString(), m(it.monto)) },
                    variacion, coeficienteVariacion,
                )
            },
            gastos = with(a.gastos) {
                CtxGastos(
                    m(totalMes), m(fijos), m(variables), m(eventuales), m(cuotasPrestamos), promedioPrevio?.let(::m), variacion,
                    porCategoria.take(MAXIMO_LISTA).map(::categoria),
                    categoriasEnAumento.map { limpiar(it.categoria) },
                    mayores.take(MAXIMO_LISTA).map(::compromiso),
                    serie.map { CtxMes(it.mes.toString(), m(it.monto)) },
                )
            },
            compromisos = CtxCompromisos(
                m(r.pagosRealizados), m(r.totalPagado), m(r.totalPendiente), m(r.totalParcial), m(r.totalVencido),
                m(r.compromisosPendientes), r.cantidadPendientes, r.cantidadVencidos, m(r.balanceReal),
                m(r.balanceDespuesCompromisos), m(r.disponibleAcumulado),
                a.compromisos.proximos.take(MAXIMO_LISTA).map(::compromiso),
                a.compromisos.vencidos.take(MAXIMO_LISTA).map(::compromiso),
            ),
            prestamos = with(a.prestamos) {
                CtxPrestamos(
                    activos.take(MAXIMO_LISTA).map {
                        CtxPrestamo(
                            limpiar(it.descripcion), m(it.cuota), it.frecuencia.etiqueta, it.situacion.montoInicial?.let(::m),
                            m(it.situacion.abonado), it.situacion.saldo?.let(::m), it.proximoVencimiento?.formatoCorto(), m(it.cuotasDelMes),
                        )
                    },
                    m(saldoConocido), m(abonadoTotal), m(cuotasDelMes), sinMontoInicial,
                )
            },
            metricas = with(a.metricas) {
                CtxMetricas(porcentajeComprometido, porcentajeGastoIngreso, m(margenEstimado), tasaAhorroEstimada, cargaDeuda, porcentajeVencido)
            },
            evaluacion = CtxEvaluacion(
                e.indice, e.clasificacion?.etiqueta,
                e.indicadores.map { "${it.nombre}: ${it.valor} → ${it.puntos}/${it.maximo} (${it.criterio})" },
                e.limitaciones,
            ),
            recomendacionesCalculadas = recomendaciones.map {
                it.copy(
                    titulo = limpiar(it.titulo, 120), situacion = limpiar(it.situacion, 400),
                    accion = limpiar(it.accion, 400), resultadoEstimado = it.resultadoEstimado?.let { r -> limpiar(r, 400) },
                )
            },
        )
    }

    /**
     * Los textos que escribe el usuario son DATOS: se recortan y se les quitan saltos de línea,
     * etiquetas y llaves para que no puedan imitar la estructura del mensaje.
     */
    fun limpiar(texto: String, maximo: Int = MAXIMO_TEXTO): String =
        texto.replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("[<>{}\\[\\]`]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maximo)
}
