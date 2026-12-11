package com.lcontrol.finanzas.features.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.usecase.ELEMENTOS_WEB
import com.lcontrol.finanzas.domain.usecase.ElementoWeb
import com.lcontrol.finanzas.domain.usecase.ImportarCompromisosWebUseCase
import com.lcontrol.finanzas.domain.usecase.SeleccionWeb
import com.lcontrol.finanzas.features.seguridad.GestorBloqueo
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.LogoLControl
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ItemWebUi(
    val elemento: ElementoWeb,
    val marcado: Boolean = false,
    val monto: String = "",
    val dia: String = "",
    val variable: Boolean = elemento.variable,
    val error: String? = null,
)

data class AsistenteUi(
    val paso: Int = 0,
    val items: List<ItemWebUi> = ELEMENTOS_WEB.map { ItemWebUi(it) },
    val guardando: Boolean = false,
    val error: String? = null,
    val importados: Int = 0,
)

@HiltViewModel
class AsistenteViewModel @Inject constructor(
    private val importar: ImportarCompromisosWebUseCase,
    private val preferencias: PreferenciasRepositorio,
    private val gestor: GestorBloqueo,
) : ViewModel() {
    val ui = MutableStateFlow(AsistenteUi())

    fun ir(paso: Int) = ui.update { it.copy(paso = paso, error = null) }

    fun cambiar(i: Int, t: (ItemWebUi) -> ItemWebUi) =
        ui.update { s -> s.copy(items = s.items.mapIndexed { j, it -> if (j == i) t(it).copy(error = null) else it }, error = null) }

    /** Valida los elegidos, los crea como gastos fijos y pasa al último paso. */
    fun importarElegidos() {
        val s = ui.value
        var conError = false
        val items = s.items.map { item ->
            if (!item.marcado) return@map item
            val monto = FormatoMoneda.leer(item.monto)?.takeIf { it.esPositivo }
            val dia = item.dia.toIntOrNull()?.takeIf { it in 1..31 }
            val error = when {
                monto == null -> "Indica el monto"
                dia == null -> "Día entre 1 y 31"
                else -> null
            }
            if (error != null) conError = true
            item.copy(error = error)
        }
        if (conError) {
            ui.value = s.copy(items = items, error = "Revisa los elementos marcados")
            return
        }
        val seleccion = items.filter { it.marcado }.map {
            SeleccionWeb(it.elemento, FormatoMoneda.leer(it.monto)!!, it.dia.toInt(), it.variable)
        }
        ui.value = s.copy(guardando = true)
        viewModelScope.launch {
            runCatching { importar(seleccion) }
                .onSuccess { n -> ui.update { it.copy(guardando = false, paso = 2, importados = n) } }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun antesDePermiso() = gestor.permitirSalidaTemporal()

    fun terminar() {
        viewModelScope.launch { preferencias.marcarAsistenteVisto() }
    }
}

/** Se muestra solo la primera vez: bienvenida, compromisos de la web y avisos. */
@Composable
fun AsistenteScreen(viewModel: AsistenteViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        when (s.paso) {
            0 -> Bienvenida(onSeguir = { viewModel.ir(1) }, onOmitir = viewModel::terminar)
            1 -> CompromisosWeb(s, viewModel, onSinImportar = { viewModel.ir(2) })
            else -> Final(viewModel)
        }
    }
}

/** Desde Más: solo la lista de pagos de la web, para traerlos cuando el usuario quiera. */
@Composable
fun ImportarWebScreen(onTerminar: (String?) -> Unit, viewModel: AsistenteViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(s.paso) {
        if (s.paso == 2) onTerminar(if (s.importados == 1) "1 gasto fijo creado" else "${s.importados} gastos fijos creados")
    }
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Pagos de la web", onAtras = { onTerminar(null) })
        CompromisosWeb(s, viewModel, onSinImportar = { onTerminar(null) }, conTitulo = false)
    }
}

