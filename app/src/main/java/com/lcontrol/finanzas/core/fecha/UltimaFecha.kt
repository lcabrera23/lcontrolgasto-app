package com.lcontrol.finanzas.core.fecha

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Última fecha usada al registrar un gasto o un ingreso. El siguiente registro la propone por defecto
 * (el usuario puede cambiarla). Vive solo en memoria y caduca al cambiar el día, para no arrastrar una fecha vieja.
 */
@Singleton
class UltimaFecha @Inject constructor(private val reloj: Reloj) {
    private var fecha: LocalDate? = null
    private var elegidaEl: LocalDate? = null

    fun recordar(f: LocalDate) {
        fecha = f
        elegidaEl = reloj.hoy()
    }

    /** La última fecha usada hoy, o hoy si no hay. */
    fun propuesta(): LocalDate {
        val hoy = reloj.hoy()
        return fecha?.takeIf { elegidaEl == hoy } ?: hoy
    }
}
