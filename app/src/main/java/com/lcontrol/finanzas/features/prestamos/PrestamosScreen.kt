package com.lcontrol.finanzas.features.prestamos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.EstadoVacio

/** Préstamos y obligaciones con personas (etapa 10). */
@Composable
fun PrestamosScreen() {
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Préstamos")
        EstadoVacio(Icons.Rounded.Handshake, "Sin préstamos registrados", "Registra lo que debes a cada persona, sus cuotas y abonos para saber cuánto falta por pagar.")
    }
}
