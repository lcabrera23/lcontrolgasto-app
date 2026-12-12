package com.lcontrol.finanzas.features.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme

private data class Opcion(
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector,
    val color: @Composable () -> ColorSemantico,
    val onClick: (() -> Unit)?,
)

@Composable
fun MasScreen(
    onAbrirApariencia: () -> Unit,
    onAbrirNotificaciones: () -> Unit,
    onAbrirRespaldo: () -> Unit,
    onAbrirSeguridad: () -> Unit,
    onAbrirImportarWeb: () -> Unit,
    onAbrirActualizaciones: () -> Unit,
    onAbrirCategorias: () -> Unit,
    onAbrirBeneficiarios: () -> Unit,
    onAbrirIngresosRecurrentes: () -> Unit,
    onAbrirGastosFijos: () -> Unit,
    onAbrirAsistente: () -> Unit,
) {
    val grupos = listOf(
        "Asistente" to listOf(
            Opcion("LControl AI", "Análisis y recomendaciones con tus datos", Icons.Rounded.AutoAwesome, { LControlTheme.colores.ingreso }, onAbrirAsistente),
        ),
        "Administración" to listOf(
            Opcion("Gastos fijos", "Compromisos que se repiten", Icons.Rounded.EventRepeat, { LControlTheme.colores.gasto }, onAbrirGastosFijos),
            Opcion("Ingresos recurrentes", "Sueldo y entradas fijas", Icons.Rounded.EventRepeat, { LControlTheme.colores.ingreso }, onAbrirIngresosRecurrentes),
            Opcion("Categorías", "Clasifica ingresos y gastos", Icons.Rounded.Category, { LControlTheme.colores.informacion }, onAbrirCategorias),
            Opcion("Beneficiarios", "Personas y entidades a las que pagas", Icons.Rounded.People, { LControlTheme.colores.prestamo }, onAbrirBeneficiarios),
            Opcion("Pagos de la web", "Trae lo que tenías en lcontrolgasto.vercel.app", Icons.Rounded.CloudDownload, { LControlTheme.colores.informacion }, onAbrirImportarWeb),
        ),
        "Configuración" to listOf(
            Opcion("Apariencia", "Tema claro, oscuro o del sistema", Icons.Rounded.Palette, { LControlTheme.colores.ingreso }, onAbrirApariencia),
            Opcion("Seguridad", "PIN y huella", Icons.Rounded.Lock, { LControlTheme.colores.vencido }, onAbrirSeguridad),
            Opcion("Notificaciones", "Recordatorios de vencimientos", Icons.Rounded.Notifications, { LControlTheme.colores.pendiente }, onAbrirNotificaciones),
            Opcion("Respaldo", "Respaldo cifrado y exportar a CSV", Icons.Rounded.Backup, { LControlTheme.colores.informacion }, onAbrirRespaldo),
            Opcion("Actualizaciones", "Versión ${BuildConfig.VERSION_NAME}", Icons.Rounded.SystemUpdate, { LControlTheme.colores.gasto }, onAbrirActualizaciones),
            Opcion("Acerca de", "Tus datos solo en este teléfono · LControl AI opcional", Icons.Rounded.Info, { LControlTheme.colores.informacion }, null),
        ),
    )
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Más")
        LazyColumn(
            contentPadding = PaddingValues(horizontal = Espaciado.pantalla, vertical = Espaciado.s),
            verticalArrangement = Arrangement.spacedBy(Espaciado.l),
        ) {
            items(grupos) { (titulo, opciones) ->
                Text(titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Espaciado.s))
                TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.xs) {
                    opciones.forEachIndexed { i, op ->
                        FilaOpcion(op)
                        if (i < opciones.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaOpcion(op: Opcion) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (op.onClick != null) Modifier.clickable(onClick = op.onClick) else Modifier)
            .padding(horizontal = Espaciado.m, vertical = Espaciado.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoCircular(op.icono, op.color())
        Spacer(Modifier.width(Espaciado.m))
        Column(Modifier.weight(1f)) {
            Text(op.titulo, style = MaterialTheme.typography.titleSmall)
            Text(op.descripcion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (op.onClick != null) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            EtiquetaColor("Próximamente", LControlTheme.colores.informacion)
        }
    }
}
