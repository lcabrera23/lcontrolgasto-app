package com.lcontrol.finanzas.domain.usecase

import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import javax.inject.Inject

/**
 * Se ejecuta al abrir la app (y luego en el worker diario): prepara datos iniciales y genera,
 * sin duplicar, los registros que tocan a cada plantilla recurrente. Las cuotas de préstamos
 * se añaden aquí en la etapa 10.
 */
class GenerarRecurrentesUseCase @Inject constructor(
    private val categorias: CategoriaRepositorio,
    private val ingresos: IngresoRepositorio,
    private val gastosRecurrentes: GastoRecurrenteRepositorio,
) {
    suspend operator fun invoke() {
        categorias.sembrarSiVacio()
        ingresos.generarEsperados()
        gastosRecurrentes.generarCompromisos()
    }
}
