package com.lcontrol.finanzas.presentation.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Duración de un aviso simple ("Gasto actualizado"…) y de uno con acción ("Deshacer"). */
const val AVISO_MS = 2_500L
const val AVISO_CON_ACCION_MS = 5_000L

/**
 * Muestra un aviso breve con una X para cerrarlo. Sustituye al que esté en pantalla (no se acumulan)
 * y se cierra solo a los [milisegundos], contados desde que aparece.
 */
suspend fun SnackbarHostState.avisar(
    mensaje: String,
    accion: String? = null,
    milisegundos: Long = if (accion == null) AVISO_MS else AVISO_CON_ACCION_MS,
): SnackbarResult = coroutineScope {
    currentSnackbarData?.dismiss()
    val cierre = launch {
        val visible = snapshotFlow { currentSnackbarData }.first { it?.visuals?.message == mensaje }
        delay(milisegundos)
        if (currentSnackbarData === visible) visible?.dismiss()
    }
    try {
        showSnackbar(mensaje, actionLabel = accion, withDismissAction = true, duration = SnackbarDuration.Indefinite)
    } finally {
        cierre.cancel()
    }
}
