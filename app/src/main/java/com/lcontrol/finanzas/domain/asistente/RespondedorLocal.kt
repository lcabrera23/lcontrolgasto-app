package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.core.fecha.nombreLargo
import java.text.Normalizer

enum class Intencion {
    ANALISIS_GENERAL, MEJORAR, GASTOS_ALTOS, AHORRO, PRIORIDADES, DEUDAS, PENDIENTE, DISPONIBLE, INGRESOS, GASTADO,
    SALUDO, FUERA_DE_TEMA,
}

data class RespuestaAsistente(
    val texto: String,
    val recomendaciones: List<Recomendacion> = emptyList(),
    val fueraDeTema: Boolean = false,
)

/**
 * Respuestas sin IA generativa: intención por palabras clave + plantillas con cifras del análisis.
 * La interfaz las etiqueta como "Análisis local por reglas".
 */
object RespondedorLocal {

    const val MENSAJE_FUERA_DE_TEMA =
        "Soy LControl AI, tu asistente financiero personal. Mi función es ayudarte a administrar mejor tu dinero, " +
            "analizar tus ingresos, controlar tus gastos y tomar mejores decisiones financieras. " +
            "¿Qué aspecto de tus finanzas te gustaría revisar?"

    // Orden = prioridad cuando una pregunta coincide con varias intenciones.
    private val PALABRAS: List<Pair<Intencion, List<String>>> = listOf(
        Intencion.PRIORIDADES to listOf("priorizar", "prioridad", "primero pago", "que pago primero", "que pagos debo"),
        Intencion.DEUDAS to listOf("deuda", "prestamo", "cuota", "debo dinero", "endeud"),
        Intencion.AHORRO to listOf("ahorr", "guardar dinero", "reservar"),
        Intencion.GASTOS_ALTOS to listOf("gasto mas", "gasto mayor", "mayor gasto", "gasto mas elevado", "donde gasto", "en que gasto", "gastando", "gasto demasiado", "reducir", "categoria"),
        Intencion.DISPONIBLE to listOf("disponible", "me queda", "sobra", "tengo realmente", "despues de pagar"),
        Intencion.PENDIENTE to listOf("pendiente", "por pagar", "vence", "vencid", "comprometido", "compromiso"),
        Intencion.MEJORAR to listOf("mejorar", "que debo hacer", "consejo", "recomienda", "organizar", "sueldo", "salario", "decisiones"),
        Intencion.INGRESOS to listOf("ingreso", "cobr", "recib", "sueldo cobrado"),
        Intencion.GASTADO to listOf("cuanto he gastado", "cuanto gaste", "gastado", "gastos", "gasto"),
        Intencion.ANALISIS_GENERAL to listOf("analiza", "analisis", "como estoy", "como estan mis finanzas", "como van", "situacion", "resumen", "finanzas", "balance", "dinero", "presupuesto", "pago", "pagar"),
        Intencion.SALUDO to listOf("hola", "buenas", "gracias", "buenos dias", "buenas tardes", "buenas noches"),
    )

    fun normalizar(texto: String): String =
        Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[¿?¡!.,;:]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun detectar(pregunta: String): Intencion {
        val t = " ${normalizar(pregunta)} "
        return PALABRAS.firstOrNull { (_, claves) -> claves.any { t.contains(it) } }?.first ?: Intencion.FUERA_DE_TEMA
    }

    fun responder(pregunta: String, a: AnalisisFinanciero, evaluacion: Evaluacion): RespuestaAsistente {
        val recomendaciones = GeneradorRecomendaciones.generar(a)
        val intencion = detectar(pregunta)
        if (intencion == Intencion.FUERA_DE_TEMA) return RespuestaAsistente(MENSAJE_FUERA_DE_TEMA, fueraDeTema = true)
        if (intencion == Intencion.SALUDO) return RespuestaAsistente(bienvenida(a, evaluacion))
        if (a.sinMovimientos) {
            return RespuestaAsistente(
                "No encuentro ingresos ni gastos registrados en ${a.mes.nombreLargo()}. " +
                    "Registra tus ingresos y compromisos del mes para que pueda analizarlos.",
            )
        }
        return when (intencion) {
            Intencion.FUERA_DE_TEMA, Intencion.SALUDO -> error("ya atendido")
            Intencion.ANALISIS_GENERAL -> general(a, evaluacion, recomendaciones)
            Intencion.MEJORAR -> mejorar(a, recomendaciones)
            Intencion.GASTOS_ALTOS -> gastosAltos(a, recomendaciones)
            Intencion.GASTADO -> gastado(a)
            Intencion.AHORRO -> ahorro(a, recomendaciones)
            Intencion.PRIORIDADES -> prioridades(a)
            Intencion.DEUDAS -> deudas(a)
            Intencion.PENDIENTE -> pendiente(a)
            Intencion.DISPONIBLE -> disponible(a)
            Intencion.INGRESOS -> ingresos(a)
        }
    }

