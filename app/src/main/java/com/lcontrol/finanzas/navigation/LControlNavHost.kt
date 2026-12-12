package com.lcontrol.finanzas.navigation

import com.lcontrol.finanzas.data.update.GestorActualizacion
import com.lcontrol.finanzas.presentation.components.avisar
import com.lcontrol.finanzas.features.ajustes.ActualizacionesScreen
import com.lcontrol.finanzas.features.ajustes.AvisoActualizacion
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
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
import com.lcontrol.finanzas.features.asistente.AjustesAsistenteScreen
import com.lcontrol.finanzas.features.asistente.AsistenteScreen
import com.lcontrol.finanzas.features.ajustes.MasScreen
import com.lcontrol.finanzas.features.ajustes.NotificacionesScreen
import com.lcontrol.finanzas.features.ajustes.RespaldoScreen
import com.lcontrol.finanzas.features.seguridad.SeguridadScreen
import com.lcontrol.finanzas.features.onboarding.ImportarWebScreen
import com.lcontrol.finanzas.features.catalogos.BeneficiariosScreen
import com.lcontrol.finanzas.features.catalogos.CategoriasScreen
import com.lcontrol.finanzas.features.dashboard.DashboardScreen
import com.lcontrol.finanzas.features.gastos.FormGastoScreen
import com.lcontrol.finanzas.features.gastos.FormGastoRecurrenteScreen
import com.lcontrol.finanzas.features.gastos.GastosRecurrentesScreen
import com.lcontrol.finanzas.features.ingresos.FormIngresoRecurrenteScreen
import com.lcontrol.finanzas.features.ingresos.FormIngresoScreen
import com.lcontrol.finanzas.features.ingresos.IngresosRecurrentesScreen
import com.lcontrol.finanzas.features.movimientos.MovimientosScreen
import com.lcontrol.finanzas.features.pagos.DetalleCompromisoScreen
import com.lcontrol.finanzas.features.prestamos.DetallePrestamoScreen
import com.lcontrol.finanzas.features.prestamos.FormPrestamoScreen
import com.lcontrol.finanzas.features.prestamos.PrestamosScreen
import com.lcontrol.finanzas.features.reportes.ReportesScreen
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import kotlinx.coroutines.launch

