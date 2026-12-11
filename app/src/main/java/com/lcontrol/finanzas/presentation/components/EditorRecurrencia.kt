package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.core.fecha.LOCALE_DO
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.presentation.theme.Espaciado
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

/** Estado editable de una recurrencia (texto tal cual lo escribe el usuario). */
data class EstadoRecurrencia(
    val frecuencia: Frecuencia = Frecuencia.MENSUAL,
    val dia1: String = "",
    val dia2: String = "",
    val mesAnual: Int = LocalDate.now().monthValue,
    val fechaInicio: LocalDate = LocalDate.now(),
    val fechaFin: LocalDate? = null,
) {
    /** Convierte a [Recurrencia] o devuelve el mensaje de error para el usuario. */
    fun validar(): Result<Recurrencia> {
        val d1 = when (frecuencia) {
            Frecuencia.SEMANAL -> fechaInicio.dayOfMonth
            else -> dia1.toIntOrNull()?.takeIf { it in 1..31 } ?: return Result.failure(IllegalArgumentException("Indica un día entre 1 y 31"))
        }
        val d2 = if (frecuencia == Frecuencia.QUINCENAL) {
            if (dia2.isBlank()) null else dia2.toIntOrNull()?.takeIf { it in 1..31 } ?: return Result.failure(IllegalArgumentException("El segundo día debe estar entre 1 y 31"))
        } else {
            null
        }
        if (fechaFin != null && fechaFin.isBefore(fechaInicio)) return Result.failure(IllegalArgumentException("La fecha de finalización es anterior al inicio"))
        return runCatching {
            Recurrencia(frecuencia, d1, d2, if (frecuencia == Frecuencia.ANUAL) mesAnual else null, fechaInicio, fechaFin)
        }
    }

    companion object {
        fun desde(r: Recurrencia) = EstadoRecurrencia(
            frecuencia = r.frecuencia,
            dia1 = r.dia1.toString(),
            dia2 = r.dia2?.toString().orEmpty(),
            mesAnual = r.mesAnual ?: r.fechaInicio.monthValue,
            fechaInicio = r.fechaInicio,
            fechaFin = r.fechaFin,
        )
    }
}

/** "Mensual · día 15", "Quincenal · días 15 y fin de mes", "Semanal · desde 01/12/2026"… */
fun Recurrencia.descripcion(): String = when (frecuencia) {
    Frecuencia.MENSUAL -> "Mensual · día $dia1"
    Frecuencia.QUINCENAL -> "Quincenal · días $dia1 y ${dia2?.toString() ?: "fin de mes"}"
    Frecuencia.SEMANAL -> "Semanal · cada ${fechaInicio.dayOfWeek.getDisplayName(TextStyle.FULL, LOCALE_DO)}"
    Frecuencia.ANUAL -> "Anual · $dia1 de ${Month.of(mesAnual ?: fechaInicio.monthValue).getDisplayName(TextStyle.FULL, LOCALE_DO)}"
}

/** Editor compartido por ingresos recurrentes, gastos recurrentes y préstamos. */
@Composable
fun EditorRecurrencia(
    estado: EstadoRecurrencia,
    onCambio: (EstadoRecurrencia) -> Unit,
    modifier: Modifier = Modifier,
    etiquetaDia: String = "Día de vencimiento",
    etiquetaInicio: String = "Fecha de inicio",
    frecuencias: List<Frecuencia> = Frecuencia.entries,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Espaciado.m)) {
        SelectorOpciones(
            etiqueta = "Frecuencia",
            opciones = frecuencias.map { OpcionSeleccion(it, it.etiqueta) },
            seleccion = estado.frecuencia,
            onSeleccion = { onCambio(estado.copy(frecuencia = it)) },
        )
        when (estado.frecuencia) {
            Frecuencia.MENSUAL -> CampoNumero(estado.dia1, { onCambio(estado.copy(dia1 = it)) }, "$etiquetaDia (1–31)")
            Frecuencia.QUINCENAL -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
                CampoNumero(estado.dia1, { onCambio(estado.copy(dia1 = it)) }, "Primer día", Modifier.weight(1f))
                CampoNumero(estado.dia2, { onCambio(estado.copy(dia2 = it)) }, "Segundo día", Modifier.weight(1f))
            }
            Frecuencia.SEMANAL -> Text(
                "Se repite cada semana el mismo día que la fecha de inicio.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Frecuencia.ANUAL -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Espaciado.m)) {
                CampoNumero(estado.dia1, { onCambio(estado.copy(dia1 = it)) }, "Día", Modifier.weight(1f))
                CampoSeleccion(
                    etiqueta = "Mes",
                    seleccion = estado.mesAnual,
                    opciones = Month.entries.map { OpcionSeleccion(it.value, it.getDisplayName(TextStyle.FULL_STANDALONE, LOCALE_DO).replaceFirstChar(Char::titlecase)) },
                    onSeleccion = { it?.let { m -> onCambio(estado.copy(mesAnual = m)) } },
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
        Text(
            if (estado.frecuencia == Frecuencia.QUINCENAL) {
                "Deja el segundo día vacío para usar el fin de mes. Si un día no existe en el mes (p. ej. 31 en febrero) se usa el último."
            } else {
                "Si el día no existe en un mes (p. ej. 31 en febrero) se usa el último día de ese mes."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CampoFecha(etiquetaInicio, estado.fechaInicio, { it?.let { f -> onCambio(estado.copy(fechaInicio = f)) } })
        CampoFecha("Fecha de finalización (opcional)", estado.fechaFin, { onCambio(estado.copy(fechaFin = it)) }, opcional = true)
    }
}
