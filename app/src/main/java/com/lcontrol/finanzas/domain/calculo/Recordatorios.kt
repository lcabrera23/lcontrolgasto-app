package com.lcontrol.finanzas.domain.calculo

import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.dinero.sumarDinero
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Un aviso listo para mostrar. [clave] identifica la notificación para reemplazarla al día siguiente. */
data class Recordatorio(val clave: String, val titulo: String, val texto: String, val detalle: List<String> = emptyList())

/**
 * Arma los avisos del día a partir de los compromisos con saldo. Puro (sin Android) para poder probarlo.
 * - Vencidos: un solo aviso con la cantidad y el total.
 * - Por vencer (hoy .. hoy + [dias]): uno por compromiso si son pocos; si son más de [maximoIndividuales], un resumen.
 */
object ArmadorRecordatorios {

    fun armar(compromisos: List<CompromisoDetalle>, hoy: LocalDate, dias: Int, maximoIndividuales: Int = 3): List<Recordatorio> {
        val conSaldo = compromisos.filter { it.saldo.esPositivo && !it.anulado }.distinctBy { it.id }
        val vencidos = conSaldo.filter { it.fechaVencimiento.isBefore(hoy) }.sortedBy { it.fechaVencimiento }
        val porVencer = conSaldo
            .filter { !it.fechaVencimiento.isBefore(hoy) && !it.fechaVencimiento.isAfter(hoy.plusDays(dias.toLong())) }
            .sortedBy { it.fechaVencimiento }

        val avisos = mutableListOf<Recordatorio>()
        if (vencidos.isNotEmpty()) {
            val total = vencidos.sumarDinero { it.saldo }
            avisos += Recordatorio(
                clave = "vencidos",
                titulo = if (vencidos.size == 1) "Tienes un pago vencido" else "Tienes ${vencidos.size} pagos vencidos",
                texto = if (vencidos.size == 1) "${nombre(vencidos[0])}: ${total.formatear()}" else "Total pendiente: ${total.formatear()}",
                detalle = vencidos.map { "${nombre(it)} · ${it.saldo.formatear()}" },
            )
        }
        if (porVencer.size > maximoIndividuales) {
            val total = porVencer.sumarDinero { it.saldo }
            avisos += Recordatorio(
                clave = "por_vencer",
                titulo = "Tienes ${porVencer.size} pagos por vencer",
                texto = "Total: ${total.formatear()}",
                detalle = porVencer.map { "${cuando(it.fechaVencimiento, hoy)}: ${nombre(it)} · ${it.saldo.formatear()}" },
            )
        } else {
            porVencer.forEach { c ->
                avisos += Recordatorio(
                    clave = "compromiso_${c.id}",
                    titulo = "${cuando(c.fechaVencimiento, hoy)} vence ${nombre(c)}",
                    texto = if (c.pagado.esPositivo) "Te falta ${c.saldo.formatear()} de ${c.monto.formatear()}" else c.saldo.formatear(),
                )
            }
        }
        return avisos
    }

    /** "Internet" o "Préstamo · Luis" si el beneficiario aporta información. */
    private fun nombre(c: CompromisoDetalle): String {
        val b = c.beneficiario
        return if (b.isNullOrBlank() || c.descripcion.contains(b, ignoreCase = true)) c.descripcion else "${c.descripcion} · $b"
    }

    fun cuando(fecha: LocalDate, hoy: LocalDate): String = when (val d = ChronoUnit.DAYS.between(hoy, fecha)) {
        0L -> "Hoy"
        1L -> "Mañana"
        else -> "En $d días"
    }
}
