package com.lcontrol.finanzas.domain.usecase

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.BorradorGastoRecurrente
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.model.TipoMonto
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.GastoRecurrenteRepositorio
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Un elemento que el usuario tenía en la web, con la categoría y el beneficiario que le corresponden. */
data class ElementoWeb(val nombre: String, val categoria: String, val beneficiario: String? = null, val variable: Boolean = false)

data class SeleccionWeb(val elemento: ElementoWeb, val monto: Dinero, val dia: Int, val variable: Boolean)

/**
 * Lo que había en https://lcontrolgasto.vercel.app (la "Luz" repetida se unió en una).
 * Las personas quedan como beneficiarios; el usuario puede cambiar la categoría después.
 */
val ELEMENTOS_WEB = listOf(
    ElementoWeb("Casa", "Casa"),
    ElementoWeb("Luz", "Luz", variable = true),
    ElementoWeb("Internet", "Internet"),
    ElementoWeb("Comida", "Comida", variable = true),
    ElementoWeb("Niños", "Niños"),
    ElementoWeb("Gym", "Gimnasio"),
    ElementoWeb("Pasaje", "Transporte", variable = true),
    ElementoWeb("Tarjeta", "Tarjeta", variable = true),
    ElementoWeb("Préstamo", "Préstamos"),
    ElementoWeb("Credicefi", "Préstamos", beneficiario = "Credicefi"),
    ElementoWeb("Ahorros", "Ahorros"),
    ElementoWeb("INT IA", "Otros"),
    ElementoWeb("Luis", "Préstamos", beneficiario = "Luis"),
    ElementoWeb("Madelin", "Otros", beneficiario = "Madelin"),
    ElementoWeb("Carmen", "Otros", beneficiario = "Carmen"),
    ElementoWeb("Matthew", "Otros", beneficiario = "Matthew"),
    ElementoWeb("Maite", "Otros", beneficiario = "Maite"),
    ElementoWeb("Tobia", "Otros", beneficiario = "Tobia"),
)

/** Crea un gasto fijo mensual por cada elemento elegido, desde hoy (no inventa pagos pasados). */
class ImportarCompromisosWebUseCase @Inject constructor(
    private val categorias: CategoriaRepositorio,
    private val beneficiarios: BeneficiarioRepositorio,
    private val gastosRecurrentes: GastoRecurrenteRepositorio,
    private val reloj: Reloj,
) {
    suspend operator fun invoke(seleccion: List<SeleccionWeb>): Int {
        categorias.sembrarSiVacio()
        val cats = categorias.observar(TipoCategoria.GASTO, incluirInactivas = true).first()
        val otros = cats.firstOrNull { it.nombre.equals("Otros", true) } ?: cats.first()
        val hoy = reloj.hoy()
        seleccion.forEach { s ->
            val categoria = cats.firstOrNull { it.nombre.equals(s.elemento.categoria, true) } ?: otros
            val beneficiarioId = s.elemento.beneficiario?.let { nombre ->
                beneficiarios.observar(incluirInactivos = true).first().firstOrNull { it.nombre.equals(nombre, true) }?.id
                    ?: beneficiarios.guardar(0, nombre, null, null, true)
            }
            gastosRecurrentes.guardar(
                BorradorGastoRecurrente(
                    nombre = s.elemento.nombre,
                    categoriaId = categoria.id,
                    beneficiarioId = beneficiarioId,
                    monto = s.monto,
                    tipoMonto = if (s.variable) TipoMonto.VARIABLE else TipoMonto.FIJO,
                    recurrencia = Recurrencia(Frecuencia.MENSUAL, s.dia, fechaInicio = hoy),
                    observaciones = "Traído de la versión web",
                ),
            )
        }
        return seleccion.size
    }
}
