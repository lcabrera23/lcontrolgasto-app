package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.domain.model.EstadoCompromiso
import kotlinx.serialization.Serializable

/** Recomendación accionable. [resultadoEstimado] siempre es una proyección. */
@Serializable
data class Recomendacion(
    val titulo: String,
    val situacion: String = "",
    val accion: String,
    val resultadoEstimado: String? = null,
    /** 1 = más urgente. */
    val prioridad: Int = 3,
)

/**
 * Recomendaciones por reglas sobre el análisis determinista. Cada una cita cifras reales
 * y marca como proyección lo que no está confirmado.
 */
object GeneradorRecomendaciones {

    const val UMBRAL_COMPROMETIDO = 50
    const val UMBRAL_DEPENDENCIA = 80
    const val UMBRAL_CARGA_DEUDA = 30
    /** Parte del margen estimado sugerida como meta de ahorro. */
    const val PORCENTAJE_META_AHORRO = 30

    fun generar(a: AnalisisFinanciero): List<Recomendacion> = buildList {
        val r = a.compromisos.resumen
        val m = a.metricas
        val previsto = a.ingresos.totalPrevisto

        if (a.compromisos.vencidos.isNotEmpty()) {
            val primero = a.compromisos.vencidos.first()
            add(
                Recomendacion(
                    titulo = "Ponte al día con los pagos vencidos",
                    situacion = "Tienes ${r.cantidadVencidos} compromiso(s) vencido(s) por ${r.totalVencido.formatear()}. " +
                        "El más antiguo es \"${primero.descripcion}\" (${primero.saldo.formatear()}, venció el ${primero.vencimiento.formatoCorto()}).",
                    accion = "Paga primero los vencidos más antiguos y, después, los que vencen en los próximos 7 días.",
                    resultadoEstimado = "Al saldarlos, tu saldo vencido bajaría a RD$ 0.00.",
                    prioridad = 1,
                ),
            )
        }

        val proximos = a.compromisos.proximos.filter { it.estado != EstadoCompromiso.VENCIDO }
        if (proximos.isNotEmpty()) {
            val total = proximos.fold(Dinero.CERO) { acc, c -> acc + c.saldo }
            add(
                Recomendacion(
                    titulo = "Reserva dinero para lo que vence esta semana",
                    situacion = "En los próximos 7 días vencen ${proximos.size} pago(s) por ${total.formatear()}; " +
                        "el primero es \"${proximos.first().descripcion}\" el ${proximos.first().vencimiento.formatoCorto()}.",
                    accion = "Separa ese monto antes de hacer gastos no planificados.",
                    prioridad = 2,
                ),
            )
        }

        val comprometido = m.porcentajeComprometido
        if (comprometido != null && comprometido > UMBRAL_COMPROMETIDO) {
            add(
                Recomendacion(
                    titulo = "Tus compromisos consumen gran parte de tus ingresos",
                    situacion = "Este mes tienes ${a.gastos.totalMes.formatear()} en compromisos frente a ${previsto.formatear()} " +
                        "de ingresos previstos: $comprometido %.",
                    accion = "Revisa los gastos variables y eventuales (${(a.gastos.variables + a.gastos.eventuales).formatear()}) " +
                        "y evita sumar nuevos compromisos fijos hasta bajar de $UMBRAL_COMPROMETIDO %.",
                    resultadoEstimado = "Bajar al $UMBRAL_COMPROMETIDO % liberaría unos " +
                        "${(a.gastos.totalMes - Porcentajes.aplicar(previsto, UMBRAL_COMPROMETIDO)).formatear()} al mes (proyección).",
                    prioridad = 2,
                ),
            )
        }

        a.gastos.categoriasEnAumento.take(2).forEach { c ->
            val promedio = c.promedioPrevio ?: return@forEach
            add(
                Recomendacion(
                    titulo = "Aumentó el gasto en ${c.categoria}",
                    situacion = "Este mes registras ${c.monto.formatear()} en ${c.categoria}, ${c.variacion} % más que tu promedio " +
                        "de los últimos 3 meses (${promedio.formatear()}).",
                    accion = "Fija un tope mensual de ${promedio.formatear()} para ${c.categoria} y revisa las compras no planificadas.",
                    resultadoEstimado = "Volver a tu promedio ahorraría ${(c.monto - promedio).formatear()} al mes (proyección).",
                    prioridad = 3,
                ),
            )
        }

        val carga = m.cargaDeuda
        if (carga != null && carga > UMBRAL_CARGA_DEUDA) {
            add(
                Recomendacion(
                    titulo = "Los préstamos pesan sobre tu presupuesto",
                    situacion = "Las cuotas de préstamos del mes suman ${a.prestamos.cuotasDelMes.formatear()}: $carga % de tus ingresos previstos.",
                    accion = "Evita tomar nuevos préstamos y, si te sobra dinero, abona primero al préstamo con menor saldo para liberar esa cuota.",
                    prioridad = 3,
                ),
            )
        }

        val dependencia = a.ingresos.dependenciaFuentePrincipal
        if (dependencia != null && dependencia >= UMBRAL_DEPENDENCIA && a.ingresos.porCategoria.isNotEmpty()) {
            add(
                Recomendacion(
                    titulo = "Dependes de una sola fuente de ingresos",
                    situacion = "El $dependencia % de tus ingresos del mes proviene de \"${a.ingresos.fuentePrincipal}\".",
                    accion = "Construye un fondo de emergencia antes de asumir nuevos compromisos; te protege si esa fuente se retrasa.",
                    prioridad = 4,
                ),
            )
        }

        val margen = m.margenEstimado
        if (margen.esPositivo && previsto.esPositivo) {
            val meta = redondearACien(Porcentajes.aplicar(margen, PORCENTAJE_META_AHORRO))
            if (meta.esPositivo) {
                add(
                    Recomendacion(
                        titulo = "Puedes empezar a ahorrar",
                        situacion = "Tu margen estimado del mes es ${margen.formatear()} (ingresos previstos menos compromisos; es una proyección).",
                        accion = "Aparta ${meta.formatear()} apenas recibas tus ingresos, antes de gastar.",
                        resultadoEstimado = "En 12 meses serían ${(meta * 12).formatear()} si mantienes el ritmo (proyección).",
                        prioridad = 4,
                    ),
                )
            }
        } else if (margen.esNegativo) {
            add(
                Recomendacion(
                    titulo = "Este mes tus compromisos superan tus ingresos",
                    situacion = "Faltan ${(-margen).formatear()} para cubrir los compromisos del mes con los ingresos previstos.",
                    accion = "Prioriza los pagos por fecha de vencimiento y pospone los gastos eventuales que no sean necesarios.",
                    prioridad = 1,
                ),
            )
        }
    }.sortedBy { it.prioridad }

    /** Redondea hacia abajo a centenas de peso para metas fáciles de recordar. */
    private fun redondearACien(d: Dinero): Dinero = Dinero(d.centavos / 10_000 * 10_000)
}
