package com.lcontrol.finanzas.features.catalogos

import androidx.compose.foundation.background
import com.lcontrol.finanzas.presentation.components.avisar
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.IconosCategoria
import com.lcontrol.finanzas.presentation.components.PestanasLControl
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorCategoria(
    val id: Long = 0,
    val nombre: String = "",
    val icono: String = "otros",
    val activa: Boolean = true,
    val error: String? = null,
    val guardando: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoriasViewModel @Inject constructor(
    private val repositorio: CategoriaRepositorio,
) : ViewModel() {

    val tipo = MutableStateFlow(TipoCategoria.GASTO)
    val categorias: StateFlow<List<Categoria>?> = tipo
        .flatMapLatest { repositorio.observar(it, incluirInactivas = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val editor = MutableStateFlow<EditorCategoria?>(null)
    val mensaje = MutableStateFlow<String?>(null)

    fun nueva() { editor.value = EditorCategoria() }
    fun editar(c: Categoria) { editor.value = EditorCategoria(c.id, c.nombre, c.icono ?: "otros", c.activa) }
    fun cerrar() { editor.value = null }
    fun cambiar(transformar: (EditorCategoria) -> EditorCategoria) = editor.update { it?.let(transformar)?.copy(error = null) }

    fun guardar() {
        val e = editor.value ?: return
        editor.value = e.copy(guardando = true)
        viewModelScope.launch {
            runCatching { repositorio.guardar(e.id, e.nombre, tipo.value, e.icono, e.activa) }
                .onSuccess { editor.value = null }
                .onFailure { editor.value = e.copy(guardando = false, error = it.message) }
        }
    }

    fun eliminar() {
        val e = editor.value ?: return
        viewModelScope.launch {
            val r = repositorio.eliminar(e.id)
            editor.value = null
            mensaje.value = if (r == ResultadoEliminacion.DESACTIVADO) {
                "\"${e.nombre}\" tiene movimientos: se desactivó para conservar el historial"
            } else {
                "Categoría eliminada"
            }
        }
    }
}

@Composable
fun CategoriasScreen(onAtras: () -> Unit, viewModel: CategoriasViewModel = hiltViewModel()) {
    val tipo by viewModel.tipo.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }
    val color = if (tipo == TipoCategoria.GASTO) LControlTheme.colores.gasto else LControlTheme.colores.ingreso

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BarraSuperior("Categorías", onAtras = onAtras) },
        floatingActionButton = { BotonAgregar("Nueva", viewModel::nueva) },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            PestanasLControl(listOf("Gastos", "Ingresos"), if (tipo == TipoCategoria.GASTO) 0 else 1, { viewModel.tipo.value = if (it == 0) TipoCategoria.GASTO else TipoCategoria.INGRESO })
            val lista = categorias
            when {
                lista == null -> Unit
                lista.isEmpty() -> EstadoVacio(Icons.Rounded.Category, "Sin categorías", "Crea categorías para clasificar tus movimientos.")
                else -> LazyColumn(contentPadding = PaddingValues(Espaciado.pantalla, Espaciado.m, Espaciado.pantalla, 96.dp)) {
                    item {
                        TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.xs) {
                            lista.forEach { c ->
                                Row(
                                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { viewModel.editar(c) }.padding(Espaciado.m),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconoCircular(IconosCategoria.de(c.icono), color)
                                    Spacer(Modifier.width(Espaciado.m))
                                    Text(c.nombre, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    if (!c.activa) EtiquetaColor("Inactiva", LControlTheme.colores.vencido)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editor?.let { e ->
        HojaEdicion(
            titulo = if (e.id == 0L) "Nueva categoría" else "Editar categoría",
            onCerrar = viewModel::cerrar,
            onGuardar = viewModel::guardar,
            error = e.error,
            guardando = e.guardando,
            onEliminar = if (e.id != 0L) viewModel::eliminar else null,
            mensajeEliminar = "Si la categoría tiene movimientos solo se desactivará para no alterar tu historial.",
        ) {
            CampoTexto(e.nombre, { v -> viewModel.cambiar { it.copy(nombre = v) } }, "Nombre")
            Text("Icono", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectorIconos(e.icono) { clave -> viewModel.cambiar { it.copy(icono = clave) } }
            if (e.id != 0L) FilaInterruptor("Activa", e.activa, { v -> viewModel.cambiar { it.copy(activa = v) } }, detalle = "Las inactivas no aparecen al registrar")
        }
    }
}

@Composable
private fun SelectorIconos(seleccion: String, onSeleccion: (String) -> Unit) {
    val marca = LControlTheme.colores.marcaOscura
    Column(verticalArrangement = Arrangement.spacedBy(Espaciado.s)) {
        IconosCategoria.disponibles.chunked(6).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                fila.forEach { (clave, icono) ->
                    val activo = clave == seleccion
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (activo) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(if (activo) Modifier.border(2.dp, marca, CircleShape) else Modifier)
                            .clickable { onSeleccion(clave) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icono, contentDescription = clave, tint = if (activo) marca else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                repeat(6 - fila.size) { Spacer(Modifier.size(44.dp)) }
            }
        }
    }
}
