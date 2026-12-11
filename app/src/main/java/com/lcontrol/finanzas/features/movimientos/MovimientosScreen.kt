package com.lcontrol.finanzas.features.movimientos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.theme.LControlTheme

/** Gastos e ingresos del mes. Los listados y formularios llegan en las etapas 6 y 7. */
@Composable
fun MovimientosScreen() {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val pestanas = listOf("Gastos", "Ingresos")
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Movimientos")
        PrimaryTabRow(
            selectedTabIndex = pestana,
            containerColor = MaterialTheme.colorScheme.background,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    Modifier.tabIndicatorOffset(pestana, matchContentSize = true),
                    color = LControlTheme.colores.marca,
                )
            },
        ) {
            pestanas.forEachIndexed { i, titulo ->
                Tab(
                    selected = pestana == i,
                    onClick = { pestana = i },
                    text = { Text(titulo) },
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (pestana == 0) {
            EstadoVacio(Icons.Rounded.CreditCard, "Aún no hay gastos", "Aquí verás tus gastos del mes con su estado: pendiente, parcial, pagado o vencido.")
        } else {
            EstadoVacio(Icons.Rounded.ArrowDownward, "Aún no hay ingresos", "Aquí verás tus ingresos recibidos y los esperados del mes.")
        }
    }
}
