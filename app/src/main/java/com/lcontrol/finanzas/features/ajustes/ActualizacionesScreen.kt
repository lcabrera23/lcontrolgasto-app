package com.lcontrol.finanzas.features.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.data.update.GestorActualizacion
import com.lcontrol.finanzas.domain.model.EstadoActualizacion
import com.lcontrol.finanzas.domain.model.InfoVersion
import com.lcontrol.finanzas.features.seguridad.GestorBloqueo
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.BotonSecundario
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ActualizacionesViewModel @Inject constructor(
    val gestor: GestorActualizacion,
    private val bloqueo: GestorBloqueo,
) : ViewModel() {
    /** Ir al ajuste de Android o a la confirmación de instalación no debe bloquear la app. */
    fun actualizar() {
        bloqueo.permitirSalidaTemporal()
        gestor.descargarEInstalar()
    }

    fun abrirPermiso() {
        bloqueo.permitirSalidaTemporal()
        gestor.abrirAjustePermiso()
    }
}

@Composable
fun ActualizacionesScreen(onAtras: () -> Unit, viewModel: ActualizacionesViewModel = hiltViewModel()) {
    val estado by viewModel.gestor.estado.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.gestor.revisarPermiso() }
    // Al dar el permiso de instalar, Android reinicia la app: al volver aquí se busca de nuevo sin pedir otro toque.
    LaunchedEffect(Unit) {
        viewModel.gestor.avisoDescartado.value = true // Ya está en esta pantalla: no hace falta el aviso.
        if (estado is EstadoActualizacion.Inactivo) viewModel.gestor.buscar(manual = true)
    }
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Actualizaciones", onAtras = onAtras)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Espaciado.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
        ) {
            TarjetaLControl(Modifier.fillMaxWidth()) {
                Text("Versión instalada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(Espaciado.m))
                ContenidoEstado(estado, viewModel)
            }
            Text(
                "La app solo se conecta a internet para leer version.json y descargar el APK de tu servidor. " +
                    "No envía ningún dato tuyo. Antes de instalar comprueba que el archivo no fue alterado y que está firmado igual que esta app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ContenidoEstado(estado: EstadoActualizacion, viewModel: ActualizacionesViewModel) {
    val gestor = viewModel.gestor
    val c = LControlTheme.colores
    if (!gestor.configurado) {
        Text("El servidor de actualizaciones aún no está configurado en esta versión.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    when (estado) {
        EstadoActualizacion.Inactivo -> BotonPrincipal("Buscar actualización", { gestor.buscar(manual = true) })
        EstadoActualizacion.Buscando -> {
            Text("Buscando…", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = Espaciado.s))
        }
        is EstadoActualizacion.AlDia -> {
            Text("Tienes la última versión.", style = MaterialTheme.typography.bodyMedium, color = c.pagado.contenido)
            BotonSecundario("Buscar de nuevo", { gestor.buscar(manual = true) }, Modifier.padding(top = Espaciado.s))
        }
        is EstadoActualizacion.Disponible -> {
            Novedades(estado.info, estado.obligatoria)
            BotonPrincipal("Descargar e instalar", viewModel::actualizar, Modifier.padding(top = Espaciado.m))
        }
        is EstadoActualizacion.Descargando -> {
            Novedades(estado.info, false)
            Text("Descargando ${(estado.progreso * 100).toInt()} %", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Espaciado.m))
            LinearProgressIndicator({ estado.progreso }, Modifier.fillMaxWidth().padding(top = Espaciado.s))
        }
        is EstadoActualizacion.Verificando -> Text("Verificando el archivo…", style = MaterialTheme.typography.bodyMedium)
        is EstadoActualizacion.FaltaPermiso -> {
            Text(
                "Para instalar, Android pide que permitas a LControlGasto instalar apps. Actívalo y vuelve: la instalación sigue sola.",
                style = MaterialTheme.typography.bodyMedium,
            )
            BotonPrincipal("Abrir ajuste", viewModel::abrirPermiso, Modifier.padding(top = Espaciado.m))
        }
        is EstadoActualizacion.Instalando -> Text("Confirma la instalación en la ventana de Android.", style = MaterialTheme.typography.bodyMedium)
        is EstadoActualizacion.Error -> {
            Text(estado.mensaje, style = MaterialTheme.typography.bodyMedium, color = c.vencido.contenido)
            if (estado.info != null) {
                BotonPrincipal("Reintentar", viewModel::actualizar, Modifier.padding(top = Espaciado.m))
            } else {
                BotonSecundario("Buscar de nuevo", { gestor.buscar(manual = true) }, Modifier.padding(top = Espaciado.m))
            }
        }
    }
}

@Composable
private fun Novedades(info: InfoVersion, obligatoria: Boolean) {
    Text("Nueva versión ${info.versionName}", style = MaterialTheme.typography.titleMedium)
    Text(
        "%.1f MB".format(info.apkSizeBytes / 1_048_576.0) + (info.publishedAt?.let { " · publicada $it" } ?: ""),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (obligatoria) {
        Text("Esta actualización es necesaria para seguir usando la app.", style = MaterialTheme.typography.bodyMedium, color = LControlTheme.colores.vencido.contenido)
    }
    info.releaseNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Espaciado.xxs)) }
}

