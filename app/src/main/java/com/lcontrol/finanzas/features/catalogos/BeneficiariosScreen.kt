package com.lcontrol.finanzas.features.catalogos

import androidx.compose.foundation.clickable
import com.lcontrol.finanzas.presentation.components.avisar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.FilaInterruptor
import com.lcontrol.finanzas.presentation.components.HojaEdicion
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorBeneficiario(
    val id: Long = 0,
    val nombre: String = "",
    val telefono: String = "",
    val notas: String = "",
    val activo: Boolean = true,
    val error: String? = null,
    val guardando: Boolean = false,
)

@HiltViewModel
class BeneficiariosViewModel @Inject constructor(
    private val repositorio: BeneficiarioRepositorio,
) : ViewModel() {

    val beneficiarios: StateFlow<List<Beneficiario>?> = repositorio.observar(incluirInactivos = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val editor = MutableStateFlow<EditorBeneficiario?>(null)
    val mensaje = MutableStateFlow<String?>(null)

    fun nuevo() { editor.value = EditorBeneficiario() }
    fun editar(b: Beneficiario) { editor.value = EditorBeneficiario(b.id, b.nombre, b.telefono.orEmpty(), b.notas.orEmpty(), b.activo) }
    fun cerrar() { editor.value = null }
    fun cambiar(transformar: (EditorBeneficiario) -> EditorBeneficiario) = editor.update { it?.let(transformar)?.copy(error = null) }

    fun guardar() {
        val e = editor.value ?: return
        editor.value = e.copy(guardando = true)
        viewModelScope.launch {
            runCatching { repositorio.guardar(e.id, e.nombre, e.telefono, e.notas, e.activo) }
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
                "Beneficiario eliminado"
            }
        }
    }
}

@Composable
fun BeneficiariosScreen(onAtras: () -> Unit, viewModel: BeneficiariosViewModel = hiltViewModel()) {
    val lista by viewModel.beneficiarios.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.avisar(it); viewModel.mensaje.value = null } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BarraSuperior("Beneficiarios", onAtras = onAtras) },
        floatingActionButton = { BotonAgregar("Nuevo", viewModel::nuevo) },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            Text(
                "Personas o entidades a las que pagas. Se usan junto a la categoría: p. ej. categoría Préstamos, beneficiario Juan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Espaciado.pantalla),
            )
            val datos = lista
            when {
                datos == null -> Unit
                datos.isEmpty() -> EstadoVacio(Icons.Rounded.Person, "Sin beneficiarios", "Agrega a Juan, Samara, Credicefi… para saber cuánto le pagas a cada uno.")
                else -> LazyColumn(contentPadding = PaddingValues(Espaciado.pantalla, Espaciado.m, Espaciado.pantalla, 96.dp)) {
                    item {
                        TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.xs) {
                            datos.forEach { b ->
                                Row(
                                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { viewModel.editar(b) }.padding(Espaciado.m),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconoCircular(Icons.Rounded.Person, LControlTheme.colores.prestamo)
                                    Spacer(Modifier.width(Espaciado.m))
                                    Column(Modifier.weight(1f)) {
                                        Text(b.nombre, style = MaterialTheme.typography.titleSmall)
                                        val detalle = listOfNotNull(b.telefono, b.notas).joinToString(" · ")
                                        if (detalle.isNotEmpty()) Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    if (!b.activo) EtiquetaColor("Inactivo", LControlTheme.colores.vencido)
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
            titulo = if (e.id == 0L) "Nuevo beneficiario" else "Editar beneficiario",
            onCerrar = viewModel::cerrar,
            onGuardar = viewModel::guardar,
            error = e.error,
            guardando = e.guardando,
            onEliminar = if (e.id != 0L) viewModel::eliminar else null,
            mensajeEliminar = "Si tiene movimientos solo se desactivará para no alterar tu historial.",
        ) {
            CampoTexto(e.nombre, { v -> viewModel.cambiar { it.copy(nombre = v) } }, "Nombre")
            CampoTexto(
                e.telefono, { v -> viewModel.cambiar { it.copy(telefono = v) } }, "Teléfono (opcional)",
                teclado = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            )
            CampoTexto(e.notas, { v -> viewModel.cambiar { it.copy(notas = v) } }, "Notas (opcional)", unaLinea = false)
            if (e.id != 0L) FilaInterruptor("Activo", e.activo, { v -> viewModel.cambiar { it.copy(activo = v) } })
        }
    }
}
