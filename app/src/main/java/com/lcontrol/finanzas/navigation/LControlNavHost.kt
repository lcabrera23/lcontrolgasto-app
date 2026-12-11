package com.lcontrol.finanzas.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.lcontrol.finanzas.features.ajustes.AparienciaScreen
import com.lcontrol.finanzas.features.ajustes.MasScreen
import com.lcontrol.finanzas.features.dashboard.DashboardScreen
import com.lcontrol.finanzas.features.movimientos.MovimientosScreen
import com.lcontrol.finanzas.features.prestamos.PrestamosScreen
import com.lcontrol.finanzas.features.reportes.ReportesScreen
import com.lcontrol.finanzas.presentation.theme.LControlTheme

@Composable
fun LControlRaiz() {
    val nav = rememberNavController()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { BarraInferior(nav) },
    ) { relleno ->
        NavHost(nav, startDestination = RutaInicio, modifier = Modifier.padding(relleno)) {
            composable<RutaInicio> { DashboardScreen() }
            composable<RutaMovimientos> { MovimientosScreen() }
            composable<RutaPrestamos> { PrestamosScreen() }
            composable<RutaReportes> { ReportesScreen() }
            navigation<GrafoMas>(startDestination = RutaMas) {
                composable<RutaMas> { MasScreen(onAbrirApariencia = { nav.navigate(RutaApariencia) }) }
                composable<RutaApariencia> { AparienciaScreen(onAtras = { nav.popBackStack() }) }
            }
        }
    }
}

@Composable
private fun BarraInferior(nav: NavHostController) {
    val entrada by nav.currentBackStackEntryAsState()
    val destino = entrada?.destination
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        DestinoPrincipal.entries.forEach { item ->
            val seleccionado = destino?.hierarchy?.any { it.hasRoute(item.ruta::class) } == true
            NavigationBarItem(
                selected = seleccionado,
                onClick = {
                    nav.navigate(item.ruta) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(item.icono, contentDescription = null) },
                label = { Text(item.etiqueta) },
                colors = NavigationBarItemDefaults.colors(
                    // En claro el verde puro no alcanza contraste sobre blanco: icono verde oscuro y texto azul marino
                    selectedIconColor = if (LControlTheme.esOscuro) LControlTheme.colores.marca else LControlTheme.colores.marcaOscura,
                    selectedTextColor = if (LControlTheme.esOscuro) LControlTheme.colores.marca else MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}