@Composable
private fun Bienvenida(onSeguir: () -> Unit, onOmitir: () -> Unit) {
    val c = LControlTheme.colores
    Column(Modifier.fillMaxSize().padding(Espaciado.pantalla)) {
        Spacer(Modifier.weight(0.3f))
        LogoLControl(conLema = true)
        Spacer(Modifier.height(Espaciado.xxl))
        Text("Tus finanzas, solo en tu teléfono", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Espaciado.l))
        Punto(Icons.Rounded.WifiOff, c.ingreso, "Funciona sin internet", "Tus datos nunca salen del teléfono. Sin cuentas ni nube.")
        Punto(Icons.Rounded.Lock, c.prestamo, "Base de datos cifrada", "Y si quieres, con PIN o huella (en Más › Seguridad).")
        Punto(Icons.Rounded.Notifications, c.pendiente, "Te avisa de tus pagos", "Antes de que venzan y cuando se atrasan.")
        Spacer(Modifier.weight(1f))
        BotonPrincipal("Empezar", onSeguir)
        TextButton(onClick = onOmitir, modifier = Modifier.fillMaxWidth()) { Text("Omitir y empezar vacío") }
    }
}

@Composable
private fun Punto(icono: ImageVector, color: ColorSemantico, titulo: String, texto: String) {
    Row(Modifier.padding(vertical = Espaciado.s), verticalAlignment = Alignment.CenterVertically) {
        IconoCircular(icono, color)
        Spacer(Modifier.width(Espaciado.m))
        Column {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CompromisosWeb(s: AsistenteUi, viewModel: AsistenteViewModel, onSinImportar: () -> Unit, conTitulo: Boolean = true) {
    val marcados = s.items.count { it.marcado }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(Espaciado.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espaciado.s),
        ) {
            item {
                if (conTitulo) Text("Tus pagos de la web", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Marca los que pagas cada mes e indica cuánto y qué día. Se crean como gastos fijos desde hoy; " +
                        "luego puedes editarlos, pausarlos o cambiar su categoría.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Espaciado.xs, bottom = Espaciado.s),
                )
            }
            itemsIndexed(s.items, key = { _, it -> it.elemento.nombre }) { i, item -> FilaElemento(item) { t -> viewModel.cambiar(i, t) } }
        }
        Column(Modifier.padding(Espaciado.pantalla)) {
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            BotonPrincipal(
                when (marcados) {
                    0 -> "Continuar sin importar"
                    1 -> "Crear 1 gasto fijo"
                    else -> "Crear $marcados gastos fijos"
                },
                { if (marcados == 0) onSinImportar() else viewModel.importarElegidos() },
                habilitado = !s.guardando,
            )
        }
    }
}

@Composable
private fun FilaElemento(item: ItemWebUi, cambiar: ((ItemWebUi) -> ItemWebUi) -> Unit) {
    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.s) {
        Row(
            Modifier.fillMaxWidth().clickable { cambiar { it.copy(marcado = !it.marcado) } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.marcado, onCheckedChange = { m -> cambiar { it.copy(marcado = m) } })
            Column(Modifier.weight(1f)) {
                Text(item.elemento.nombre, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOfNotNull(
                        item.elemento.categoria.takeUnless { it.equals(item.elemento.nombre, true) } ?: "Gasto mensual",
                        item.elemento.beneficiario?.let { "paga a $it" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (item.marcado) {
            Column(Modifier.padding(horizontal = Espaciado.s)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
                    CampoMonto(item.monto, { v -> cambiar { it.copy(monto = v) } }, Modifier.weight(1.6f))
                    CampoTexto(
                        item.dia,
                        { v -> cambiar { it.copy(dia = v.filter(Char::isDigit).take(2)) } },
                        "Día",
                        Modifier.weight(1f),
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    )
                }
                FilaInterruptor("El monto cambia cada mes", item.variable, { v -> cambiar { it.copy(variable = v) } })
                item.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun Final(viewModel: AsistenteViewModel) {
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.terminar() }
    Column(Modifier.fillMaxSize().padding(Espaciado.pantalla)) {
        Spacer(Modifier.weight(0.4f))
        IconoCircular(Icons.Rounded.Notifications, LControlTheme.colores.pendiente)
        Spacer(Modifier.height(Espaciado.l))
        Text("¿Te avisamos de tus pagos?", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Un aviso al día con lo que vence pronto y lo atrasado. Se genera en el teléfono, sin internet. " +
                "Puedes cambiar la hora y la anticipación en Más › Notificaciones.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Espaciado.s),
        )
        Spacer(Modifier.weight(1f))
        BotonPrincipal("Sí, avisarme", {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                viewModel.antesDePermiso()
                pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.terminar()
            }
        })
        TextButton(onClick = viewModel::terminar, modifier = Modifier.fillMaxWidth()) { Text("Ahora no") }
    }
}
