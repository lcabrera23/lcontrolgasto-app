package com.lcontrol.finanzas.features.reportes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.EstadoVacio

/** Reportes y gráficos por mes, año, categoría y beneficiario (etapa 12). */
@Composable
fun ReportesScreen() {
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Reportes")
        EstadoVacio(Icons.Rounded.BarChart, "Reportes", "Cuando tengas movimientos verás aquí tus principales gastos y la evolución de ingresos y egresos.")
    }
}
