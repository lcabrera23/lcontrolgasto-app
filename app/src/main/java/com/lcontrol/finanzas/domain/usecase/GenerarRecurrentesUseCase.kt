package com.lcontrol.finanzas.domain.usecase

import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import javax.inject.Inject

/**
 * Se ejecuta al abrir la app (y luego en el worker diario): prepara datos iniciales y genera,
 * sin duplicar, los registros que tocan a cada plantilla recurrente. Los gastos recurrentes
 * y las cuotas de préstamos se añaden aquí en las etapas 8 y 10.
 */
class GenerarRecurrentesUseCase @Inject constructor(
    private val categorias: CategoriaRepositorio,
    private val ingresos: IngresoRepositorio,
) {
    suspend operator fun invoke() {
        categorias.sembrarSiVacio()
        ingresos.generarEsperados()
    }
}