/**
 * Aviso al abrir la app cuando hay versión nueva: descarga e instala desde el propio aviso, con progreso.
 * Si es obligatoria (versión instalada < minSupportedVersionCode) no se puede cerrar hasta actualizar.
 */
@Composable
fun AvisoActualizacion(viewModel: ActualizacionesViewModel = hiltViewModel()) {
    val gestor = viewModel.gestor
    val estado by gestor.estado.collectAsStateWithLifecycle()
    val descartado by gestor.avisoDescartado.collectAsStateWithLifecycle()
    val info = when (val e = estado) {
        is EstadoActualizacion.Disponible -> e.info
        is EstadoActualizacion.Descargando -> e.info
        is EstadoActualizacion.Verificando -> e.info
        is EstadoActualizacion.FaltaPermiso -> e.info
        is EstadoActualizacion.Instalando -> e.info
        is EstadoActualizacion.Error -> e.info
        else -> null
    } ?: return
    val obligatoria = BuildConfig.VERSION_CODE < info.minSupportedVersionCode
    if (descartado && !obligatoria) return
    val cerrar = { gestor.avisoDescartado.value = true }
    val puedeCerrar = !obligatoria && (estado is EstadoActualizacion.Disponible || estado is EstadoActualizacion.Error)

    AlertDialog(
        onDismissRequest = { if (puedeCerrar) cerrar() },
        properties = DialogProperties(dismissOnBackPress = puedeCerrar, dismissOnClickOutside = puedeCerrar),
        title = { Text("Nueva versión ${info.versionName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Espaciado.xs)) {
                if (obligatoria) Text("Actualiza para seguir usando LControl.", color = LControlTheme.colores.vencido.contenido)
                when (val e = estado) {
                    is EstadoActualizacion.Descargando -> {
                        Text("Descargando ${(e.progreso * 100).toInt()} %")
                        LinearProgressIndicator({ e.progreso }, Modifier.fillMaxWidth())
                    }
                    is EstadoActualizacion.Verificando -> {
                        Text("Verificando el archivo…")
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    is EstadoActualizacion.FaltaPermiso -> Text(
                        "Android pide que permitas a LControlGasto instalar apps. Actívalo y vuelve: la instalación sigue sola.",
                    )
                    is EstadoActualizacion.Instalando -> Text("Confirma la instalación en la ventana de Android.")
                    is EstadoActualizacion.Error -> Text(e.mensaje, color = LControlTheme.colores.vencido.contenido)
                    else -> info.releaseNotes.take(5).forEach { Text("• $it") }
                }
            }
        },
        confirmButton = {
            when (estado) {
                is EstadoActualizacion.Disponible -> TextButton(onClick = viewModel::actualizar) { Text("Actualizar ahora") }
                is EstadoActualizacion.Error -> TextButton(onClick = viewModel::actualizar) { Text("Reintentar") }
                is EstadoActualizacion.FaltaPermiso -> TextButton(onClick = viewModel::abrirPermiso) { Text("Abrir ajuste") }
                else -> Unit // descargando, verificando o instalando: se espera
            }
        },
        dismissButton = if (puedeCerrar) {
            { TextButton(onClick = cerrar) { Text("Más tarde") } }
        } else {
            null
        },
    )
}