    fun bienvenida(a: AnalisisFinanciero, e: Evaluacion): String {
        if (a.sinMovimientos) {
            return "¡Hola! Soy LControl AI. Aún no veo movimientos en ${a.mes.nombreLargo()}. " +
                "Cuando registres ingresos y gastos podré analizarlos contigo."
        }
        val r = a.compromisos.resumen
        val estado = e.clasificacion?.let { " Según tus registros, el indicador orientativo marca: ${it.etiqueta.lowercase()} (${e.indice}/100)." } ?: ""
        return "¡Hola! Soy LControl AI. En ${a.mes.nombreLargo()} has recibido ${a.ingresos.recibidos.formatear()} " +
            "y tienes ${r.compromisosPendientes.formatear()} pendientes de pagar.$estado ¿Qué te gustaría revisar?"
    }

    private fun estructura(
        situacion: String,
        analisis: String,
        oportunidad: String? = null,
        recomendacion: String? = null,
        resultado: String? = null,
    ): String = buildString {
        append("**Situación actual:** ").append(situacion)
        append("\n\n**Análisis:** ").append(analisis)
        oportunidad?.let { append("\n\n**Oportunidad:** ").append(it) }
        recomendacion?.let { append("\n\n**Recomendación:** ").append(it) }
        resultado?.let { append("\n\n**Resultado estimado (proyección):** ").append(it) }
    }

    private fun general(a: AnalisisFinanciero, e: Evaluacion, recs: List<Recomendacion>): RespuestaAsistente {
        val r = a.compromisos.resumen
        val m = a.metricas
        val evaluacion = e.clasificacion?.let { "Indicador orientativo: ${it.etiqueta} (${e.indice}/100). " } ?: "No hay datos suficientes para el indicador orientativo. "
        val principal = recs.firstOrNull()
        return RespuestaAsistente(
            estructura(
                situacion = "En ${a.mes.nombreLargo()} recibiste ${a.ingresos.recibidos.formatear()}" +
                    (if (a.ingresos.esperados.esPositivo) " y esperas ${a.ingresos.esperados.formatear()} más" else "") +
                    ". Tus compromisos del mes suman ${a.gastos.totalMes.formatear()}; has pagado ${r.pagosRealizados.formatear()} " +
                    "y quedan ${r.compromisosPendientes.formatear()} pendientes" +
                    (if (r.totalVencido.esPositivo) " (de ellos ${r.totalVencido.formatear()} vencidos)" else "") + ".",
                analisis = evaluacion +
                    (m.porcentajeComprometido?.let { "Tienes comprometido el $it % de tus ingresos previstos. " } ?: "") +
                    "Tu balance real (recibido − pagado) es ${r.balanceReal.formatear()} y, después de cubrir lo pendiente, " +
                    "quedarían ${r.balanceDespuesCompromisos.formatear()}.",
                oportunidad = principal?.situacion,
                recomendacion = principal?.accion,
                resultado = principal?.resultadoEstimado,
            ),
            recs,
        )
    }

    private fun mejorar(a: AnalisisFinanciero, recs: List<Recomendacion>): RespuestaAsistente {
        if (recs.isEmpty()) {
            return RespuestaAsistente(
                "Con lo registrado no detecto problemas: no tienes pagos vencidos y tus compromisos están dentro de tus ingresos. " +
                    "Mantén el registro al día para que el análisis siga siendo fiable.",
            )
        }
        val texto = buildString {
            append("Estas son las mejoras más importantes según tus registros de ${a.mes.nombreLargo()}, en orden de prioridad:")
            recs.take(3).forEachIndexed { i, rec ->
                append("\n\n${i + 1}. **${rec.titulo}.** ${rec.situacion} ${rec.accion}")
                rec.resultadoEstimado?.let { append(" _${it}_") }
            }
        }
        return RespuestaAsistente(texto, recs)
    }

