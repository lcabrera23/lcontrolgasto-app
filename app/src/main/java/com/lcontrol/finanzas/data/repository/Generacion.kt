package com.lcontrol.finanzas.data.repository

import java.time.LocalDate

/**
 * Primer día que debe revisar el generador de una plantilla.
 *
 * - Nunca antes de [fechaInicio] ni de [generarDesde] (fijado al reactivar o editar).
 * - Continúa tras el último período generado para rellenar huecos si la app no se abrió en meses.
 * - Si ya hay proyecciones posteriores a hoy, vuelve a revisar desde [hoy]: tras una edición pueden
 *   quedar huecos entre hoy y una cuota futura ya abonada. La clave única de generación evita duplicados.
 */
internal fun desdeGeneracion(fechaInicio: LocalDate, generarDesde: LocalDate?, ultima: LocalDate?, hoy: LocalDate): LocalDate =
    listOfNotNull(fechaInicio, generarDesde, ultima?.plusDays(1)?.let { minOf(it, hoy) }).max()
