package com.lcontrol.finanzas.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

// Rutas tipadas de Navigation Compose
@Serializable data object RutaInicio
@Serializable data object RutaMovimientos
@Serializable data object RutaPrestamos
@Serializable data object RutaReportes
@Serializable data object RutaMas

/** Subgrafo de "Más": sus pantallas internas mantienen seleccionada la pestaña. */
@Serializable data object GrafoMas
@Serializable data object RutaApariencia
@Serializable data object RutaNotificaciones
@Serializable data object RutaRespaldo
@Serializable data object RutaSeguridad
@Serializable data object RutaImportarWeb
@Serializable data object RutaActualizaciones
@Serializable data object RutaCategorias
@Serializable data object RutaBeneficiarios

// Pantallas de detalle y formularios (sin barra inferior). id = 0 significa alta.
@Serializable data class RutaFormGasto(val id: Long = 0)
@Serializable data class RutaCompromiso(val id: Long)
@Serializable data class RutaPrestamo(val id: Long)
@Serializable data class RutaFormPrestamo(val id: Long = 0)
@Serializable data class RutaFormIngreso(val id: Long = 0)
@Serializable data object RutaIngresosRecurrentes
@Serializable data class RutaFormIngresoRecurrente(val id: Long = 0)
@Serializable data object RutaGastosRecurrentes
@Serializable data class RutaFormGastoRecurrente(val id: Long = 0)

// LControl AI: chat a pantalla completa y sus ajustes.
@Serializable data object RutaAsistente
@Serializable data object RutaAjustesAsistente

/** Destinos de la barra de navegación inferior. */
enum class DestinoPrincipal(val ruta: Any, val etiqueta: String, val icono: ImageVector) {
    INICIO(RutaInicio, "Inicio", Icons.Rounded.Home),
    MOVIMIENTOS(RutaMovimientos, "Movimientos", Icons.Rounded.SwapHoriz),
    PRESTAMOS(RutaPrestamos, "Préstamos", Icons.Rounded.Handshake),
    REPORTES(RutaReportes, "Reportes", Icons.Rounded.BarChart),
    MAS(GrafoMas, "Más", Icons.Rounded.MoreHoriz),
}
