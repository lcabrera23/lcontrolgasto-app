package com.lcontrol.finanzas.domain.usecase

import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import com.lcontrol.finanzas.domain.repository.IngresoRepositorio
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import javax.inject.Inject

/**
 * Se ejecuta al abrir la app (y luego en el worker diario): prepara datos iniciales y genera,
 * sin duplicar, los ingresos esperados, los compromisos de gastos fijos y las cuotas de préstamos.
 */
class GenerarRecurrentesUseCase @Inject constructor(
    private val categorias: CategoriaRepositorio,
    private val ingresos: IngresoRepositorio,
    private val gastosRecurrentes: GastoRecurrenteRepositorio,
    private val prestamos: PrestamoRepositorio,
) {
    suspend operator fun invoke() {
        categorias.sembrarSiVacio()
        ingresos.generarEsperados()
        gastosRecurrentes.generarCompromisos()
        prestamos.generarCuotas()
    }
}
