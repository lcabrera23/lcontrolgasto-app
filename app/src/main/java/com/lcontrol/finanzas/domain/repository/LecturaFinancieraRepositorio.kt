package com.lcontrol.finanzas.domain.repository

import com.lcontrol.finanzas.domain.asistente.DatosFinancieros
import java.time.YearMonth

/**
 * Acceso de SOLO LECTURA a los datos financieros para LControl AI.
 * Se lee en cada consulta para que el asistente nunca trabaje con cifras desactualizadas.
 */
interface LecturaFinancieraRepositorio {
    suspend fun leer(mes: YearMonth): DatosFinancieros
}