    private fun gastosAltos(a: AnalisisFinanciero, recs: List<Recomendacion>): RespuestaAsistente {
        val cats = a.gastos.porCategoria.take(3)
        val mayor = a.gastos.mayores.firstOrNull()
        val aumento = a.gastos.categoriasEnAumento.firstOrNull()
        return RespuestaAsistente(
            estructura(
                situacion = "Tus compromisos de ${a.mes.nombreLargo()} suman ${a.gastos.totalMes.formatear()}. " +
                    "Las categorías con más gasto son: " + cats.joinToString("; ") { "${it.categoria} ${it.monto.formatear()} (${it.porcentajeDelTotal} %)" } + "." +
                    (mayor?.let { " Tu gasto individual más alto es \"${it.descripcion}\" por ${it.monto.formatear()}." } ?: ""),
                analisis = "Fijos: ${a.gastos.fijos.formatear()} · variables: ${a.gastos.variables.formatear()} · eventuales: ${a.gastos.eventuales.formatear()}. " +
                    (a.gastos.variacion?.let { v -> "Frente a tu promedio de los 3 meses anteriores (${a.gastos.promedioPrevio?.formatear()}), el total ${if (v >= 0) "sube" else "baja"} ${kotlin.math.abs(v)} %." } ?: "Aún no hay meses anteriores para comparar."),
                oportunidad = aumento?.let { "${it.categoria} subió ${it.variacion} % sobre su promedio." }
                    ?: "Los gastos variables y eventuales son los más fáciles de ajustar.",
                recomendacion = recs.firstOrNull { it.titulo.startsWith("Aumentó") }?.accion
                    ?: "Revisa los gastos variables (${a.gastos.variables.formatear()}) y fija un tope mensual para la categoría más alta.",
                resultado = aumento?.promedioPrevio?.let { "Volver al promedio en ${aumento.categoria} liberaría ${(aumento.monto - it).formatear()} al mes." },
            ),
            recs.filter { it.titulo.startsWith("Aumentó") },
        )
    }

    private fun gastado(a: AnalisisFinanciero): RespuestaAsistente {
        val r = a.compromisos.resumen
        return RespuestaAsistente(
            estructura(
                situacion = "En ${a.mes.nombreLargo()} has pagado ${r.pagosRealizados.formatear()} (dinero que ya salió). " +
                    "El total de compromisos del mes es ${a.gastos.totalMes.formatear()}, de los cuales quedan ${(r.totalPendiente + r.totalParcial).formatear()} por pagar " +
                    "y ${r.totalVencido.formatear()} vencidos.",
                analisis = "Lo pagado es base caja (pagos con fecha de este mes); los compromisos son lo que vence en el mes, pagado o no.",
            ),
        )
    }

    private fun ahorro(a: AnalisisFinanciero, recs: List<Recomendacion>): RespuestaAsistente {
        val m = a.metricas
        val rec = recs.firstOrNull { it.titulo == "Puedes empezar a ahorrar" }
        return RespuestaAsistente(
            estructura(
                situacion = "Ingresos previstos del mes: ${a.ingresos.totalPrevisto.formatear()} (recibidos ${a.ingresos.recibidos.formatear()}" +
                    (if (a.ingresos.esperados.esPositivo) ", esperados ${a.ingresos.esperados.formatear()}" else "") + "). " +
                    "Compromisos del mes: ${a.gastos.totalMes.formatear()}.",
                analisis = "Margen estimado = ingresos previstos − compromisos = ${m.margenEstimado.formatear()}" +
                    (m.tasaAhorroEstimada?.let { " ($it % de tus ingresos)" } ?: "") + ". Es una proyección, no dinero disponible todavía.",
                oportunidad = if (m.margenEstimado.esPositivo) "Tienes margen para separar una parte antes de gastarla."
                else "Este mes no queda margen: primero hay que reducir compromisos.",
                recomendacion = rec?.accion ?: recs.firstOrNull()?.accion,
                resultado = rec?.resultadoEstimado,
            ),
            listOfNotNull(rec),
        )
    }

    private fun prioridades(a: AnalisisFinanciero): RespuestaAsistente {
        val vencidos = a.compromisos.vencidos
        val proximos = a.compromisos.proximos.filter { it !in vencidos }
        if (vencidos.isEmpty() && proximos.isEmpty()) {
            return RespuestaAsistente(
                "No tienes pagos vencidos ni pagos que venzan en los próximos 7 días. " +
                    "Tienes ${a.compromisos.resumen.compromisosPendientes.formatear()} pendientes en total este mes.",
            )
        }
        val texto = buildString {
            append("Orden sugerido según fechas de vencimiento registradas (no tengo datos de intereses o recargos):")
            var n = 1
            vencidos.take(5).forEach { append("\n\n$n. **${it.descripcion}** — ${it.saldo.formatear()}, venció el ${it.vencimiento.formatoCorto()}."); n++ }
            proximos.take(5).forEach { append("\n\n$n. **${it.descripcion}** — ${it.saldo.formatear()}, vence el ${it.vencimiento.formatoCorto()}."); n++ }
            val total = (vencidos.take(5) + proximos.take(5)).fold(Dinero.CERO) { acc, c -> acc + c.saldo }
            append("\n\nTotal de esta lista: ${total.formatear()}. Tu balance real del mes es ${a.compromisos.resumen.balanceReal.formatear()}.")
        }
        return RespuestaAsistente(texto)
    }

