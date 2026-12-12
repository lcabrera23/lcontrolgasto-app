package com.lcontrol.finanzas

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.fragment.app.FragmentActivity
import com.lcontrol.finanzas.data.update.GestorActualizacion
import com.lcontrol.finanzas.domain.model.ConfigSeguridad
import com.lcontrol.finanzas.features.onboarding.AsistenteScreen
import com.lcontrol.finanzas.features.seguridad.EstadoBloqueo
import com.lcontrol.finanzas.features.seguridad.GestorBloqueo
import com.lcontrol.finanzas.features.seguridad.PantallaBloqueo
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
class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val modo by viewModel.modoTema.collectAsStateWithLifecycle()
            val bloqueo by viewModel.gestor.estado.collectAsStateWithLifecycle()
            val seguridad by viewModel.seguridad.collectAsStateWithLifecycle()
            val asistenteVisto by viewModel.asistenteVisto.collectAsStateWithLifecycle()
            BarrasDelSistema(modo.esOscuro())
            OcultarPantalla(seguridad?.ocultarPantalla == true)
            LControlTheme(modoTema = modo) {
                // Surface (no Box) para que todo texto sin color explícito use onBackground y se lea en claro y en oscuro.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    val libre = bloqueo == EstadoBloqueo.LIBRE
                    // Debajo del bloqueo la app sigue viva (conserva dónde estabas), pero oculta también para lectores de pantalla.
                    Box(if (libre) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics {}) {
                        when (asistenteVisto) {
                            null -> Unit
                            false -> if (libre) AsistenteScreen()
                            true -> LControlRaiz()
                        }
                    }
                    when (bloqueo) {
                        EstadoBloqueo.CARGANDO -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        EstadoBloqueo.BLOQUEADO -> PantallaBloqueo(viewModel.gestor, seguridad?.biometria == true)
                        EstadoBloqueo.LIBRE -> Unit
                    }
                }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.gestor.alVolver()
        // Cada vez que se abre la app (o vuelve a primer plano) se busca versión nueva y, si la hay, se pide actualizar.
        viewModel.actualizacion.revisarPermiso()
        viewModel.actualizacion.buscar(manual = false)
    }

    override fun onStop() {
        super.onStop()
        viewModel.gestor.alSalir()
    }

    /** Sin capturas ni vista previa en "Recientes" cuando el usuario lo pide. */
    @Composable
    private fun OcultarPantalla(ocultar: Boolean) {
        DisposableEffect(ocultar) {
            if (ocultar) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose {}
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
    val gestor: GestorBloqueo,
    val actualizacion: GestorActualizacion,
) : ViewModel() {
    val seguridad: StateFlow<ConfigSeguridad?> = preferencias.seguridad
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val asistenteVisto: StateFlow<Boolean?> = preferencias.asistenteVisto
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val modoTema: StateFlow<ModoTema> = preferencias.modoTema
        .stateIn(viewModelScope, SharingStarted.Eagerly, ModoTema.SISTEMA)

    init {
        viewModelScope.launch {
            runCatching { generarRecurrentes() }.onFailure { Log.e("LControl", "Error generando recurrentes", it) }
        }
        viewModelScope.launch { programador.programar(preferencias.recordatorios.first()) }
    }
}
