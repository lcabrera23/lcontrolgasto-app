package com.lcontrol.finanzas.features.prestamos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.core.dinero.sumar
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Prestamo
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import com.lcontrol.finanzas.presentation.components.BarraProgreso
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonAgregar
import com.lcontrol.finanzas.presentation.components.EstadoVacio
import com.lcontrol.finanzas.presentation.components.EtiquetaColor
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.components.descripcion
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PrestamosViewModel @Inject constructor(repositorio: PrestamoRepositorio) : ViewModel() {
    val prestamos: StateFlow<List<Prestamo>?> = repositorio.observar()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Préstamos y deudas con personas: lo que se debe, lo abonado y lo que falta. */
@Composable
fun PrestamosScreen(onNuevo: () -> Unit, onAbrir: (Long) -> Unit, viewModel: PrestamosViewModel = hiltViewModel()) {
    val lista by viewModel.prestamos.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BarraSuperior("Préstamos")
            val datos = lista ?: return@Column
            if (datos.isEmpty()) {
                EstadoVacio(Icons.Rounded.Handshake, "Sin préstamos registrados", "Registra lo que debes a cada persona, sus cuotas y abonos para saber cuánto falta por pagar.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = Espaciado.pantalla, end = Espaciado.pantalla, top = Espaciado.s, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(Espaciado.m),
                ) {
                    item { ResumenDeuda(datos) }
                    items(datos, key = { it.id }) { p -> TarjetaPrestamo(p, onClick = { onAbrir(p.id) }) }
                }
            }
        }
        BotonAgregar("Préstamo", onNuevo, Modifier.align(Alignment.BottomEnd).padding(Espaciado.l))
    }
}

@Composable
private fun ResumenDeuda(datos: List<Prestamo>) {
    val pendientes = datos.filter { it.estadoVisible != EstadoPrestamo.SALDADO }
    val saldo = pendientes.mapNotNull { it.situacion.saldo }.sumar()
    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.m) {
        Text("Debes en total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(saldo.formatear(), style = EstilosImporte.tarjeta, color = LControlTheme.colores.prestamo.contenido)
        Text(
            "${pendientes.size} préstamo(s) activo(s) · solo las cuotas de cada mes cuentan en el balance",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun EtiquetaEstadoPrestamo(estado: EstadoPrestamo) {
    val c = LControlTheme.colores
    EtiquetaColor(
        estado.etiqueta,
        when (estado) {
            EstadoPrestamo.ACTIVO -> c.informacion
            EstadoPrestamo.PAUSADO -> c.pendiente
            EstadoPrestamo.SALDADO -> c.pagado
        },
    )
}

@Composable
private fun TarjetaPrestamo(p: Prestamo, onClick: () -> Unit) {
    val c = LControlTheme.colores
    val s = p.situacion
    TarjetaLControl(Modifier.fillMaxWidth(), onClick = onClick, relleno = Espaciado.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(Icons.Rounded.Handshake, c.prestamo)
            Column(Modifier.weight(1f).padding(horizontal = Espaciado.m)) {
                Text(p.beneficiario, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOfNotNull(p.descripcion.takeIf { !it.equals(p.beneficiario, true) }, "Cuota ${p.cuota.formatear()}").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EtiquetaEstadoPrestamo(p.estadoVisible)
        }
        Spacer(Modifier.height(Espaciado.m))
        if (s.saldo != null && s.progreso != null) {
            BarraProgreso(s.progreso, c.pagado.contenido)
            Spacer(Modifier.height(Espaciado.s))
            Row {
                Text("Abonado ${s.abonado.formatear()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text("Resta ${s.saldo.formatear()}", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Text(
                "Abonado ${s.abonado.formatear()} · sin monto total · ${p.recurrencia.descripcion()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