@Composable
fun LControlRaiz(actualizacion: GestorActualizacion) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    val entrada by nav.currentBackStackEntryAsState()
    // Los formularios y pantallas de detalle ocupan toda la pantalla, sin barra inferior.
    val mostrarBarra = entrada?.destination?.let(::esDestinoConBarra) ?: true

    /** Vuelve atrás y, si hay mensaje (guardado, eliminado…), lo muestra en la pantalla anterior. */
    fun terminar(mensaje: String?) {
        nav.popBackStack()
        if (mensaje != null) alcance.launch { snackbar.avisar(mensaje) }
    }

    AvisoActualizacion(actualizacion, onVer = { nav.navigate(RutaActualizaciones) { launchSingleTop = true } })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (mostrarBarra) BarraInferior(nav) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { relleno ->
        NavHost(nav, startDestination = RutaInicio, modifier = Modifier.padding(relleno).consumeWindowInsets(relleno)) {
            composable<RutaInicio> {
                DashboardScreen(
                    onVerMovimientos = { navegarPestana(nav, RutaMovimientos) },
                    onAbrirGasto = { nav.navigate(RutaCompromiso(it)) },
                    onAbrirAsistente = { nav.navigate(RutaAsistente) { launchSingleTop = true } },
                    onNuevoGasto = { nav.navigate(RutaFormGasto()) },
                    onNuevoIngreso = { nav.navigate(RutaFormIngreso()) },
                )
            }
            composable<RutaMovimientos> {
                MovimientosScreen(
                    onNuevoGasto = { nav.navigate(RutaFormGasto()) },
                    onAbrirGasto = { nav.navigate(RutaCompromiso(it)) },
                    onNuevoIngreso = { nav.navigate(RutaFormIngreso()) },
                    onAbrirIngreso = { nav.navigate(RutaFormIngreso(it)) },
                    onAbrirRecurrentes = { nav.navigate(RutaIngresosRecurrentes) },
                    onAbrirGastosFijos = { nav.navigate(RutaGastosRecurrentes) },
                )
            }
            composable<RutaPrestamos> {
                PrestamosScreen(onNuevo = { nav.navigate(RutaFormPrestamo()) }, onAbrir = { nav.navigate(RutaPrestamo(it)) })
            }
            composable<RutaReportes> { ReportesScreen() }
            navigation<GrafoMas>(startDestination = RutaMas) {
                composable<RutaMas> {
                    MasScreen(
                        onAbrirApariencia = { nav.navigate(RutaApariencia) },
                        onAbrirNotificaciones = { nav.navigate(RutaNotificaciones) },
                        onAbrirRespaldo = { nav.navigate(RutaRespaldo) },
                        onAbrirSeguridad = { nav.navigate(RutaSeguridad) },
                        onAbrirImportarWeb = { nav.navigate(RutaImportarWeb) },
                        onAbrirActualizaciones = { nav.navigate(RutaActualizaciones) },
                        onAbrirCategorias = { nav.navigate(RutaCategorias) },
                        onAbrirBeneficiarios = { nav.navigate(RutaBeneficiarios) },
                        onAbrirIngresosRecurrentes = { nav.navigate(RutaIngresosRecurrentes) },
                        onAbrirGastosFijos = { nav.navigate(RutaGastosRecurrentes) },
                        onAbrirAsistente = { nav.navigate(RutaAsistente) { launchSingleTop = true } },
                    )
                }
                composable<RutaApariencia> { AparienciaScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaNotificaciones> { NotificacionesScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaRespaldo> { RespaldoScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaSeguridad> { SeguridadScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaActualizaciones> { ActualizacionesScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaImportarWeb> { ImportarWebScreen(onTerminar = ::terminar) }
                composable<RutaCategorias> { CategoriasScreen(onAtras = { nav.popBackStack() }) }
                composable<RutaBeneficiarios> { BeneficiariosScreen(onAtras = { nav.popBackStack() }) }
            }
            composable<RutaFormGasto> { FormGastoScreen(onTerminar = ::terminar) }
            composable<RutaPrestamo> {
                DetallePrestamoScreen(
                    onAtras = { nav.popBackStack() },
                    onEditar = { nav.navigate(RutaFormPrestamo(it)) },
                    onAbrirCompromiso = { nav.navigate(RutaCompromiso(it)) },
                )
            }
            composable<RutaFormPrestamo> { FormPrestamoScreen(onTerminar = ::terminar) }
            composable<RutaCompromiso> {
                DetalleCompromisoScreen(onAtras = { nav.popBackStack() }, onEditar = { nav.navigate(RutaFormGasto(it)) })
            }
            composable<RutaFormIngreso> { FormIngresoScreen(onTerminar = ::terminar) }
            composable<RutaIngresosRecurrentes> {
                IngresosRecurrentesScreen(
                    onAtras = { nav.popBackStack() },
                    onNuevo = { nav.navigate(RutaFormIngresoRecurrente()) },
                    onAbrir = { nav.navigate(RutaFormIngresoRecurrente(it)) },
                )
            }
            composable<RutaFormIngresoRecurrente> { FormIngresoRecurrenteScreen(onTerminar = ::terminar) }
            composable<RutaGastosRecurrentes> {
                GastosRecurrentesScreen(
                    onAtras = { nav.popBackStack() },
                    onNuevo = { nav.navigate(RutaFormGastoRecurrente()) },
                    onAbrir = { nav.navigate(RutaFormGastoRecurrente(it)) },
                )
            }
            composable<RutaFormGastoRecurrente> { FormGastoRecurrenteScreen(onTerminar = ::terminar) }
            composable<RutaAsistente> {
                AsistenteScreen(
                    onAtras = { nav.popBackStack() },
                    onAbrirAjustes = { nav.navigate(RutaAjustesAsistente) { launchSingleTop = true } },
                    onVerMovimientos = { navegarPestana(nav, RutaMovimientos) },
                )
            }
            composable<RutaAjustesAsistente> { AjustesAsistenteScreen(onAtras = { nav.popBackStack() }) }
        }
    }
}

private fun esDestinoConBarra(destino: NavDestination): Boolean =
    DestinoPrincipal.entries.any { d -> destino.hierarchy.any { it.hasRoute(d.ruta::class) } }

private fun navegarPestana(nav: NavHostController, ruta: Any) {
    nav.navigate(ruta) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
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
                onClick = { navegarPestana(nav, item.ruta) },
                icon = { Icon(item.icono, contentDescription = null) },
                // Con fuentes grandes del sistema "Movimientos" no cabe: se reduce en vez de partirse.
                label = {
                    BasicText(
                        item.etiqueta,
                        style = LocalTextStyle.current.copy(color = LocalContentColor.current),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = LocalTextStyle.current.fontSize),
                    )
                },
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
