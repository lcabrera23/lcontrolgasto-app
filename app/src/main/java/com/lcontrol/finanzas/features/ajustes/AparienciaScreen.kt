package com.lcontrol.finanzas.features.ajustes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AparienciaViewModel @Inject constructor(
    private val preferencias: PreferenciasRepositorio,
) : ViewModel() {
    val modo: StateFlow<ModoTema> = preferencias.modoTema
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModoTema.SISTEMA)

    fun elegir(modo: ModoTema) {
        viewModelScope.launch { preferencias.guardarModoTema(modo) }
    }
}

@Composable
fun AparienciaScreen(onAtras: () -> Unit, viewModel: AparienciaViewModel = hiltViewModel()) {
    val actual by viewModel.modo.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Apariencia", onAtras = onAtras)
        TarjetaLControl(Modifier.fillMaxWidth().padding(Espaciado.pantalla), relleno = Espaciado.xs) {
            Column(Modifier.selectableGroup()) {
                ModoTema.entries.forEach { modo ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = modo == actual, onClick = { viewModel.elegir(modo) }, role = Role.RadioButton)
                            .padding(Espaciado.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = modo == actual,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = LControlTheme.colores.marcaOscura),
                        )
                        Spacer(Modifier.width(Espaciado.m))
                        Text(modo.etiqueta, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
