package com.lcontrol.finanzas

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.usecase.GenerarRecurrentesUseCase
import com.lcontrol.finanzas.navigation.LControlRaiz
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import com.lcontrol.finanzas.presentation.theme.esOscuro
import com.lcontrol.finanzas.work.ProgramadorRecordatorios
import kotlinx.coroutines.flow.first
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val modo by viewModel.modoTema.collectAsStateWithLifecycle()
            BarrasDelSistema(modo.esOscuro())
            LControlTheme(modoTema = modo) {
                LControlRaiz()
            }
        }
    }

    /** Iconos de la barra de estado/navegación acordes al tema elegido (no solo al del sistema). */
    @Composable
    private fun BarrasDelSistema(oscuro: Boolean) {
        DisposableEffect(oscuro) {
            val estilo = if (oscuro) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
            enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
            onDispose {}
        }
    }
}

@HiltViewModel
class MainViewModel @Inject constructor(
    preferencias: PreferenciasRepositorio,
    generarRecurrentes: GenerarRecurrentesUseCase,
    programador: ProgramadorRecordatorios,
) : ViewModel() {
    val modoTema: StateFlow<ModoTema> = preferencias.modoTema
        .stateIn(viewModelScope, SharingStarted.Eagerly, ModoTema.SISTEMA)

    init {
        viewModelScope.launch {
            runCatching { generarRecurrentes() }.onFailure { Log.e("LControl", "Error generando recurrentes", it) }
        }
        viewModelScope.launch { programador.programar(preferencias.recordatorios.first()) }
    }
}
