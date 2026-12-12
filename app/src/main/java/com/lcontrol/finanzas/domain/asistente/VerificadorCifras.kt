package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.dinero.FormatoMoneda

/**
 * Comprueba que los importes RD$ de una respuesta redactada por la IA salgan de los registros.
 * Se aceptan: valores conocidos, sumas/restas de dos conocidos y redondeos a peso o a la centena.
 */
object VerificadorCifras {

    const val AVISO = "Algunas cifras fueron calculadas por el asistente y no aparecen tal cual en tus registros; verifícalas."

    private val PATRON = Regex("""RD\$\s?-?\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?|RD\$\s?-?\d+(?:\.\d{1,2})?""")

    fun extraer(texto: String): List<Long> = PATRON.findAll(texto).mapNotNull { m ->
        val limpio = m.value.replace("-", "")
        FormatoMoneda.leer(limpio)?.centavos
    }.toList()

    /** Importes del texto que no se pueden justificar con [conocidos]. */
    fun noRespaldadas(texto: String, conocidos: Set<Long>): List<Long> {
        val extraidas = extraer(texto)
        if (extraidas.isEmpty()) return emptyList()
        val base = conocidos.map { Math.abs(it) }.filter { it > 0 }.toSet() + 0L
        val lista = base.toList()
        val derivados = HashSet<Long>(base)
        for (i in lista.indices) for (j in i until lista.size) {
            derivados += lista[i] + lista[j]
            derivados += Math.abs(lista[i] - lista[j])
        }
        return extraidas.filterNot { valor -> derivados.any { coincide(valor, it) } }
    }

    fun respaldada(texto: String, conocidos: Set<Long>): Boolean = noRespaldadas(texto, conocidos).isEmpty()

    /** Igual, o redondeado a peso (±100 centavos) o a centena de peso. */
    private fun coincide(valor: Long, conocido: Long): Boolean =
        Math.abs(valor - conocido) <= 100 ||
            (valor % 10_000 == 0L && Math.abs(valor - conocido) < 5_000)
}
