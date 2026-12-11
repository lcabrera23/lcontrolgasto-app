package com.lcontrol.finanzas.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.lcontrol.finanzas.domain.model.EstadoCompromiso

/** Color base (icono/gráfico), color de texto legible y fondo suave para etiquetas y tarjetas. */
@Immutable
data class ColorSemantico(val base: Color, val contenido: Color, val contenedor: Color)

@Immutable
data class ColoresFinancieros(
    val ingreso: ColorSemantico,
    val gasto: ColorSemantico,
    val pagado: ColorSemantico,
    val pendiente: ColorSemantico,
    val parcial: ColorSemantico,
    val vencido: ColorSemantico,
    val prestamo: ColorSemantico,
    val informacion: ColorSemantico,
    /** Verde de marca para la tarjeta de balance y acciones principales. */
    val marca: Color,
    val marcaOscura: Color,
    val sobreMarca: Color,
) {
    fun de(estado: EstadoCompromiso): ColorSemantico = when (estado) {
        EstadoCompromiso.PENDIENTE -> pendiente
        EstadoCompromiso.PARCIAL -> parcial
        EstadoCompromiso.PAGADO -> pagado
        EstadoCompromiso.VENCIDO -> vencido
    }

    /** Colores en orden estable para series de gráficos (categorías). */
    val serieGraficos: List<Color>
        get() = listOf(gasto.base, ingreso.base, pendiente.base, prestamo.base, informacion.base, vencido.base, parcial.base)
}

private fun semantico(base: Color, contenido: Color, alfaContenedor: Float) =
    ColorSemantico(base = base, contenido = contenido, contenedor = base.copy(alpha = alfaContenedor))

internal val ColoresFinancierosClaro = ColoresFinancieros(
    ingreso = semantico(Paleta.Ingreso, Paleta.IngresoTexto, 0.10f),
    gasto = semantico(Paleta.Gasto, Paleta.Gasto, 0.10f),
    pagado = semantico(Paleta.Pagado, Paleta.IngresoTexto, 0.12f),
    pendiente = semantico(Paleta.Pendiente, Paleta.PendienteTexto, 0.14f),
    parcial = semantico(Paleta.Parcial, Paleta.ParcialTexto, 0.14f),
    vencido = semantico(Paleta.Vencido, Paleta.Vencido, 0.10f),
    prestamo = semantico(Paleta.Prestamo, Paleta.Prestamo, 0.10f),
    informacion = semantico(Paleta.Informacion, Paleta.InformacionTexto, 0.10f),
    marca = Paleta.VerdeFinanciero,
    marcaOscura = Paleta.VerdeFinancieroOscuro,
    sobreMarca = Paleta.AzulMarino,
)

internal val ColoresFinancierosOscuro = ColoresFinancieros(
    ingreso = semantico(Paleta.Ingreso, Paleta.IngresoClaro, 0.20f),
    gasto = semantico(Paleta.Gasto, Paleta.GastoClaro, 0.22f),
    pagado = semantico(Paleta.Pagado, Paleta.IngresoClaro, 0.20f),
    pendiente = semantico(Paleta.Pendiente, Paleta.PendienteClaro, 0.20f),
    parcial = semantico(Paleta.Parcial, Paleta.ParcialClaro, 0.22f),
    vencido = semantico(Paleta.Vencido, Paleta.VencidoClaro, 0.22f),
    prestamo = semantico(Paleta.Prestamo, Paleta.PrestamoClaro, 0.24f),
    informacion = semantico(Paleta.Informacion, Paleta.InformacionClaro, 0.20f),
    marca = Paleta.VerdeFinanciero,
    marcaOscura = Paleta.VerdeFinancieroOscuro,
    sobreMarca = Paleta.AzulMarino,
)

val LocalColoresFinancieros = staticCompositionLocalOf { ColoresFinancierosClaro }