    private fun deudas(a: AnalisisFinanciero): RespuestaAsistente {
        val p = a.prestamos
        if (p.activos.isEmpty()) return RespuestaAsistente("No tienes préstamos activos registrados en LControl.")
        val texto = buildString {
            append("Tienes ${p.activos.size} préstamo(s) activo(s). Abonado en total: ${p.abonadoTotal.formatear()}")
            if (p.saldoConocido.esPositivo) append("; saldo pendiente conocido: ${p.saldoConocido.formatear()}")
            append(". Cuotas que vencen este mes: ${p.cuotasDelMes.formatear()}")
            a.metricas.cargaDeuda?.let { append(" ($it % de tus ingresos previstos)") }
            append(".")
            p.activos.forEach {
                append("\n\n• **${it.descripcion}**: cuota ${it.cuota.formatear()} (${it.frecuencia.etiqueta.lowercase()})")
                it.situacion.saldo?.let { s -> append(", saldo ${s.formatear()} de ${it.situacion.montoInicial?.formatear()}") }
                    ?: append(", sin monto inicial registrado (saldo desconocido)")
                it.proximoVencimiento?.let { f -> append(", próxima cuota el ${f.formatoCorto()}") }
                append(".")
            }
            append("\n\nRecuerda: la cuota es lo que pagas cada período; el saldo es lo que aún debes del préstamo.")
        }
        return RespuestaAsistente(texto)
    }

    private fun pendiente(a: AnalisisFinanciero): RespuestaAsistente {
        val r = a.compromisos.resumen
        return RespuestaAsistente(
            estructura(
                situacion = "Tienes ${r.cantidadPendientes} compromiso(s) con saldo por ${r.compromisosPendientes.formatear()}: " +
                    "sin abonos ${r.totalPendiente.formatear()}, con abonos ${r.totalParcial.formatear()} y vencidos ${r.totalVencido.formatear()}.",
                analisis = "Ese dinero ya está comprometido: no conviene usarlo para otros gastos." +
                    (a.metricas.porcentajeComprometido?.let { " Tus compromisos del mes representan el $it % de tus ingresos previstos." } ?: ""),
            ),
        )
    }

    private fun disponible(a: AnalisisFinanciero): RespuestaAsistente {
        val r = a.compromisos.resumen
        return RespuestaAsistente(
            estructura(
                situacion = "Este mes recibiste ${a.ingresos.recibidos.formatear()} y pagaste ${r.pagosRealizados.formatear()}: " +
                    "balance real ${r.balanceReal.formatear()}.",
                analisis = "Después de cubrir los ${r.compromisosPendientes.formatear()} pendientes te quedarían ${r.balanceDespuesCompromisos.formatear()}. " +
                    (if (a.ingresos.esperados.esPositivo) "No incluyo ${a.ingresos.esperados.formatear()} de ingresos esperados porque aún no los has recibido. " else "") +
                    "Acumulado histórico (todo lo recibido − todo lo pagado): ${r.disponibleAcumulado.formatear()}.",
            ),
        )
    }

    private fun ingresos(a: AnalisisFinanciero): RespuestaAsistente {
        val i = a.ingresos
        return RespuestaAsistente(
            estructura(
                situacion = "En ${a.mes.nombreLargo()}: recibidos ${i.recibidos.formatear()} (recurrentes ${i.recurrentesRecibidos.formatear()}, " +
                    "extraordinarios ${i.extraordinariosRecibidos.formatear()}), esperados ${i.esperados.formatear()}" +
                    (if (i.omitidos.esPositivo) ", no recibidos ${i.omitidos.formatear()}" else "") + ".",
                analisis = listOfNotNull(
                    i.variacion?.let { "Frente al promedio de los 3 meses anteriores, lo recibido ${if (it >= 0) "sube" else "baja"} ${kotlin.math.abs(it)} %." },
                    i.dependenciaFuentePrincipal?.let { "El $it % proviene de \"${i.fuentePrincipal}\"." },
                    i.coeficienteVariacion?.let { "Regularidad de tus ingresos: ${if (it < 15) "estable" else if (it < 35) "moderada" else "irregular"} (variación $it %)." },
                ).joinToString(" ").ifEmpty { "Aún no hay historial suficiente para comparar." },
            ),
        )
    }
}
